package com.simple.adblock;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.color.DynamicColors;
import com.google.android.material.materialswitch.MaterialSwitch;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Lets the user pick games where ads are left alone so reward ads (revives) still work. */
public class AppPickerActivity extends AppCompatActivity {
    private static final class App {
        final String label, pkg;
        final Drawable icon;
        App(String label, String pkg, Drawable icon) { this.label = label; this.pkg = pkg; this.icon = icon; }
    }

    private final List<App> all = new ArrayList<>();
    private final List<App> shown = new ArrayList<>();
    private Set<String> allowed;
    private Set<String> original;
    private final Adapter adapter = new Adapter();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        DynamicColors.applyToActivityIfAvailable(this);
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_picker);
        Ui.applySystemBarPadding(findViewById(R.id.root), true, false);
        ListView list = findViewById(R.id.list);
        Ui.applySystemBarPadding(list, false, true);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        allowed = Prefs.adsAllowedApps(this);
        original = new HashSet<>(allowed);

        list.setAdapter(adapter);
        list.setOnItemClickListener((p, v, pos, id) -> {
            App a = shown.get(pos);
            if (!allowed.remove(a.pkg)) allowed.add(a.pkg);
            ((MaterialSwitch) v.findViewById(R.id.toggle)).setChecked(allowed.contains(a.pkg));
        });

        EditText search = findViewById(R.id.search);
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { filter(s.toString()); }
            @Override public void afterTextChanged(Editable s) { }
        });

        new Thread(this::loadApps).start();
    }

    private void loadApps() {
        PackageManager pm = getPackageManager();
        Intent launcher = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<App> found = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (ResolveInfo ri : pm.queryIntentActivities(launcher, 0)) {
            String pkg = ri.activityInfo.packageName;
            if (pkg.equals(getPackageName()) || !seen.add(pkg)) continue;
            found.add(new App(String.valueOf(ri.loadLabel(pm)), pkg, ri.loadIcon(pm)));
        }
        // Already-picked games first, then A–Z.
        found.sort((a, b) -> {
            boolean ca = allowed.contains(a.pkg), cb = allowed.contains(b.pkg);
            if (ca != cb) return ca ? -1 : 1;
            return a.label.compareToIgnoreCase(b.label);
        });
        runOnUiThread(() -> {
            all.clear();
            all.addAll(found);
            findViewById(R.id.progress).setVisibility(View.GONE);
            filter(((EditText) findViewById(R.id.search)).getText().toString());
        });
    }

    private void filter(String q) {
        String needle = q.trim().toLowerCase(Locale.ROOT);
        shown.clear();
        for (App a : all) {
            if (needle.isEmpty() || a.label.toLowerCase(Locale.ROOT).contains(needle)) shown.add(a);
        }
        adapter.notifyDataSetChanged();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (!allowed.equals(original)) {
            Prefs.setAdsAllowedApps(this, allowed);
            original = new HashSet<>(allowed);
            AdBlockVpnService.restartIfRunning(this);
        }
    }

    private final class Adapter extends BaseAdapter {
        @Override public int getCount() { return shown.size(); }
        @Override public Object getItem(int i) { return shown.get(i); }
        @Override public long getItemId(int i) { return i; }

        @Override
        public View getView(int i, View v, ViewGroup parent) {
            if (v == null) v = LayoutInflater.from(parent.getContext()).inflate(R.layout.row_app, parent, false);
            App a = shown.get(i);
            ((ImageView) v.findViewById(R.id.icon)).setImageDrawable(a.icon);
            ((TextView) v.findViewById(R.id.label)).setText(a.label);
            ((MaterialSwitch) v.findViewById(R.id.toggle)).setChecked(allowed.contains(a.pkg));
            return v;
        }
    }
}
