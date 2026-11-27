/* SPDX-License-Identifier: Apache-2.0 */
package org.lineageos.uke.keyboardbacklight;

import android.content.Context;
import android.hardware.input.InputManager;
import android.os.UserHandle;
import android.util.Log;
import android.view.InputDevice;

import java.util.concurrent.CopyOnWriteArraySet;

/** Shared saved brightness and physical-keyboard checks for the page and tile. */
final class BacklightController {
    private static final CopyOnWriteArraySet<Runnable> LISTENERS = new CopyOnWriteArraySet<>();

    private BacklightController() {}

    static boolean isOwner() {
        return UserHandle.myUserId() == UserHandle.USER_SYSTEM;
    }

    static boolean keyboardPresent(Context context) {
        InputManager input = context.getSystemService(InputManager.class);
        if (input == null) return false;
        for (int id : input.getInputDeviceIds()) {
            InputDevice device = input.getInputDevice(id);
            if (device != null && device.getVendorId() == 0x15d9
                    && device.getProductId() == 0x00a3 && !device.isVirtual()
                    && device.isEnabled() && device.isFullKeyboard()) return true;
        }
        return false;
    }

    static boolean canControl(Context context) {
        return isOwner() && keyboardPresent(context);
    }

    static int getLevel() {
        return BacklightApplication.getLevel();
    }

    static int nextLevel(int level) {
        return level == 0 ? 20 : level == 20 ? 60 : level == 60 ? 100 : 0;
    }

    static CharSequence levelLabel(Context context, int level) {
        return level == 0 ? context.getText(R.string.off) : level + "%";
    }

    // Both callers and their listeners run on the application's main thread.
    static void setLevel(Context context, int level) {
        if (!canControl(context)) return;
        BacklightApplication.setLevel(level);
        for (Runnable listener : LISTENERS) {
            try {
                listener.run();
            } catch (RuntimeException error) {
                Log.w("UkeKeyboardBacklight", "Could not refresh brightness UI", error);
            }
        }
    }

    static void addListener(Runnable listener) {
        LISTENERS.add(listener);
    }

    static void removeListener(Runnable listener) {
        LISTENERS.remove(listener);
    }
}
