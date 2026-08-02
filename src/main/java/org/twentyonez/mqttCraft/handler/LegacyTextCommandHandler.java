package org.twentyonez.mqttCraft.handler;

import org.twentyonez.mqttCraft.util.PayloadValidator;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

public final class LegacyTextCommandHandler implements PayloadHandler {
    private final String command; private final Pattern regex; private final int maximumBytes;
    public LegacyTextCommandHandler(String command, Pattern regex, int maximumBytes, int maximumCommandLength) {
        PayloadValidator.command(command,maximumCommandLength); this.command=command; this.regex=regex; this.maximumBytes=maximumBytes;
    }
    @Override public String commandFor(byte[] payload,String ignored) {
        if(payload.length>maximumBytes)throw new IllegalArgumentException("legacy payload exceeds limit");
        String text;
        try { text=StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(payload)).toString(); }
        catch(CharacterCodingException e){throw new IllegalArgumentException("legacy payload is not UTF-8");}
        if(PayloadValidator.hasControl(text)||!regex.matcher(text).matches())throw new IllegalArgumentException("legacy payload rejected");
        return command+" "+text;
    }
}
