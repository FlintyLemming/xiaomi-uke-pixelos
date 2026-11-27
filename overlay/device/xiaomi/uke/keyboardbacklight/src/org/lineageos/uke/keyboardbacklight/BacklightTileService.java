/* SPDX-License-Identifier: Apache-2.0 */
package org.lineageos.uke.keyboardbacklight;

import android.hardware.input.InputManager;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import android.widget.Toast;

public final class BacklightTileService extends TileService
        implements InputManager.InputDeviceListener {
    private InputManager mInput;
    private boolean mWatching;
    private final Runnable mLevelChanged = this::updateTileState;

    @Override
    public void onStartListening() {
        super.onStartListening();
        if (!mWatching) {
            mInput = getSystemService(InputManager.class);
            if (mInput != null) mInput.registerInputDeviceListener(this, null);
            BacklightController.addListener(mLevelChanged);
            mWatching = true;
        }
        updateTileState();
    }

    @Override
    public void onStopListening() {
        stopWatching();
        super.onStopListening();
    }

    @Override
    public void onDestroy() {
        stopWatching();
        super.onDestroy();
    }

    private void stopWatching() {
        if (!mWatching) return;
        BacklightController.removeListener(mLevelChanged);
        if (mInput != null) mInput.unregisterInputDeviceListener(this);
        mInput = null;
        mWatching = false;
    }

    @Override
    public void onClick() {
        super.onClick();
        if (isLocked()) {
            unlockAndRun(this::changeLevel);
        } else {
            changeLevel();
        }
    }

    private void changeLevel() {
        ((BacklightApplication) getApplication()).publishCurrentAwake();
        try {
            BacklightController.setLevel(this,
                    BacklightController.nextLevel(BacklightController.getLevel()));
        } catch (RuntimeException error) {
            Toast.makeText(this, R.string.change_failed, Toast.LENGTH_LONG).show();
        }
        updateTileState();
    }

    private void updateTileState() {
        if (!mWatching) return;
        Tile tile = getQsTile();
        if (tile == null) return;
        CharSequence subtitle;
        if (!BacklightController.isOwner()) {
            tile.setState(Tile.STATE_UNAVAILABLE);
            subtitle = getText(R.string.owner_only);
        } else if (!BacklightController.keyboardPresent(this)) {
            tile.setState(Tile.STATE_UNAVAILABLE);
            subtitle = getText(R.string.disconnected);
        } else {
            int level = BacklightController.getLevel();
            tile.setState(level == 0 ? Tile.STATE_INACTIVE : Tile.STATE_ACTIVE);
            subtitle = BacklightController.levelLabel(this, level);
        }
        tile.setLabel(getString(R.string.tile_label));
        tile.setSubtitle(subtitle);
        tile.setContentDescription(getString(R.string.tile_label) + ", " + subtitle);
        tile.updateTile();
    }

    @Override public void onInputDeviceAdded(int id) { updateTileState(); }
    @Override public void onInputDeviceRemoved(int id) { updateTileState(); }
    @Override public void onInputDeviceChanged(int id) { updateTileState(); }
}
