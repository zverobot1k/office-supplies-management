package com.office.supplies.android.security;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Шифрованное хранение refresh-токена: AES/GCM-ключ в Android Keystore,
 * в SharedPreferences лежат только Base64(IV) и Base64(шифротекст).
 */
public final class SecureTokenStorage {

    private static final String KEYSTORE = "AndroidKeyStore";
    private static final String KEY_ALIAS = "office_supplies_refresh_aes_key";
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final String PREFS = "secure_session";
    private static final String FIELD_IV = "refresh_iv";
    private static final String FIELD_CIPHER = "refresh_cipher";
    private static final int GCM_TAG_BITS = 128;

    private static volatile SecureTokenStorage instance;

    private final SharedPreferences preferences;

    private SecureTokenStorage(Context context) {
        this.preferences = context.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static SecureTokenStorage getInstance(Context context) {
        if (instance == null) {
            synchronized (SecureTokenStorage.class) {
                if (instance == null) {
                    instance = new SecureTokenStorage(context);
                }
            }
        }
        return instance;
    }

    public synchronized void save(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            clear();
            return;
        }
        try {
            SecretKey key = getOrCreateKey();
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, key);
            byte[] encrypted = cipher.doFinal(refreshToken.getBytes(StandardCharsets.UTF_8));
            preferences.edit()
                    .putString(FIELD_IV, Base64.encodeToString(cipher.getIV(), Base64.NO_WRAP))
                    .putString(FIELD_CIPHER, Base64.encodeToString(encrypted, Base64.NO_WRAP))
                    .apply();
        } catch (Exception exception) {
            clear();
            throw new IllegalStateException("Не удалось зашифровать refresh-токен", exception);
        }
    }

    public synchronized String load() {
        String ivValue = preferences.getString(FIELD_IV, null);
        String cipherValue = preferences.getString(FIELD_CIPHER, null);
        if (ivValue == null || cipherValue == null) {
            return null;
        }
        try {
            SecretKey key = getOrCreateKey();
            byte[] iv = Base64.decode(ivValue, Base64.NO_WRAP);
            byte[] encrypted = Base64.decode(cipherValue, Base64.NO_WRAP);
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_BITS, iv));
            return new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8);
        } catch (Exception exception) {
            clear();
            return null;
        }
    }

    public synchronized void clear() {
        preferences.edit().remove(FIELD_IV).remove(FIELD_CIPHER).apply();
    }

    private static SecretKey getOrCreateKey() throws Exception {
        KeyStore keyStore = KeyStore.getInstance(KEYSTORE);
        keyStore.load(null);
        if (keyStore.containsAlias(KEY_ALIAS)) {
            KeyStore.Entry entry = keyStore.getEntry(KEY_ALIAS, null);
            if (entry instanceof KeyStore.SecretKeyEntry secretKeyEntry) {
                return secretKeyEntry.getSecretKey();
            }
            keyStore.deleteEntry(KEY_ALIAS);
        }
        KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE);
        generator.init(new KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build());
        return generator.generateKey();
    }
}
