package org.twentyonez.mqttCraft.security;

import org.twentyonez.mqttCraft.util.Base64Url;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;

public final class HmacService {
    public String sign(String topic, SecureEnvelope envelope, byte[] secret) {
        if (secret == null || secret.length == 0) throw new IllegalArgumentException("secret must not be empty");
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            return Base64Url.encode(mac.doFinal(canonical(topic, envelope).getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) { throw new IllegalStateException("HMAC unavailable", e); }
    }
    public boolean verify(String topic, SecureEnvelope envelope, byte[] secret) {
        try {
            byte[] expected = Base64Url.decode(sign(topic, envelope, secret), 32);
            byte[] supplied = Base64Url.decode(envelope.signature(), 32);
            return MessageDigest.isEqual(expected, supplied);
        } catch (IllegalArgumentException e) { return false; }
    }
    public String canonical(String topic, SecureEnvelope e) {
        return e.schema()+"\n"+topic+"\n"+e.keyId()+"\n"+e.timestamp()+"\n"+e.nonce()+"\n"+e.payload();
    }
}
