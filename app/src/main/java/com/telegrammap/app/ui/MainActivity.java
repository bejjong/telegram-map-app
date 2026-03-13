package com.telegrammap.app.ui;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.Observer;

import com.naver.maps.geometry.LatLng;
import com.naver.maps.map.CameraAnimation;
import com.naver.maps.map.CameraUpdate;
import com.naver.maps.map.MapView;
import com.naver.maps.map.NaverMap;
import com.naver.maps.map.OnMapReadyCallback;
import com.naver.maps.map.overlay.CircleOverlay;
import com.naver.maps.map.overlay.InfoWindow;
import com.naver.maps.map.overlay.Marker;
import com.telegrammap.app.R;
import com.telegrammap.app.databinding.ActivityMainBinding;
import com.telegrammap.app.db.AppDatabase;
import com.telegrammap.app.model.LocationPin;
import com.telegrammap.app.service.TelegramPollingService;
import com.telegrammap.app.util.Prefs;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class MainActivity extends AppCompatActivity implements OnMapReadyCallback {

    private ActivityMainBinding binding;
    private NaverMap naverMap;
    private MapView mapView;

    // 현재 지도에 표시된 오버레이들
    private final List<CircleOverlay> circleOverlays = new ArrayList<>();
    private final List<Marker> markerOverlays = new ArrayList<>();
    private InfoWindow infoWindow;

    // 좌표 → 누적 횟수 맵 (히트맵 색상 계산용)
    // key: "lat,lng" (소수점 3자리 반올림)
    private final Map<String, Integer> heatMap = new HashMap<>();

    private static final double CLUSTER_RADIUS = 0.001; // ~111m

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        setSupportActionBar(binding.toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle("텔레그램 위치 지도");
        }

        mapView = binding.mapView;
        mapView.onCreate(savedInstanceState);
        mapView.getMapAsync(this);

        // 채널 설정 안 됐으면 안내
        String channelId = Prefs.get(this, Prefs.KEY_TG_CHANNEL_ID, "");
        if (channelId.isEmpty()) {
            binding.bannerChannelNotSet.setVisibility(View.VISIBLE);
            binding.bannerChannelNotSet.setOnClickListener(v -> showChannelDialog());
        }

        // 폴링 서비스 시작
        startForegroundService(new Intent(this, TelegramPollingService.class));
    }

    @Override
    public void onMapReady(NaverMap map) {
        this.naverMap = map;

        // 지도 기본 설정
        naverMap.setMapType(NaverMap.MapType.Basic);
        naverMap.getUiSettings().setZoomControlEnabled(true);
        naverMap.getUiSettings().setCompassEnabled(true);
        naverMap.getUiSettings().setScaleBarEnabled(true);

        infoWindow = new InfoWindow();
        infoWindow.setAdapter(new InfoWindow.DefaultTextAdapter(this));

        // DB 관찰 시작
        observePins();
    }

    // ── DB LiveData 관찰 ─────────────────────────────────────

    private void observePins() {
        AppDatabase.getInstance(this)
            .locationPinDao()
            .getAllPins()
            .observe(this, pins -> {
                if (naverMap != null) {
                    renderPins(pins);
                    updateStats(pins);
                }
            });
    }

    private void renderPins(List<LocationPin> pins) {
        // 기존 오버레이 제거
        for (CircleOverlay c : circleOverlays) c.setMap(null);
        for (Marker m : markerOverlays) m.setMap(null);
        circleOverlays.clear();
        markerOverlays.clear();
        heatMap.clear();

        if (pins == null || pins.isEmpty()) return;

        // 클러스터 카운트 계산
        for (LocationPin pin : pins) {
            String key = clusterKey(pin.latitude, pin.longitude);
            heatMap.put(key, heatMap.getOrDefault(key, 0) + 1);
        }

        // 오버레이 렌더링
        for (LocationPin pin : pins) {
            String key = clusterKey(pin.latitude, pin.longitude);
            int count = heatMap.getOrDefault(key, 1);

            drawPin(pin, count);
        }
    }

    private void drawPin(LocationPin pin, int clusterCount) {
        LatLng pos = new LatLng(pin.latitude, pin.longitude);

        // 원 크기: 기본 30m, 많을수록 약간 증가
        double radiusMeters = 30 + Math.min(clusterCount * 5, 70); // max 100m

        CircleOverlay circle = new CircleOverlay();
        circle.setCenter(pos);
        circle.setRadius(radiusMeters);
        circle.setColor(getHeatColor(clusterCount, 0x99)); // 60% 투명도
        circle.setOutlineColor(getHeatColor(clusterCount, 0xFF));
        circle.setOutlineWidth(2);
        circle.setMap(naverMap);
        circleOverlays.add(circle);

        // 마커 (클릭 시 정보창)
        Marker marker = new Marker();
        marker.setPosition(pos);
        marker.setWidth(28);
        marker.setHeight(38);
        marker.setAlpha(0.0f); // 마커 아이콘 숨김, 원만 보이도록
        marker.setOnClickListener(overlay -> {
            String time = new SimpleDateFormat("MM/dd HH:mm", Locale.KOREA)
                .format(new Date(pin.timestamp));
            infoWindow.setAdapter(new InfoWindow.DefaultTextAdapter(this) {
                @Override
                public CharSequence getText(InfoWindow iw) {
                    return pin.address + "\n" + time
                        + (clusterCount > 1 ? "\n누적 " + clusterCount + "회" : "");
                }
            });
            infoWindow.open(marker);
            return true;
        });
        marker.setMap(naverMap);
        markerOverlays.add(marker);
    }

    /**
     * 히트맵 색상: 파랑(1) → 노랑(중간) → 빨강(많음)
     * count 기반, max는 동적으로 계산.
     */
    private int getHeatColor(int count, int alpha) {
        // 최대 카운트 찾기
        int maxCount = 1;
        for (int v : heatMap.values()) if (v > maxCount) maxCount = v;

        float ratio = (float) (count - 1) / Math.max(maxCount - 1, 1); // 0.0 ~ 1.0

        int r, g, b;
        if (ratio < 0.5f) {
            // 파랑 → 노랑
            float t = ratio * 2f;
            r = (int)(255 * t);
            g = (int)(255 * t);
            b = (int)(255 * (1f - t));
        } else {
            // 노랑 → 빨강
            float t = (ratio - 0.5f) * 2f;
            r = 255;
            g = (int)(255 * (1f - t));
            b = 0;
        }

        return Color.argb(alpha, r, g, b);
    }

    private String clusterKey(double lat, double lng) {
        // 소수점 3자리 (약 111m 단위) 반올림
        long latKey = Math.round(lat / CLUSTER_RADIUS);
        long lngKey = Math.round(lng / CLUSTER_RADIUS);
        return latKey + "," + lngKey;
    }

    // ── UI 업데이트 ──────────────────────────────────────────

    private void updateStats(List<LocationPin> pins) {
        int total = pins != null ? pins.size() : 0;
        binding.tvStats.setText("누적 위치: " + total + "개");
    }

    // ── 채널 ID 설정 다이얼로그 ──────────────────────────────

    private void showChannelDialog() {
        android.widget.EditText et = new android.widget.EditText(this);
        et.setHint("-1001234567890  또는  @채널username");
        String saved = Prefs.get(this, Prefs.KEY_TG_CHANNEL_ID, "");
        et.setText(saved);

        new AlertDialog.Builder(this)
            .setTitle("채널 설정")
            .setMessage("모니터링할 텔레그램 채널의 ID 또는 username을 입력하세요.\n\n" +
                        "채널 ID 확인 방법:\n" +
                        "1. @userinfobot 에게 채널을 전달\n" +
                        "2. 또는 아래 username 형식: @mychannel")
            .setView(et)
            .setPositiveButton("저장", (d, w) -> {
                String input = et.getText().toString().trim();
                if (!input.isEmpty()) {
                    if (input.startsWith("@")) {
                        // username 형식 → ID 조회
                        resolveChannelUsername(input.substring(1));
                    } else {
                        Prefs.set(this, Prefs.KEY_TG_CHANNEL_ID, input);
                        binding.bannerChannelNotSet.setVisibility(View.GONE);
                    }
                }
            })
            .setNegativeButton("취소", null)
            .show();
    }

    private void resolveChannelUsername(String username) {
        com.telegrammap.app.api.TelegramClient.searchChat(username,
            new com.telegrammap.app.api.TelegramClient.SimpleCallback<Long>() {
                @Override
                public void onResult(Long chatId) {
                    runOnUiThread(() -> {
                        Prefs.set(MainActivity.this, Prefs.KEY_TG_CHANNEL_ID, String.valueOf(chatId));
                        binding.bannerChannelNotSet.setVisibility(View.GONE);
                        android.widget.Toast.makeText(MainActivity.this,
                            "채널 연결됨 (ID: " + chatId + ")", android.widget.Toast.LENGTH_SHORT).show();
                    });
                }
                @Override
                public void onError(String error) {
                    runOnUiThread(() ->
                        android.widget.Toast.makeText(MainActivity.this,
                            "채널 검색 실패: " + error, android.widget.Toast.LENGTH_LONG).show()
                    );
                }
            });
    }

    // ── 메뉴 ─────────────────────────────────────────────────

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.main_menu, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.action_channel) {
            showChannelDialog();
            return true;
        } else if (id == R.id.action_clear) {
            new AlertDialog.Builder(this)
                .setTitle("전체 삭제")
                .setMessage("저장된 모든 위치 데이터를 삭제할까요?")
                .setPositiveButton("삭제", (d, w) -> {
                    new Thread(() ->
                        AppDatabase.getInstance(this).locationPinDao().deleteAll()
                    ).start();
                })
                .setNegativeButton("취소", null)
                .show();
            return true;
        } else if (id == R.id.action_fit) {
            fitCameraToAllPins();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void fitCameraToAllPins() {
        if (circleOverlays.isEmpty() || naverMap == null) return;
        // 전체 핀의 중심으로 이동
        double sumLat = 0, sumLng = 0;
        for (Marker m : markerOverlays) {
            sumLat += m.getPosition().latitude;
            sumLng += m.getPosition().longitude;
        }
        int n = markerOverlays.size();
        if (n == 0) return;
        CameraUpdate update = CameraUpdate.scrollTo(new LatLng(sumLat / n, sumLng / n))
            .animate(CameraAnimation.Easing);
        naverMap.moveCamera(update);
    }

    // ── MapView 생명주기 ─────────────────────────────────────

    @Override protected void onStart()  { super.onStart();  mapView.onStart(); }
    @Override protected void onResume() { super.onResume(); mapView.onResume(); }
    @Override protected void onPause()  { super.onPause();  mapView.onPause(); }
    @Override protected void onStop()   { super.onStop();   mapView.onStop(); }
    @Override protected void onDestroy(){ super.onDestroy(); mapView.onDestroy(); }
    @Override public void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        mapView.onSaveInstanceState(out);
    }
    @Override public void onLowMemory() { super.onLowMemory(); mapView.onLowMemory(); }
}
