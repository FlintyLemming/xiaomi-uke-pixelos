/*
 * SPDX-FileCopyrightText: 2026 Xiaomi Pad 7 LineageOS contributors
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.ukeimeauto;

import android.app.Application;
import android.content.Context;
import android.content.Intent;
import android.hardware.input.InputManager;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;
import android.view.InputDevice;

public final class UkeImeAutoApplication extends Application implements InputManager.InputDeviceListener {
    private static final String TAG = "UkeImeAuto";
    private static final String SHOW_IME_WITH_HARD_KEYBOARD = "show_ime_with_hard_keyboard";

    private static UkeImeAutoApplication sInstance;

    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private InputManager mInputManager;

    @Override
    public void onCreate() {
        super.onCreate();

        sInstance = this;

        mInputManager = getSystemService(InputManager.class);
        if (mInputManager != null) {
            mInputManager.registerInputDeviceListener(this, mHandler);
            Log.i(TAG, "Keyboard auto persistent InputDeviceListener registered");
        } else {
            Log.e(TAG, "Keyboard auto InputManager unavailable");
        }

        scheduleEvaluate("app_create");
    }

    @Override
    public void onInputDeviceAdded(int deviceId) {
        Log.i(TAG, "Keyboard auto input added id=" + deviceId);
        scheduleEvaluate("input_added");
    }

    @Override
    public void onInputDeviceRemoved(int deviceId) {
        Log.i(TAG, "Keyboard auto input removed id=" + deviceId);
        scheduleEvaluate("input_removed");
    }

    @Override
    public void onInputDeviceChanged(int deviceId) {
        Log.i(TAG, "Keyboard auto input changed id=" + deviceId);
        scheduleEvaluate("input_changed");
    }

    static void handleBroadcast(Context context, Intent intent) {
        if (context == null || intent == null || intent.getAction() == null) {
            return;
        }

        String action = intent.getAction();
        Log.i(TAG, "Keyboard auto receiver action=" + action);

        UkeImeAutoApplication app = sInstance;
        if (app != null) {
            app.scheduleEvaluate(action);
        } else {
            evaluateAndApply(context.getApplicationContext(), action + "_direct");
        }
    }

    private void scheduleEvaluate(String reason) {
        scheduleOne(reason, 800L);
        scheduleOne(reason, 2500L);
        scheduleOne(reason, 5000L);
    }

    private void scheduleOne(final String reason, long delayMs) {
        mHandler.postDelayed(new Runnable() {
            @Override
            public void run() {
                evaluateAndApply(UkeImeAutoApplication.this, reason + "+" + delayMs + "ms");
            }
        }, delayMs);
    }

    private static void evaluateAndApply(Context context, String reason) {
        final boolean present = hasActivePhysicalKeyboard();
        final int wanted = present ? 0 : 1;

        int current = -1;
        try {
            current = Settings.Secure.getInt(
                    context.getContentResolver(),
                    SHOW_IME_WITH_HARD_KEYBOARD
            );
        } catch (Settings.SettingNotFoundException ignored) {
        }

        Log.i(TAG, "Keyboard auto persistent reason=" + reason
                + " physical_keyboard_present=" + present
                + " current=" + current
                + " wanted=" + wanted);

        if (current == wanted) {
            return;
        }

        Settings.Secure.putInt(
                context.getContentResolver(),
                SHOW_IME_WITH_HARD_KEYBOARD,
                wanted
        );

        Log.i(TAG, "Keyboard auto persistent set " + SHOW_IME_WITH_HARD_KEYBOARD + "=" + wanted);
    }

    private static boolean hasActivePhysicalKeyboard() {
        final int[] ids = InputDevice.getDeviceIds();

        for (int id : ids) {
            final InputDevice d = InputDevice.getDevice(id);
            if (d == null || !d.isPhysicalDevice() || !d.isEnabled()) {
                continue;
            }

            final String name = d.getName() != null ? d.getName() : "";

            // Pogo and USB keyboards have no Bluetooth address. Match capabilities,
            // not transport, manufacturer, name or controller IDs.
            final boolean match = d.isFullKeyboard();

            if (match) {
                Log.i(TAG, "Keyboard auto persistent keyboard found:"
                        + " id=" + id
                        + " name=" + name
                        + " sources=0x" + Integer.toHexString(d.getSources())
                        + " keyboardType=" + d.getKeyboardType()
                        + " descriptor=" + d.getDescriptor());
                return true;
            }
        }

        return false;
    }
}
