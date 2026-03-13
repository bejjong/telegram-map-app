package com.telegrammap.app.model;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "location_pins")
public class LocationPin {
    @PrimaryKey(autoGenerate = true)
    public long id;

    public String address;       // 원본 주소 텍스트
    public double latitude;
    public double longitude;
    public long timestamp;       // 메시지 수신 시각
    public String rawMessage;    // 원본 메시지 (디버깅용)

    public LocationPin(String address, double latitude, double longitude,
                       long timestamp, String rawMessage) {
        this.address = address;
        this.latitude = latitude;
        this.longitude = longitude;
        this.timestamp = timestamp;
        this.rawMessage = rawMessage;
    }
}
