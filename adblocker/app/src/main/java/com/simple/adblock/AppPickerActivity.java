package com.simple.adblock;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/** Lets the user tick the games where auto-close should leave ads alone. */
public class AppPickerActivity extends Activity {
    private static final class App {
        final String label, pkg;
        App(String label, String pkg) { this.label = label; this.pkg = pkg; }
        @Override public String toString() { return label; }
    }

    private ListView list;
    private final List<App> apps = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setTitle("Allow ads in these apps");
        int pad = (int) (16 * getResources().getDisplayMetrics().density);

        android.widget.LinearLayout root = new android.widget.LinearLayout(this);
        root.setOrientation(android.widget.LinearLayout.VERTICAL);
        TextView hint = new TextView(this);
        hint.setPadding(pad, pad, pad, pad);
        hint.setText("Tick games where you want to watch ads for rewards (like revives). "
                + "Ads in these apps won't be blocked or auto-closed.");
        root.addView(hint);
        list = new ListView(this);
        list.setChoiceMode(ListView.CHOICE_MODE_MULTIPLE);
        root.addView(list, new android.widget.LinearLayout.LayoutParams(
                android.widget.LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);

        new Thread(this::loadApps).start();
    }

    private void loadApps() {
        PackageManager pm = getPackageManager();
        Intent launcher = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<App> found = new ArrayList<>();
        Set<String> seen = new java.util.HashSet<>();
        for (ResolveInfo ri : pm.queryIntentActivities(launcher, 0)) {
            String pkg = ri.activityInfo.packageName;
            if (pkg.equals(getPackageName()) || !seen.add(pkg)) continue;
            found.add(new App(String.valueOf(ri.loadLabel(pm)), pkg));
        }
        Collections.sort(found, (a, b) -> a.label.compareToIgnoreCase(b.label));
        runOnUiThread(() -> {
            apps.clear();
            apps.addAll(found);
            list.setAdapter(new ArrayAdapter<>(this,
                    android.R.layout.simple_list_item_multiple_choice, apps));
            Set<String> allowed = Prefs.adsAllowedApps(this);
            for (int i = 0; i < apps.size(); i++) {
                list.setItemChecked(i, allowed.contains(apps.get(i).pkg));
            }
        });
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (apps.isEmpty()) return;
        Set<String> allowed = new java.util.HashSet<>();
        for (int i = 0; i < apps.size(); i++) {
            if (list.isItemChecked(i)) allowed.add(apps.get(i).pkg);
        }
        if (!allowed.equals(Prefs.adsAllowedApps(this))) {
            Prefs.setAdsAllowedApps(this, allowed);
            AdBlockVpnService.restartIfRunning(this);
        }
    }
}
