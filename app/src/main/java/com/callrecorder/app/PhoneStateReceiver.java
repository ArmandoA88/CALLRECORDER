package com.callrecorder.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.telephony.TelephonyManager;

public class PhoneStateReceiver extends BroadcastReceiver {
    static final String PREFS = "call_recorder";
    static final String KEY_AUTO_ENABLED = "auto_enabled";

    @Override
    public void onReceive(Context context, Intent intent) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (!prefs.getBoolean(KEY_AUTO_ENABLED, false)) {
            return;
        }

        Intent serviceIntent = new Intent(context, CallMonitorService.class);
        serviceIntent.setAction(CallMonitorService.ACTION_PHONE_STATE);

        if (TelephonyManager.ACTION_PHONE_STATE_CHANGED.equals(intent.getAction())) {
            serviceIntent.putExtra(
                    TelephonyManager.EXTRA_STATE,
                    intent.getStringExtra(TelephonyManager.EXTRA_STATE)
            );
        }

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(serviceIntent);
            } else {
                context.startService(serviceIntent);
            }
        } catch (RuntimeException ignored) {
            // Newer Android versions may block background microphone service starts.
        }
    }
}
