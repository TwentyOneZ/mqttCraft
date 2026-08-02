package org.twentyonez.mqttCraft.util;

import java.util.Base64;

public final class Base64Url {
    private Base64Url() {}

    public static String encode(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public static byte[] decode(String value, int maximumBytes) {
        if (value == null || value.indexOf('=') >= 0 || !value.matches("[A-Za-z0-9_-]*") || value.length() % 4 == 1) {
            throw new IllegalArgumentException("invalid base64url without padding");
        }
        byte[] decoded;
        try { decoded = Base64.getUrlDecoder().decode(value); }
        catch (IllegalArgumentException e) { throw new IllegalArgumentException("invalid base64url without padding", e); }
        if (decoded.length > maximumBytes) throw new IllegalArgumentException("decoded payload exceeds limit");
        if (!encode(decoded).equals(value)) throw new IllegalArgumentException("non-canonical base64url");
        return decoded;
    }
}
