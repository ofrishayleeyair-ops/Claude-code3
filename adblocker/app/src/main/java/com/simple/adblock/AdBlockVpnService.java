package com.simple.adblock;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.net.VpnService;
import android.os.Build;
import android.os.ParcelFileDescriptor;
import android.util.Log;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Local "VPN" that only captures DNS traffic. Lookups for ad/tracker domains get a
 * "does not exist" answer; everything else is forwarded to a real DNS server.
 * No other traffic passes through this app.
 */
public class AdBlockVpnService extends VpnService {
    private static final String TAG = "SimpleAdBlock";
    public static final String ACTION_START = "com.simple.adblock.START";
    public static final String ACTION_STOP = "com.simple.adblock.STOP";

    private static final String VPN_ADDRESS = "10.111.222.1";
    private static final String FAKE_DNS = "10.111.222.2";
    private static final String[] UPSTREAM_DNS = {"1.1.1.1", "8.8.8.8"};
    static final String HOSTS_URL = "https://raw.githubusercontent.com/StevenBlack/hosts/master/hosts";
    static final String HOSTS_FILE = "hosts.txt";
    private static final long REFRESH_AFTER_MS = 7L * 24 * 60 * 60 * 1000;

    private static final String CHANNEL_ID = "adblock";
    private static final int NOTIFICATION_ID = 1;

    public static volatile boolean running = false;
    public static final AtomicLong blockedCount = new AtomicLong();
    public static final AtomicLong totalCount = new AtomicLong();
    public static volatile int listSize = 0;
    public static volatile String lastBlocked = "";

    private volatile Blocklist blocklist = new Blocklist();
    private ParcelFileDescriptor tun;
    private Thread readerThread;
    private ExecutorService pool;

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            stopVpn();
            stopSelf();
            return START_NOT_STICKY;
        }
        startForegroundNotification();
        if (!running) {
            startVpn();
        } else if (intent != null && "RELOAD".equals(intent.getAction())) {
            new Thread(this::loadBlocklist, "list-reload").start();
        } else if (intent != null && "RESTART".equals(intent.getAction())) {
            closeTunnel(); // picks up a changed "ads allowed" app list
            startVpn();
        }
        return START_STICKY;
    }

    private void startVpn() {
        loadBlocklist();
        try {
            Builder b = new Builder()
                    .setSession("Simple AdBlock")
                    .addAddress(VPN_ADDRESS, 32)
                    .addDnsServer(FAKE_DNS)
                    .addRoute(FAKE_DNS, 32)   // only DNS to our fake server enters the tunnel
                    .setBlocking(true)
                    .setMtu(1500);
            // Our own list download, and games where the user allows ads (so reward ads
            // like revives can load), use the normal network directly.
            java.util.Set<String> bypass = Prefs.adsAllowedApps(this);
            bypass.add(getPackageName());
            for (String pkg : bypass) {
                try {
                    b.addDisallowedApplication(pkg);
                } catch (PackageManager.NameNotFoundException ignored) { } // uninstalled
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) b.setMetered(false);
            tun = b.establish();
        } catch (Exception e) {
            Log.e(TAG, "Could not start VPN", e);
            stopSelf();
            return;
        }
        if (tun == null) { // user has not granted VPN permission
            stopSelf();
            return;
        }
        running = true;
        pool = Executors.newFixedThreadPool(8);
        readerThread = new Thread(this::readLoop, "dns-reader");
        readerThread.start();
        new Thread(this::refreshListIfNeeded, "list-update").start();
    }

    private void readLoop() {
        FileInputStream in = new FileInputStream(tun.getFileDescriptor());
        FileOutputStream out = new FileOutputStream(tun.getFileDescriptor());
        byte[] buf = new byte[32767];
        try {
            while (running) {
                int n = in.read(buf);
                if (n <= 0) continue;
                Packets.DnsQuery q = Packets.parse(buf, n);
                if (q == null) continue;
                totalCount.incrementAndGet();
                if (!Prefs.isPaused(this) && blocklist.isBlocked(q.queryName)) {
                    blockedCount.incrementAndGet();
                    lastBlocked = q.queryName;
                    byte[] ans = Packets.blockedResponse(q.dnsPayload);
                    write(out, Packets.buildReply(q, ans, ans.length));
                } else {
                    pool.execute(() -> forward(q, out));
                }
            }
        } catch (IOException e) {
            if (running) Log.w(TAG, "Tunnel read stopped", e);
        }
    }

    private void forward(Packets.DnsQuery q, OutputStream out) {
        for (String server : UPSTREAM_DNS) {
            try (DatagramSocket s = new DatagramSocket()) {
                protect(s); // keep this socket outside the VPN
                s.setSoTimeout(4000);
                InetAddress addr = InetAddress.getByName(server);
                s.send(new DatagramPacket(q.dnsPayload, q.dnsPayload.length, addr, 53));
                byte[] resp = new byte[4096];
                DatagramPacket p = new DatagramPacket(resp, resp.length);
                s.receive(p);
                write(out, Packets.buildReply(q, resp, p.getLength()));
                return;
            } catch (IOException e) {
                Log.d(TAG, "Upstream " + server + " failed for " + q.queryName);
            }
        }
    }

    private synchronized void write(OutputStream out, byte[] pkt) {
        try {
            out.write(pkt);
        } catch (IOException e) {
            Log.d(TAG, "Write failed", e);
        }
    }

    private void loadBlocklist() {
        Blocklist bl = new Blocklist();
        File f = new File(getFilesDir(), HOSTS_FILE);
        try (InputStream in = f.exists() ? new FileInputStream(f) : getAssets().open("fallback_blocklist.txt")) {
            bl.load(in);
        } catch (IOException e) {
            Log.e(TAG, "Could not load blocklist", e);
        }
        blocklist = bl;
        listSize = bl.size();
        Prefs.setListCount(this, bl.size());
    }

    private void refreshListIfNeeded() {
        File f = new File(getFilesDir(), HOSTS_FILE);
        if (f.exists() && System.currentTimeMillis() - f.lastModified() < REFRESH_AFTER_MS) return;
        if (downloadList(this)) loadBlocklist();
    }

    /** Downloads the hosts list to app storage. Returns true on success. */
    static boolean downloadList(android.content.Context ctx) {
        File tmp = new File(ctx.getFilesDir(), HOSTS_FILE + ".tmp");
        try {
            HttpURLConnection c = (HttpURLConnection) new URL(HOSTS_URL).openConnection();
            c.setConnectTimeout(15000);
            c.setReadTimeout(30000);
            if (c.getResponseCode() != 200) return false;
            try (InputStream in = c.getInputStream(); FileOutputStream o = new FileOutputStream(tmp)) {
                byte[] b = new byte[16384];
                int n;
                while ((n = in.read(b)) > 0) o.write(b, 0, n);
            }
            return tmp.renameTo(new File(ctx.getFilesDir(), HOSTS_FILE));
        } catch (IOException e) {
            Log.w(TAG, "List download failed", e);
            return false;
        }
    }

    /** Reloads the list after the user taps "Update list". */
    public static void reloadIfRunning(android.content.Context ctx) {
        if (running) {
            ctx.startService(new Intent(ctx, AdBlockVpnService.class).setAction("RELOAD"));
        }
    }

    private void startForegroundNotification() {
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(
                CHANNEL_ID, "Ad blocking", NotificationManager.IMPORTANCE_LOW));
        PendingIntent open = PendingIntent.getActivity(this, 0,
                new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        Notification n = new Notification.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notify)
                .setContentTitle("Ad blocking is on")
                .setContentText("Blocking ad and tracker domains in all apps")
                .setContentIntent(open)
                .setOngoing(true)
                .build();
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIFICATION_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(NOTIFICATION_ID, n);
        }
    }

    private void closeTunnel() {
        running = false;
        if (pool != null) pool.shutdownNow();
        try {
            if (tun != null) tun.close();
        } catch (IOException ignored) { }
        tun = null;
    }

    private void stopVpn() {
        closeTunnel();
        stopForeground(STOP_FOREGROUND_REMOVE);
    }

    /** Re-applies the "ads allowed" app list if blocking is running. */
    public static void restartIfRunning(android.content.Context ctx) {
        if (running) ctx.startService(new Intent(ctx, AdBlockVpnService.class).setAction("RESTART"));
    }

    @Override
    public void onRevoke() { // another VPN took over, or user turned it off in Settings
        stopVpn();
        stopSelf();
    }

    @Override
    public void onDestroy() {
        stopVpn();
        super.onDestroy();
    }
}
