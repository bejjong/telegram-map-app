package com.telegrammap.app.ui;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.telegrammap.app.util.Prefs;

public class SplashActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        boolean loggedIn = Prefs.getBool(this, Prefs.KEY_TG_LOGGED_IN, false);
        String kakaoKey = Prefs.get(this, Prefs.KEY_KAKAO_API_KEY, "");

        if (loggedIn && !kakaoKey.isEmpty()) {
            startActivity(new Intent(this, MainActivity.class));
        } else {
            startActivity(new Intent(this, LoginActivity.class));
        }
        finish();
    }
}
