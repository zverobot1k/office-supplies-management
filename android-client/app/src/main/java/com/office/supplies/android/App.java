package com.office.supplies.android;

import android.app.Application;
import android.content.Intent;

import com.office.supplies.android.net.ApiClient;
import com.office.supplies.android.security.SessionManager;
import com.office.supplies.android.ui.LoginActivity;

public class App extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        SessionManager session = SessionManager.getInstance(this);
        ApiClient.init(this);
        session.setSessionExpiredHandler(() -> {
            Intent intent = new Intent(this, LoginActivity.class);
            intent.putExtra(LoginActivity.EXTRA_SESSION_EXPIRED, true);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
        });
    }
}
