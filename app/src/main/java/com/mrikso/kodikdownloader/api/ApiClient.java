package com.mrikso.kodikdownloader.api;

import com.mrikso.kodikdownloader.service.KodikService;
import java.util.concurrent.TimeUnit;
import okhttp3.OkHttpClient;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public class ApiClient {

    private final KodikService kodikService;
    public static ApiClient instance;

    public static ApiClient getInstance() {
        if (instance == null) {
            instance = new ApiClient();
        }
        return instance;
    }

    public ApiClient() {
        kodikService =
                new Retrofit.Builder()
                        .baseUrl("https://kodik-api.com")
                        .client(getClient())
                        .addConverterFactory(GsonConverterFactory.create())
                        .build()
                        .create(KodikService.class);
    }

    public KodikService getKodikService() {
        return kodikService;
    }

    private OkHttpClient getClient() {
        return new OkHttpClient.Builder()
                .followRedirects(true)
                .connectTimeout(15L, TimeUnit.SECONDS)
                .readTimeout(20L, TimeUnit.SECONDS)
                .callTimeout(25L, TimeUnit.SECONDS)
                .build();
    }
}
