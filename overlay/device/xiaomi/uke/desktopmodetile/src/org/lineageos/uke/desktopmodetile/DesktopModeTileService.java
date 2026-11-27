/*
 * SPDX-FileCopyrightText: 2026 Xiaomi Pad 7 LineageOS contributors
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.uke.desktopmodetile;

import android.app.AlertDialog;
import android.content.Context;
import android.content.om.IOverlayManager;
import android.content.om.OverlayInfo;
import android.os.PowerManager;
import android.os.RemoteException;
import android.os.ServiceManager;
import android.os.UserHandle;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import android.util.Log;
import android.widget.Toast;

public class DesktopModeTileService extends TileService {
    private static final String TAG = "UkeDesktopModeTile";
    private static final String DISABLE_OVERLAY_PACKAGE =
            "android.overlay.xiaomi.uke.desktopwindowing.disabled";

    @Override
    public void onStartListening() {
        super.onStartListening();
        updateTileState();
    }

    @Override
    public void onClick() {
        super.onClick();

        final Boolean desktopEnabled = getDesktopEnabled();
        if (desktopEnabled == null) {
            showChangeFailed();
            return;
        }

        final Runnable showConfirmation = () -> showRestartConfirmation(!desktopEnabled);
        if (isLocked()) {
            unlockAndRun(showConfirmation);
        } else {
            showConfirmation.run();
        }
    }

    private void showRestartConfirmation(boolean enableDesktop) {
        final AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(enableDesktop
                        ? R.string.dialog_enable_title
                        : R.string.dialog_disable_title)
                .setMessage(R.string.dialog_message)
                .setPositiveButton(R.string.restart,
                        (ignored, which) -> applyAndRestart(enableDesktop))
                .setNegativeButton(R.string.cancel, null)
                .create();
        showDialog(dialog);
    }

    private void applyAndRestart(boolean enableDesktop) {
        final PowerManager powerManager = getSystemService(PowerManager.class);
        if (powerManager == null) {
            showChangeFailed();
            return;
        }

        try {
            final boolean changed = getOverlayManager().setEnabled(
                    DISABLE_OVERLAY_PACKAGE, !enableDesktop, UserHandle.myUserId());
            if (!changed) {
                showChangeFailed();
                return;
            }
            powerManager.reboot(null);
        } catch (RemoteException | RuntimeException e) {
            Log.e(TAG, "Failed to change floating windows state", e);
            showChangeFailed();
        }
    }

    private void updateTileState() {
        final Tile tile = getQsTile();
        if (tile == null) {
            return;
        }

        final Boolean desktopEnabled = getDesktopEnabled();
        tile.setLabel(getString(R.string.tile_label));
        if (desktopEnabled == null) {
            tile.setState(Tile.STATE_UNAVAILABLE);
            tile.setSubtitle(null);
        } else if (desktopEnabled) {
            tile.setState(Tile.STATE_ACTIVE);
            tile.setSubtitle(getString(R.string.tile_subtitle_on));
        } else {
            tile.setState(Tile.STATE_INACTIVE);
            tile.setSubtitle(getString(R.string.tile_subtitle_off));
        }
        tile.updateTile();
    }

    private Boolean getDesktopEnabled() {
        try {
            final OverlayInfo overlayInfo = getOverlayManager().getOverlayInfo(
                    DISABLE_OVERLAY_PACKAGE, UserHandle.myUserId());
            return overlayInfo == null ? null : !overlayInfo.isEnabled();
        } catch (RemoteException | RuntimeException e) {
            Log.e(TAG, "Failed to read floating windows state", e);
            return null;
        }
    }

    private IOverlayManager getOverlayManager() {
        return IOverlayManager.Stub.asInterface(
                ServiceManager.getService(Context.OVERLAY_SERVICE));
    }

    private void showChangeFailed() {
        Toast.makeText(this, R.string.change_failed, Toast.LENGTH_LONG).show();
        updateTileState();
    }
}
