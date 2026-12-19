package com.office.supplies.android.net;

import com.office.supplies.android.model.ApiModels;
import com.office.supplies.android.security.SessionManager;

import java.io.IOException;

import okhttp3.Authenticator;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.Route;
import retrofit2.Call;

/**
 * Обрабатывает HTTP 401: однократно обновляет пару токенов через refresh-токен,
 * синхронизирует параллельные refresh-запросы и повторяет исходный запрос один раз.
 */
public final class TokenAuthenticator implements Authenticator {

    private final SessionManager session;
    private final OfficeSuppliesApi refreshApi;
    private final Object refreshLock = new Object();

    public TokenAuthenticator(SessionManager session, OfficeSuppliesApi refreshApi) {
        this.session = session;
        this.refreshApi = refreshApi;
    }

    @Override
    public Request authenticate(Route route, Response response) throws IOException {
        Request request = response.request();
        String path = request.url().encodedPath();
        if (path.endsWith("/auth/login") || path.endsWith("/auth/refresh") || path.endsWith("/auth/logout")) {
            return null;
        }
        if (responseCount(response) >= 2) {
            return null;
        }

        synchronized (refreshLock) {
            String refreshToken = session.getRefreshToken();
            if (refreshToken == null || refreshToken.isBlank()) {
                return null;
            }
            String requestToken = extractBearer(request.header("Authorization"));
            String currentAccess = session.getAccessToken();
            // Пока этот поток ждал блокировку, другой поток уже обновил access JWT.
            if (requestToken != null && currentAccess != null && !requestToken.equals(currentAccess)) {
                return request.newBuilder()
                        .header("Authorization", "Bearer " + currentAccess)
                        .build();
            }

            try {
                Call<ApiModels.TokenPair> refreshCall = refreshApi.refresh(
                        new ApiModels.RefreshRequest(refreshToken));
                retrofit2.Response<ApiModels.TokenPair> refreshResponse = refreshCall.execute();
                ApiModels.TokenPair pair = refreshResponse.body();
                if (!refreshResponse.isSuccessful() || pair == null
                        || pair.accessToken == null || pair.refreshToken == null) {
                    session.expireSession();
                    return null;
                }
                session.saveTokens(pair);
                return request.newBuilder()
                        .header("Authorization", "Bearer " + pair.accessToken)
                        .build();
            } catch (IOException | RuntimeException exception) {
                session.expireSession();
                return null;
            }
        }
    }

    private static String extractBearer(String header) {
        if (header == null) {
            return null;
        }
        return header.startsWith("Bearer ") ? header.substring(7) : header;
    }

    private static int responseCount(Response response) {
        int count = 1;
        Response prior = response.priorResponse();
        while (prior != null) {
            count++;
            prior = prior.priorResponse();
        }
        return count;
    }
}
