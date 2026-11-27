/* SPDX-License-Identifier: Apache-2.0 */
package org.lineageos.uke.keyboardbacklight;

import android.app.Application;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.PowerManager;
import android.os.SystemProperties;
import android.os.UserHandle;
import android.util.Log;

public final class BacklightApplication extends Application {
    static final String LEVEL_PROPERTY = "persist.sys.uke.keyboard_backlight";
    static final String AWAKE_PROPERTY = "sys.uke.keyboard_backlight_awake";
    private static final String TAG = "UkeKeyboardBacklight";

    private final BroadcastReceiver mScreenReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            publishAwake(Intent.ACTION_SCREEN_ON.equals(intent.getAction()));
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        // One monitor for the physical display; secondary users cannot race it.
        if (UserHandle.myUserId() != UserHandle.USER_SYSTEM) return;
        IntentFilter filter = new IntentFilter(Intent.ACTION_SCREEN_ON);
        filter.addAction(Intent.ACTION_SCREEN_OFF);
        registerReceiver(mScreenReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        publishCurrentAwake();
    }

    void publishCurrentAwake() {
        if (UserHandle.myUserId() != UserHandle.USER_SYSTEM) return;
        PowerManager power = getSystemService(PowerManager.class);
        publishAwake(power != null && power.isInteractive());
    }

    private void publishAwake(boolean awake) {
        try {
            SystemProperties.set(AWAKE_PROPERTY, Boolean.toString(awake));
        } catch (RuntimeException error) {
            Log.e(TAG, "Unable to publish screen state; worker defaults to Off", error);
        }
    }

    static int getLevel() {
        int level = SystemProperties.getInt(LEVEL_PROPERTY, 0);
        return level == 20 || level == 60 || level == 100 ? level : 0;
    }

    static void setLevel(int level) {
        if (level != 0 && level != 20 && level != 60 && level != 100) {
            throw new IllegalArgumentException("Unsupported backlight level");
        }
        SystemProperties.set(LEVEL_PROPERTY, Integer.toString(level));
    }
}
