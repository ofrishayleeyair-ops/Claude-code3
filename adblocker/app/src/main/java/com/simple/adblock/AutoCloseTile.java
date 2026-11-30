package com.simple.adblock;

import android.graphics.drawable.Icon;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

/** Quick Settings tile to pause / resume ad blocking (DNS blocking and auto-close) with one tap. */
public class AutoCloseTile extends TileService {
    @Override
    public void onStartListening() {
        update();
    }

    @Override
    public void onClick() {
        Prefs.setAutoCloseEnabled(this, !Prefs.autoCloseEnabled(this));
        update();
    }

    private void update() {
        Tile t = getQsTile();
        if (t == null) return;
        boolean on = Prefs.autoCloseEnabled(this);
        t.setState(on ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        t.setLabel("Ad blocking");
        if (android.os.Build.VERSION.SDK_INT >= 29) t.setSubtitle(on ? "On" : "Paused");
        t.setIcon(Icon.createWithResource(this, R.drawable.ic_notify));
        t.updateTile();
    }
}
