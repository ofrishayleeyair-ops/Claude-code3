package com.simple.adblock;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.VpnService;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    private static final int VPN_REQUEST = 1;

    private TextView status;
    private TextView stats;
    private TextView closerStatus;
    private Button toggle;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            refresh();
            handler.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        int pad = (int) (24 * getResources().getDisplayMetrics().density);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, pad * 2, pad, pad);
        root.setGravity(Gravity.CENTER_HORIZONTAL);

        TextView title = new TextView(this);
        title.setText("Simple AdBlock");
        title.setTextSize(28);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        status = new TextView(this);
        status.setTextSize(20);
        status.setPadding(0, pad, 0, pad / 2);
        root.addView(status);

        toggle = new Button(this);
        toggle.setTextSize(18);
        toggle.setOnClickListener(v -> {
            if (AdBlockVpnService.running) stopBlocking(); else startBlocking();
        });
        root.addView(toggle, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        Button update = new Button(this);
        update.setText("Update block list now");
        update.setOnClickListener(v -> updateList());
        root.addView(update, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        closerStatus = new TextView(this);
        closerStatus.setTextSize(18);
        closerStatus.setPadding(0, pad, 0, pad / 2);
        root.addView(closerStatus);

        Button closer = new Button(this);
        closer.setText("Set up auto-close ads");
        closer.setOnClickListener(v -> {
            Toast.makeText(this, "Tap \"Installed apps\" › Simple AdBlock › turn it on",
                    Toast.LENGTH_LONG).show();
            startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
        });
        root.addView(closer, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        stats = new TextView(this);
        stats.setPadding(0, pad, 0, pad);
        stats.setTextSize(15);
        root.addView(stats);

        TextView help = new TextView(this);
        help.setTextSize(13);
        help.setTextColor(Color.GRAY);
        help.setText("Tips for best results on your Galaxy:\n\n"
                + "• Settings › Connections › More connection settings › Private DNS → Off "
                + "(otherwise DNS bypasses this blocker).\n"
                + "• In Chrome/Samsung Internet, turn off \"Use secure DNS\".\n"
                + "• Settings › Connections › More connection settings › VPN › ⚙ next to "
                + "Simple AdBlock → turn on \"Always-on VPN\" so it starts after reboot.\n"
                + "• Settings › Apps › Simple AdBlock › Battery → Unrestricted.\n\n"
                + "Auto-close ads: if Samsung says \"Restricted setting\", go to Settings › Apps › "
                + "Simple AdBlock › ⋮ (top right) › \"Allow restricted settings\", then try again.\n"
                + "Heads-up: auto-close also closes \"watch an ad for a reward\" videos, so you "
                + "won't get those rewards while it's on.\n\n"
                + "Note: ads that come from the same servers as the app's content "
                + "(e.g. YouTube, Instagram, Facebook feed ads) can't be blocked this way.");
        root.addView(help);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(root);
        setContentView(scroll);

        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 2);
        }
    }

    private void startBlocking() {
        Intent prepare = VpnService.prepare(this);
        if (prepare != null) {
            startActivityForResult(prepare, VPN_REQUEST);
        } else {
            onActivityResult(VPN_REQUEST, RESULT_OK, null);
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == VPN_REQUEST && resultCode == RESULT_OK) {
            Intent i = new Intent(this, AdBlockVpnService.class).setAction(AdBlockVpnService.ACTION_START);
            startForegroundService(i);
            handler.postDelayed(this::refresh, 500);
        }
    }

    private void stopBlocking() {
        startService(new Intent(this, AdBlockVpnService.class).setAction(AdBlockVpnService.ACTION_STOP));
        handler.postDelayed(this::refresh, 300);
    }

    private void updateList() {
        Toast.makeText(this, "Downloading block list…", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            boolean ok = AdBlockVpnService.downloadList(this);
            if (ok) AdBlockVpnService.reloadIfRunning(this);
            runOnUiThread(() -> Toast.makeText(this,
                    ok ? "Block list updated" : "Download failed – check your connection",
                    Toast.LENGTH_LONG).show());
        }).start();
    }

    private void refresh() {
        boolean on = AdBlockVpnService.running;
        status.setText(on ? "● Protection ON" : "○ Protection OFF");
        status.setTextColor(on ? Color.parseColor("#2E7D32") : Color.parseColor("#C62828"));
        toggle.setText(on ? "Turn off" : "Turn on");
        boolean closerOn = AdCloserService.connected;
        closerStatus.setText(closerOn ? "● Auto-close ads ON" : "○ Auto-close ads OFF");
        closerStatus.setTextColor(closerOn ? Color.parseColor("#2E7D32") : Color.parseColor("#C62828"));
        long blocked = AdBlockVpnService.blockedCount.get();
        long total = AdBlockVpnService.totalCount.get();
        String last = AdBlockVpnService.lastBlocked;
        stats.setText("Domains in block list: " + AdBlockVpnService.listSize
                + "\nLookups checked: " + total
                + "\nAd/tracker lookups blocked: " + blocked
                + "\nPop-up ads auto-closed: " + AdCloserService.adsClosed.get()
                + (last.isEmpty() ? "" : "\nLast blocked: " + last));
    }

    @Override protected void onResume() { super.onResume(); handler.post(ticker); }
    @Override protected void onPause() { super.onPause(); handler.removeCallbacks(ticker); }
}
