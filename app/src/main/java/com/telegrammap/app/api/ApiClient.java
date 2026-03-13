package com.telegrammap.app.api;

import okhttp3.OkHttpClient;
import okhttp3.logging.HttpLoggingInterceptor;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public class ApiClient {

    private static final String KAKAO_BASE_URL = "https://dapi.kakao.com/";

    private static Retrofit kakaoRetrofit;

    public static KakaoGeoApi getKakaoGeoApi() {
        if (kakaoRetrofit == null) {
            HttpLoggingInterceptor logging = new HttpLoggingInterceptor();
            logging.setLevel(HttpLoggingInterceptor.Level.BASIC);

            OkHttpClient client = new OkHttpClient.Builder()
                    .addInterceptor(logging)
                    .build();

            kakaoRetrofit = new Retrofit.Builder()
                    .baseUrl(KAKAO_BASE_URL)
                    .client(client)
                    .addConverterFactory(GsonConverterFactory.create())
                    .build();
        }
        return kakaoRetrofit.create(KakaoGeoApi.class);
    }
}
