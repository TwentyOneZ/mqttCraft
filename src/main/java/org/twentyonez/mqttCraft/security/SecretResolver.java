package org.twentyonez.mqttCraft.security;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

public class SecretResolver {
    public Optional<byte[]> resolve(String envName, String fileName) {
        boolean env = envName != null && !envName.isBlank(), file = fileName != null && !fileName.isBlank();
        if (env && file) throw new IllegalArgumentException("secret-env and secret-file are mutually exclusive");
        String value;
        if (env) value = System.getenv(envName);
        else if (file) {
            try { value = Files.readString(Path.of(fileName), StandardCharsets.UTF_8).replaceFirst("(?:\\r\\n|\\n|\\r)$", ""); }
            catch (IOException e) { return Optional.empty(); }
        } else return Optional.empty();
        if (value == null || value.isEmpty()) return Optional.empty();
        return Optional.of(value.getBytes(StandardCharsets.UTF_8));
    }
}
