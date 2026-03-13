package com.telegrammap.app.db;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;

import com.telegrammap.app.model.LocationPin;

import java.util.List;

@Dao
public interface LocationPinDao {

    @Insert
    void insert(LocationPin pin);

    // 전체 누적 핀 조회
    @Query("SELECT * FROM location_pins ORDER BY timestamp DESC")
    LiveData<List<LocationPin>> getAllPins();

    // 동기 조회 (서비스에서 사용)
    @Query("SELECT * FROM location_pins ORDER BY timestamp DESC")
    List<LocationPin> getAllPinsSync();

    // 특정 좌표 근방 핀 개수 (히트맵 색상 결정)
    @Query("SELECT COUNT(*) FROM location_pins " +
           "WHERE ABS(latitude - :lat) < 0.001 AND ABS(longitude - :lng) < 0.001")
    int countNearby(double lat, double lng);

    // 중복 방지: 같은 주소 + 5분 이내 메시지
    @Query("SELECT COUNT(*) FROM location_pins " +
           "WHERE address = :address AND timestamp > :since")
    int countRecentByAddress(String address, long since);

    @Query("DELETE FROM location_pins")
    void deleteAll();
}
