package com.fastaccess.helper;

import androidx.annotation.NonNull;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;

import okio.ByteString;

/**
 * Values that tie an OAuth redirect to the login request that caused it (state and PKCE, RFC 7636).
 */
public class OAuthHelper {

    private static final SecureRandom RANDOM = new SecureRandom();

    @NonNull public static String randomToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return base64Url(ByteString.of(bytes));
    }

    @NonNull public static String codeChallenge(@NonNull String codeVerifier) {
        return base64Url(ByteString.of(codeVerifier.getBytes(StandardCharsets.US_ASCII)).sha256());
    }

    @NonNull private static String base64Url(@NonNull ByteString bytes) {
        return bytes.base64Url().replace("=", "");
    }
}
