package com.telegrammap.app.util;

import android.content.Context;
import android.content.SharedPreferences;

public class Prefs {
    private static final String PREF_NAME = "telegram_map_prefs";

    // Telegram
    public static final String KEY_TG_API_ID     = "tg_api_id";
    public static final String KEY_TG_API_HASH   = "tg_api_hash";
    public static final String KEY_TG_PHONE      = "tg_phone";
    public static final String KEY_TG_CHANNEL_ID = "tg_channel_id";
    public static final String KEY_TG_LOGGED_IN  = "tg_logged_in";
    public static final String KEY_LAST_MSG_ID   = "last_msg_id";

    // Kakao
    public static final String KEY_KAKAO_API_KEY = "kakao_api_key";

    // Naver
    public static final String KEY_NAVER_CLIENT_ID = "naver_client_id";

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public static void set(Context ctx, String key, String value) {
        prefs(ctx).edit().putString(key, value).apply();
    }

    public static String get(Context ctx, String key, String def) {
        return prefs(ctx).getString(key, def);
    }

    public static void setLong(Context ctx, String key, long value) {
        prefs(ctx).edit().putLong(key, value).apply();
    }

    public static long getLong(Context ctx, String key, long def) {
        return prefs(ctx).getLong(key, def);
    }

    public static void setBool(Context ctx, String key, boolean value) {
        prefs(ctx).edit().putBoolean(key, value).apply();
    }

    public static boolean getBool(Context ctx, String key, boolean def) {
        return prefs(ctx).getBoolean(key, def);
    }
}
