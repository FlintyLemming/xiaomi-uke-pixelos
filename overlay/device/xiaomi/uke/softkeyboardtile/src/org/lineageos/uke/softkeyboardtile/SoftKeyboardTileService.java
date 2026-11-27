/*
 * SPDX-FileCopyrightText: 2026 Xiaomi Pad 7 LineageOS contributors
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.uke.softkeyboardtile;

import android.provider.Settings;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

public class SoftKeyboardTileService extends TileService {
    private static final String SETTING = "show_ime_with_hard_keyboard";

    @Override
    public void onStartListening() {
        super.onStartListening();
        updateTileState();
    }

    @Override
    public void onClick() {
        super.onClick();

        final int current = Settings.Secure.getInt(getContentResolver(), SETTING, 0);
        final int next = current == 1 ? 0 : 1;

        Settings.Secure.putInt(getContentResolver(), SETTING, next);
        updateTileState();
    }

    private void updateTileState() {
        final Tile tile = getQsTile();
        if (tile == null) {
            return;
        }

        final int enabled = Settings.Secure.getInt(getContentResolver(), SETTING, 0);

        tile.setLabel(getString(R.string.tile_label));
        if (enabled == 1) {
            tile.setState(Tile.STATE_ACTIVE);
            tile.setSubtitle(getString(R.string.tile_subtitle_on));
        } else {
            tile.setState(Tile.STATE_INACTIVE);
            tile.setSubtitle(getString(R.string.tile_subtitle_off));
        }
        tile.updateTile();
    }
}
