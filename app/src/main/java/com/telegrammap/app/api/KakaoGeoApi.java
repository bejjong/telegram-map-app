package com.telegrammap.app.api;

import com.google.gson.annotations.SerializedName;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.GET;
import retrofit2.http.Header;
import retrofit2.http.Query;

public interface KakaoGeoApi {

    @GET("v2/local/search/address.json")
    Call<KakaoGeoResponse> searchAddress(
            @Header("Authorization") String apiKey,
            @Query("query") String query
    );

    // ── Response Models ──────────────────────────────────────
    class KakaoGeoResponse {
        @SerializedName("documents")
        public List<Document> documents;
    }

    class Document {
        @SerializedName("address")
        public Address address;

        @SerializedName("road_address")
        public RoadAddress roadAddress;

        @SerializedName("x")
        public String x; // 경도 (longitude)

        @SerializedName("y")
        public String y; // 위도 (latitude)
    }

    class Address {
        @SerializedName("address_name")
        public String addressName;
        @SerializedName("x")
        public String x;
        @SerializedName("y")
        public String y;
    }

    class RoadAddress {
        @SerializedName("address_name")
        public String addressName;
        @SerializedName("x")
        public String x;
        @SerializedName("y")
        public String y;
    }
}
