package com.office.supplies.android.net;

import android.content.Context;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.office.supplies.android.BuildConfig;
import com.office.supplies.android.security.SessionManager;

import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

/**
 * Единая точка создания Retrofit/OkHttp. Base URL берётся из BuildConfig:
 * debug — http://10.0.2.2:8080/api/, release — HTTPS.
 */
public final class ApiClient {

    private static volatile OfficeSuppliesApi api;
    private static volatile OfficeSuppliesApi refreshApi;
    private static volatile Gson gson;
    private static volatile SessionManager session;

    private ApiClient() {
    }

    public static void init(Context context) {
        session = SessionManager.getInstance(context.getApplicationContext());
    }

    public static Gson gson() {
        Gson local = gson;
        if (local == null) {
            synchronized (ApiClient.class) {
                if (gson == null) {
                    gson = new GsonBuilder().create();
                }
                local = gson;
            }
        }
        return local;
    }

    public static OfficeSuppliesApi api() {
        OfficeSuppliesApi local = api;
        if (local == null) {
            synchronized (ApiClient.class) {
                if (api == null) {
                    if (session == null) {
                        throw new IllegalStateException("ApiClient.init(context) не вызван");
                    }
                    OfficeSuppliesApi plainRefreshApi = buildRefreshApi();
                    refreshApi = plainRefreshApi;
                    OkHttpClient client = baseClientBuilder()
                            .addInterceptor(new AuthInterceptor(session))
                            .authenticator(new TokenAuthenticator(session, plainRefreshApi))
                            .build();
                    api = buildRetrofit(client);
                }
                local = api;
            }
        }
        return local;
    }

    public static OfficeSuppliesApi refreshApi() {
        if (refreshApi == null) {
            api();
        }
        return refreshApi;
    }

    private static OfficeSuppliesApi buildRefreshApi() {
        OkHttpClient client = baseClientBuilder().build();
        return buildRetrofit(client);
    }

    private static OkHttpClient.Builder baseClientBuilder() {
        return new OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS);
    }

    private static OfficeSuppliesApi buildRetrofit(OkHttpClient client) {
        return new Retrofit.Builder()
                .baseUrl(BuildConfig.API_BASE_URL)
                .client(client)
                .addConverterFactory(GsonConverterFactory.create(gson()))
                .build()
                .create(OfficeSuppliesApi.class);
    }
}
