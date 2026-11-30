package com.simple.adblock;

import android.Manifest;
import android.app.StatusBarManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.drawable.Icon;
import android.net.VpnService;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.format.DateUtils;
import android.transition.TransitionManager;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.color.DynamicColors;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.snackbar.Snackbar;

import java.io.File;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public class MainActivity extends AppCompatActivity {
    private ImageView statusIcon;
    private TextView statusTitle, statusDetail, statBlocked, statClosed;
    private TextView autoCloseSummary, allowedSummary, listTitle, listSummary, tipsBody;
    private MaterialButton mainButton, secondaryButton, updateButton;
    private MaterialSwitch autoCloseSwitch;
    private View tipsChevron;
    private boolean updating;

    private final NumberFormat numbers = NumberFormat.getIntegerInstance();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            refreshLive();
            handler.postDelayed(this, 1000);
        }
    };

    private final ActivityResultLauncher<Intent> vpnConsent = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), r -> {
                if (r.getResultCode() == RESULT_OK) startVpn();
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        DynamicColors.applyToActivityIfAvailable(this); // match the phone's wallpaper colours
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        // Scroll area stops below the status bar; content pads above the gesture bar.
        Ui.applySystemBarPadding(findViewById(R.id.scroll), true, false);
        Ui.applySystemBarPadding(findViewById(R.id.content), false, true);

        statusIcon = findViewById(R.id.statusIcon);
        statusTitle = findViewById(R.id.statusTitle);
        statusDetail = findViewById(R.id.statusDetail);
        statBlocked = findViewById(R.id.statBlocked);
        statClosed = findViewById(R.id.statClosed);
        autoCloseSummary = findViewById(R.id.autoCloseSummary);
        allowedSummary = findViewById(R.id.allowedSummary);
        listTitle = findViewById(R.id.listTitle);
        listSummary = findViewById(R.id.listSummary);
        tipsBody = findViewById(R.id.tipsBody);
        tipsChevron = findViewById(R.id.tipsChevron);
        mainButton = findViewById(R.id.mainButton);
        secondaryButton = findViewById(R.id.secondaryButton);
        updateButton = findViewById(R.id.updateButton);
        autoCloseSwitch = findViewById(R.id.autoCloseSwitch);

        mainButton.setOnClickListener(v -> onMainButton());
        secondaryButton.setOnClickListener(v -> onSecondaryButton());
        updateButton.setOnClickListener(v -> updateList());
        findViewById(R.id.autoCloseRow).setOnClickListener(v -> onAutoCloseToggled(!autoCloseSwitch.isChecked()));
        autoCloseSwitch.setOnClickListener(v -> onAutoCloseToggled(autoCloseSwitch.isChecked()));
        findViewById(R.id.allowedRow).setOnClickListener(v ->
                startActivity(new Intent(this, AppPickerActivity.class)));
        findViewById(R.id.tileRow).setOnClickListener(v -> addQuickSettingsTile());
        findViewById(R.id.tipsHeader).setOnClickListener(v -> toggleTips());

        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 2);
        }
    }

    @Override protected void onResume() {
        super.onResume();
        refreshSettings();
        handler.post(ticker);
    }

    @Override protected void onPause() {
        super.onPause();
        handler.removeCallbacks(ticker);
    }

    // ---- Status card -------------------------------------------------------------------------

    private enum State { OFF, PAUSED, ON }

    private State state() {
        if (!AdBlockVpnService.running) return State.OFF;
        return Prefs.isPaused(this) ? State.PAUSED : State.ON;
    }

    private void onMainButton() {
        switch (state()) {
            case OFF:
                Prefs.setPaused(this, false);
                Intent consent = VpnService.prepare(this);
                if (consent != null) vpnConsent.launch(consent); else startVpn();
                break;
            case PAUSED:
                Prefs.setPaused(this, false);
                break;
            case ON:
                break;
        }
        refreshLive();
    }

    private void onSecondaryButton() {
        if (state() == State.ON) {
            Prefs.setPaused(this, true);
        } else {
            startService(new Intent(this, AdBlockVpnService.class).setAction(AdBlockVpnService.ACTION_STOP));
            Prefs.setPaused(this, false);
        }
        handler.postDelayed(this::refreshLive, 300);
        refreshLive();
    }

    private void startVpn() {
        startForegroundService(new Intent(this, AdBlockVpnService.class)
                .setAction(AdBlockVpnService.ACTION_START));
        handler.postDelayed(this::refreshLive, 400);
    }

    private void refreshLive() {
        State s = state();
        int fg, bg;
        switch (s) {
            case ON:
                fg = R.color.status_on; bg = R.color.status_on_container;
                statusIcon.setImageResource(R.drawable.ic_shield_check);
                statusTitle.setText("You're protected");
                statusDetail.setText("Blocking ads in all apps");
                mainButton.setVisibility(View.GONE);
                secondaryButton.setVisibility(View.VISIBLE);
                secondaryButton.setText("Pause");
                break;
            case PAUSED:
                fg = R.color.status_paused; bg = R.color.status_paused_container;
                statusIcon.setImageResource(R.drawable.ic_shield_pause);
                statusTitle.setText("Paused");
                statusDetail.setText("Ads will show until you resume");
                mainButton.setVisibility(View.VISIBLE);
                mainButton.setText("Resume");
                secondaryButton.setVisibility(View.VISIBLE);
                secondaryButton.setText("Turn off");
                break;
            default:
                fg = R.color.status_off; bg = R.color.status_off_container;
                statusIcon.setImageResource(R.drawable.ic_shield_off);
                statusTitle.setText("Protection is off");
                statusDetail.setText("Ads will show in your apps");
                mainButton.setVisibility(View.VISIBLE);
                mainButton.setText("Turn on");
                secondaryButton.setVisibility(View.GONE);
                break;
        }
        statusIcon.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(this, bg)));
        statusIcon.setImageTintList(ColorStateList.valueOf(ContextCompat.getColor(this, fg)));

        statBlocked.setText(numbers.format(AdBlockVpnService.blockedCount.get()));
        statClosed.setText(numbers.format(AdCloserService.adsClosed.get()));

        boolean connected = AdCloserService.connected;
        autoCloseSwitch.setChecked(connected && Prefs.autoCloseOn(this));
        autoCloseSummary.setText(!connected ? "Needs a one-time setup"
                : Prefs.autoCloseOn(this) ? "Closes full-screen ads and returns you to the game"
                : "Off");
    }

    // ---- Settings rows -----------------------------------------------------------------------

    private void onAutoCloseToggled(boolean on) {
        if (!AdCloserService.connected) {
            autoCloseSwitch.setChecked(false);
            new MaterialAlertDialogBuilder(this)
                    .setTitle("Turn on auto-close")
                    .setMessage("Android asks you to switch this on yourself.\n\n"
                            + "1. Tap Installed apps\n2. Tap Simple AdBlock\n3. Turn it on\n\n"
                            + "If it says \"Restricted setting\", go to Settings › Apps › "
                            + "Simple AdBlock › ⋮ › Allow restricted settings, then try again.")
                    .setPositiveButton("Open settings", (d, w) ->
                            startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)))
                    .setNegativeButton("Not now", null)
                    .show();
            return;
        }
        Prefs.setAutoCloseOn(this, on);
        refreshLive();
    }

    private void refreshSettings() {
        Set<String> allowed = Prefs.adsAllowedApps(this);
        if (allowed.isEmpty()) {
            allowedSummary.setText("None yet. Add games where you watch ads for revives");
        } else {
            PackageManager pm = getPackageManager();
            List<String> names = new ArrayList<>();
            for (String pkg : allowed) {
                try {
                    names.add(String.valueOf(pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0))));
                } catch (PackageManager.NameNotFoundException ignored) { }
            }
            java.util.Collections.sort(names, String.CASE_INSENSITIVE_ORDER);
            String text = names.isEmpty() ? "None installed" : String.join(", ",
                    names.subList(0, Math.min(2, names.size())));
            if (names.size() > 2) text += " +" + (names.size() - 2) + " more";
            allowedSummary.setText(text);
        }

        int count = AdBlockVpnService.running ? AdBlockVpnService.listSize : Prefs.listCount(this);
        File f = new File(getFilesDir(), AdBlockVpnService.HOSTS_FILE);
        listTitle.setText(count > 0 ? numbers.format(count) + " ad & tracker domains" : "Ad & tracker domains");
        if (updating) {
            listSummary.setText("Updating…");
        } else if (f.exists()) {
            listSummary.setText("Updated " + DateUtils.getRelativeTimeSpanString(f.lastModified(),
                    System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS));
        } else {
            listSummary.setText("Starter list for now");
        }
    }

    private void updateList() {
        if (updating) return;
        updating = true;
        updateButton.setEnabled(false);
        refreshSettings();
        new Thread(() -> {
            boolean ok = AdBlockVpnService.downloadList(this);
            if (ok) AdBlockVpnService.reloadIfRunning(this);
            if (ok && !AdBlockVpnService.running) countDownloadedList();
            runOnUiThread(() -> {
                updating = false;
                updateButton.setEnabled(true);
                handler.postDelayed(this::refreshSettings, 600);
                refreshSettings();
                Snackbar.make(findViewById(R.id.scroll),
                        ok ? "Block list updated" : "Couldn't download. Check your connection",
                        Snackbar.LENGTH_SHORT).show();
            });
        }).start();
    }

    private void countDownloadedList() {
        Blocklist bl = new Blocklist();
        try (java.io.InputStream in = new java.io.FileInputStream(
                new File(getFilesDir(), AdBlockVpnService.HOSTS_FILE))) {
            bl.load(in);
            Prefs.setListCount(this, bl.size());
        } catch (java.io.IOException ignored) { }
    }

    private void addQuickSettingsTile() {
        if (Build.VERSION.SDK_INT >= 33) {
            StatusBarManager sbm = getSystemService(StatusBarManager.class);
            sbm.requestAddTileService(new ComponentName(this, AutoCloseTile.class), "Ad blocking",
                    Icon.createWithResource(this, R.drawable.ic_notify), getMainExecutor(), result -> {
                        if (result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED) {
                            Snackbar.make(findViewById(R.id.scroll),
                                    "The tile is already in Quick Settings", Snackbar.LENGTH_SHORT).show();
                        }
                    });
        } else {
            new MaterialAlertDialogBuilder(this)
                    .setTitle("Add the pause tile")
                    .setMessage("Swipe down twice, tap ✎ (edit), then drag \"Ad blocking\" into your tiles.")
                    .setPositiveButton("OK", null)
                    .show();
        }
    }

    private void toggleTips() {
        TransitionManager.beginDelayedTransition((ViewGroup) findViewById(R.id.content));
        boolean show = tipsBody.getVisibility() != View.VISIBLE;
        tipsBody.setVisibility(show ? View.VISIBLE : View.GONE);
        tipsChevron.animate().rotation(show ? 180 : 0).setDuration(200).start();
    }
}
