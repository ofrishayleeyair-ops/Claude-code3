package com.simple.adblock;

import android.graphics.drawable.Icon;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

/** Quick Settings tile that pauses / resumes all ad blocking with one tap. */
public class AutoCloseTile extends TileService {
    @Override
    public void onStartListening() {
        update();
    }

    @Override
    public void onClick() {
        Prefs.setPaused(this, !Prefs.isPaused(this));
        update();
    }

    private void update() {
        Tile t = getQsTile();
        if (t == null) return;
        boolean paused = Prefs.isPaused(this);
        t.setState(paused ? Tile.STATE_INACTIVE : Tile.STATE_ACTIVE);
        t.setLabel("Ad blocking");
        if (android.os.Build.VERSION.SDK_INT >= 29) t.setSubtitle(paused ? "Paused" : "On");
        t.setIcon(Icon.createWithResource(this, R.drawable.ic_notify));
        t.updateTile();
    }
}
