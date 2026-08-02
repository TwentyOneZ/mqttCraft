package org.twentyonez.mqttCraft.security;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.twentyonez.mqttCraft.util.Base64Url;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

public record SecureEnvelope(int schema, @JsonProperty("key_id") String keyId, long timestamp,
                             String nonce, String payload, String signature) {
    private static final ObjectMapper JSON = new ObjectMapper().enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
    @JsonCreator public SecureEnvelope {}
    public static SecureEnvelope unsigned(String keyId, long timestamp, String nonce, String payload) {
        return new SecureEnvelope(1, keyId, timestamp, nonce, payload, "");
    }
    public SecureEnvelope signed(String value) { return new SecureEnvelope(schema, keyId, timestamp, nonce, payload, value); }
    public byte[] toJson() {
        try { return JSON.writeValueAsString(this).getBytes(StandardCharsets.UTF_8); }
        catch (IOException e) { throw new IllegalStateException("cannot serialize envelope", e); }
    }
    public static SecureEnvelope parse(byte[] bytes, int maximumBytes) {
        if (bytes == null || bytes.length == 0 || bytes.length > maximumBytes) throw new IllegalArgumentException("invalid envelope size");
        try {
            SecureEnvelope e = JSON.readValue(bytes, SecureEnvelope.class);
            e.validate(); return e;
        } catch (IOException | RuntimeException ex) { throw new IllegalArgumentException("invalid envelope JSON", ex); }
    }
    public void validate() {
        if (schema != 1) throw new IllegalArgumentException("unsupported schema");
        if (keyId == null || keyId.isBlank() || keyId.length() > 128) throw new IllegalArgumentException("invalid key_id");
        if (timestamp <= 0) throw new IllegalArgumentException("invalid timestamp");
        try { if (!UUID.fromString(nonce).toString().equals(nonce)) throw new IllegalArgumentException("invalid nonce"); }
        catch (RuntimeException e) { throw new IllegalArgumentException("invalid nonce", e); }
        Base64Url.decode(payload, Integer.MAX_VALUE);
        if (signature == null) throw new IllegalArgumentException("missing signature");
        if (!signature.isEmpty() && Base64Url.decode(signature, 32).length != 32) throw new IllegalArgumentException("invalid signature length");
    }
}
