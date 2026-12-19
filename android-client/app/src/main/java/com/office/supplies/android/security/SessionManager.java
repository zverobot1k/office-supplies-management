package com.office.supplies.android.security;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import com.office.supplies.android.model.ApiModels;

/**
 * Состояние сессии в памяти процесса.
 * Access JWT никогда не сохраняется на диск. Refresh-токен хранится только в зашифрованном виде.
 */
public final class SessionManager {

    private static volatile SessionManager instance;

    private final SecureTokenStorage storage;
    private volatile String accessToken;
    private volatile String refreshToken;
    private volatile ApiModels.UserResponse currentUser;
    private volatile Runnable sessionExpiredHandler;

    private SessionManager(Context context) {
        this.storage = SecureTokenStorage.getInstance(context);
        this.refreshToken = storage.load();
    }

    public static SessionManager getInstance(Context context) {
        if (instance == null) {
            synchronized (SessionManager.class) {
                if (instance == null) {
                    instance = new SessionManager(context.getApplicationContext());
                }
            }
        }
        return instance;
    }

    public String getAccessToken() {
        return accessToken;
    }

    public String getRefreshToken() {
        return refreshToken;
    }

    public boolean hasRefreshToken() {
        return refreshToken != null && !refreshToken.isBlank();
    }

    public boolean hasAccessToken() {
        return accessToken != null && !accessToken.isBlank();
    }

    public ApiModels.UserResponse getCurrentUser() {
        return currentUser;
    }

    public void setCurrentUser(ApiModels.UserResponse user) {
        this.currentUser = user;
    }

    public void saveTokens(ApiModels.TokenPair pair) {
        if (pair == null || pair.accessToken == null || pair.refreshToken == null) {
            throw new IllegalStateException("Сервер вернул неполную пару токенов");
        }
        this.accessToken = pair.accessToken;
        this.refreshToken = pair.refreshToken;
        storage.save(pair.refreshToken);
    }

    public void clear() {
        this.accessToken = null;
        this.refreshToken = null;
        this.currentUser = null;
        storage.clear();
    }

    public boolean isAdmin() {
        ApiModels.UserResponse user = currentUser;
        return user != null && "ADMIN".equals(user.role);
    }

    public boolean canEdit() {
        ApiModels.UserResponse user = currentUser;
        return user != null && ("ADMIN".equals(user.role) || "EDITOR".equals(user.role));
    }

    public void setSessionExpiredHandler(Runnable handler) {
        this.sessionExpiredHandler = handler;
    }

    /**
     * Вызывается при неуспешном refresh: локальная сессия удаляется, UI уходит на экран входа.
     */
    public void expireSession() {
        clear();
        Runnable handler = sessionExpiredHandler;
        if (handler != null) {
            new Handler(Looper.getMainLooper()).post(handler);
        }
    }
}
