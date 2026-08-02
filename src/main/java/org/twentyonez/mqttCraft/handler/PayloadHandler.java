package org.twentyonez.mqttCraft.handler;

public interface PayloadHandler {
    String commandFor(byte[] payload, String base64UrlPayload);
}
