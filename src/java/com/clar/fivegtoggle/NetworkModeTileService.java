package com.clar.fivegtoggle;

import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import android.widget.Toast;

public class NetworkModeTileService extends TileService {

    @Override
    public void onStartListening() {
        super.onStartListening();
        renderTile(Prefs.getLastMode(this), false);
        ShizukuController.queryStateAsync(this, result -> {
            if (result.state == ShizukuController.State.OK) {
                renderTile(result.mode, false);
                NetworkModeWidgetProvider.updateAll(this);
            }
        });
    }

    @Override
    public void onClick() {
        super.onClick();
        renderTile(Prefs.getLastMode(this), true);
        ShizukuController.toggleAsync(this, result -> {
            if (result.state == ShizukuController.State.OK) {
                renderTile(result.mode, false);
                Toast.makeText(getApplicationContext(), result.mode.title, Toast.LENGTH_SHORT).show();
            } else {
                renderTile(Prefs.getLastMode(this), false);
                Toast.makeText(getApplicationContext(), result.message, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void renderTile(NetworkMode mode, boolean busy) {
        Tile tile = getQsTile();
        if (tile == null) return;
        tile.setLabel("5G Modu");
        if (busy) {
            tile.setState(Tile.STATE_UNAVAILABLE);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.setSubtitle("Geçiliyor...");
            }
        } else if (mode.isFiveGLocked()) {
            tile.setState(Tile.STATE_ACTIVE);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.setSubtitle(mode.shortLabel);
            }
        } else {
            tile.setState(Tile.STATE_INACTIVE);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.setSubtitle("2G/3G/4.5G/5G");
            }
        }
        tile.updateTile();
    }
}
