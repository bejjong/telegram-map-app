package com.telegrammap.app.service;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.telegrammap.app.util.Prefs;

public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
            if (Prefs.getBool(context, Prefs.KEY_TG_LOGGED_IN, false)) {
                Intent serviceIntent = new Intent(context, TelegramPollingService.class);
                context.startForegroundService(serviceIntent);
            }
        }
    }
}
