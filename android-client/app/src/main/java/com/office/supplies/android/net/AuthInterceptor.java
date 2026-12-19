package com.office.supplies.android.net;

import com.office.supplies.android.security.SessionManager;

import java.io.IOException;
import java.util.UUID;

import okhttp3.Interceptor;
import okhttp3.Request;
import okhttp3.Response;

/**
 * Добавляет Bearer access JWT (если сессия активна) и correlation ID к каждому запросу.
 * Токены и пароли не логируются.
 */
public final class AuthInterceptor implements Interceptor {

    private final SessionManager session;

    public AuthInterceptor(SessionManager session) {
        this.session = session;
    }

    @Override
    public Response intercept(Chain chain) throws IOException {
        Request original = chain.request();
        Request.Builder builder = original.newBuilder();
        if (original.header("X-Correlation-Id") == null) {
            builder.header("X-Correlation-Id", UUID.randomUUID().toString());
        }
        String accessToken = session.getAccessToken();
        if (accessToken != null && !accessToken.isBlank() && original.header("Authorization") == null) {
            builder.header("Authorization", "Bearer " + accessToken);
        }
        return chain.proceed(builder.build());
    }
}
