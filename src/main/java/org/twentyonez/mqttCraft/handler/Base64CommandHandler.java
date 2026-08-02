package org.twentyonez.mqttCraft.handler;

import org.twentyonez.mqttCraft.util.Base64Url;
import org.twentyonez.mqttCraft.util.PayloadValidator;

public final class Base64CommandHandler implements PayloadHandler {
    private final String command;
    public Base64CommandHandler(String command, int maximumCommandLength) { PayloadValidator.command(command,maximumCommandLength); this.command=command; }
    @Override public String commandFor(byte[] payload, String encoded) {
        String canonical=Base64Url.encode(payload); if(!canonical.equals(encoded))throw new IllegalArgumentException("non-canonical payload"); return command+" "+canonical;
    }
}
