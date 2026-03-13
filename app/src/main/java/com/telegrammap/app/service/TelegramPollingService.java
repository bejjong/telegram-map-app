package com.telegrammap.app.service;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;

import com.telegrammap.app.R;
import com.telegrammap.app.api.ApiClient;
import com.telegrammap.app.api.KakaoGeoApi;
import com.telegrammap.app.api.TelegramClient;
import com.telegrammap.app.db.AppDatabase;
import com.telegrammap.app.model.LocationPin;
import com.telegrammap.app.ui.MainActivity;
import com.telegrammap.app.util.AddressExtractor;
import com.telegrammap.app.util.Prefs;

import org.drinkless.tdlib.TdApi;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import retrofit2.Response;

public class TelegramPollingService extends Service {

    private static final String TAG = "PollingService";
    private static final String CHANNEL_ID = "telegram_map_channel";
    private static final int NOTIF_ID = 1001;
    private static final long POLL_INTERVAL_MS = 5 * 60 * 1000L; // 5분

    private Handler handler;
    private ExecutorService executor;

    private final Runnable pollRunnable = new Runnable() {
        @Override
        public void run() {
            pollMessages();
            handler.postDelayed(this, POLL_INTERVAL_MS);
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        handler = new Handler(Looper.getMainLooper());
        executor = Executors.newSingleThreadExecutor();
        createNotificationChannel();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        startForeground(NOTIF_ID, buildNotification("채널 모니터링 중..."));
        handler.post(pollRunnable); // 즉시 1회 실행 후 5분 간격
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacks(pollRunnable);
        executor.shutdown();
        super.onDestroy();
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    // ── 폴링 로직 ─────────────────────────────────────────────

    private void pollMessages() {
        if (!TelegramClient.isReady()) {
            Log.w(TAG, "Telegram not ready, skipping poll");
            return;
        }

        String channelIdStr = Prefs.get(this, Prefs.KEY_TG_CHANNEL_ID, "");
        if (channelIdStr.isEmpty()) {
            Log.w(TAG, "Channel ID not set");
            return;
        }

        long chatId = Long.parseLong(channelIdStr);
        long lastMsgId = Prefs.getLong(this, Prefs.KEY_LAST_MSG_ID, 0L);

        TelegramClient.getChatMessages(chatId, lastMsgId, 20,
            new TelegramClient.SimpleCallback<TdApi.Messages>() {
                @Override
                public void onResult(TdApi.Messages messages) {
                    if (messages.messages == null || messages.messages.length == 0) return;

                    long newLastId = lastMsgId;
                    for (TdApi.Message msg : messages.messages) {
                        if (msg.id > lastMsgId) {
                            processMessage(msg);
                            if (msg.id > newLastId) newLastId = msg.id;
                        }
                    }

                    if (newLastId > lastMsgId) {
                        Prefs.setLong(TelegramPollingService.this, Prefs.KEY_LAST_MSG_ID, newLastId);
                    }

                    updateNotification("마지막 업데이트: " + getCurrentTime());
                }

                @Override
                public void onError(String error) {
                    Log.e(TAG, "Poll error: " + error);
                }
            }
        );
    }

    private void processMessage(TdApi.Message msg) {
        String text = extractText(msg);
        if (text == null || text.isEmpty()) return;

        String address = AddressExtractor.extractBestAddress(text);
        if (address == null) {
            Log.d(TAG, "No address found in: " + text);
            return;
        }

        Log.d(TAG, "Found address: " + address);

        // 중복 체크 (같은 주소가 5분 이내에 이미 저장됐는지)
        executor.execute(() -> {
            AppDatabase db = AppDatabase.getInstance(this);
            long fiveMinAgo = System.currentTimeMillis() - POLL_INTERVAL_MS;
            if (db.locationPinDao().countRecentByAddress(address, fiveMinAgo) > 0) {
                Log.d(TAG, "Duplicate address within 5min, skip: " + address);
                return;
            }

            geocodeAndSave(address, text, msg.date * 1000L);
        });
    }

    private void geocodeAndSave(String address, String rawMessage, long timestamp) {
        String kakaoKey = Prefs.get(this, Prefs.KEY_KAKAO_API_KEY, "");
        if (kakaoKey.isEmpty()) {
            Log.e(TAG, "Kakao API key not set");
            return;
        }

        try {
            Response<KakaoGeoApi.KakaoGeoResponse> resp =
                ApiClient.getKakaoGeoApi()
                    .searchAddress("KakaoAK " + kakaoKey, address)
                    .execute();

            if (!resp.isSuccessful() || resp.body() == null) return;

            KakaoGeoApi.KakaoGeoResponse body = resp.body();
            if (body.documents == null || body.documents.isEmpty()) {
                Log.w(TAG, "No geocoding result for: " + address);
                return;
            }

            KakaoGeoApi.Document doc = body.documents.get(0);
            double lat = Double.parseDouble(doc.y);
            double lng = Double.parseDouble(doc.x);

            LocationPin pin = new LocationPin(address, lat, lng, timestamp, rawMessage);
            AppDatabase.getInstance(this).locationPinDao().insert(pin);
            Log.i(TAG, "Saved pin: " + address + " -> " + lat + ", " + lng);

        } catch (Exception e) {
            Log.e(TAG, "Geocoding error", e);
        }
    }

    private String extractText(TdApi.Message msg) {
        if (msg.content instanceof TdApi.MessageText) {
            TdApi.FormattedText ft = ((TdApi.MessageText) msg.content).text;
            return ft != null ? ft.text : null;
        } else if (msg.content instanceof TdApi.MessageCaption) {
            // 이미지/영상에 캡션이 있는 경우
            return null; // 필요시 구현
        }
        return null;
    }

    // ── 알림 ─────────────────────────────────────────────────

    private void createNotificationChannel() {
        NotificationChannel channel = new NotificationChannel(
            CHANNEL_ID, "텔레그램 지도 모니터링",
            NotificationManager.IMPORTANCE_LOW
        );
        channel.setDescription("채널 메시지에서 위치를 추적합니다");
        getSystemService(NotificationManager.class).createNotificationChannel(channel);
    }

    private Notification buildNotification(String content) {
        Intent intent = new Intent(this, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(this, 0, intent,
            PendingIntent.FLAG_IMMUTABLE);

        return new NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_location)
            .setContentTitle("텔레그램 위치 추적")
            .setContentText(content)
            .setContentIntent(pi)
            .setOngoing(true)
            .build();
    }

    private void updateNotification(String content) {
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.notify(NOTIF_ID, buildNotification(content));
    }

    private String getCurrentTime() {
        java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat(
            "HH:mm", java.util.Locale.KOREA);
        return sdf.format(new java.util.Date());
    }
}
