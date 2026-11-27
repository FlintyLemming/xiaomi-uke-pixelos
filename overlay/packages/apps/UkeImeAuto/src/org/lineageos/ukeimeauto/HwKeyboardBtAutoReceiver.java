/*
 * SPDX-FileCopyrightText: 2026 Xiaomi Pad 7 LineageOS contributors
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.ukeimeauto;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public final class HwKeyboardBtAutoReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        UkeImeAutoApplication.handleBroadcast(context, intent);
    }
}
