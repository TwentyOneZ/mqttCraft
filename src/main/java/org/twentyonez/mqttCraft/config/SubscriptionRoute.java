package org.twentyonez.mqttCraft.config;

import java.util.regex.Pattern;

public record SubscriptionRoute(String id, String topic, int qos, int maxPayloadBytes,
                                boolean verificationRequired, String keyId, byte[] secret,
                                long maximumClockSkewSeconds, long replayWindowSeconds,
                                String handlerType, String command, Pattern payloadRegex, boolean active, boolean legacy) {
    public SubscriptionRoute { secret = secret == null ? null : secret.clone(); }
    @Override public byte[] secret() { return secret == null ? null : secret.clone(); }
    @Override public boolean equals(Object other){return other instanceof SubscriptionRoute r&&id.equals(r.id)&&topic.equals(r.topic)&&qos==r.qos&&maxPayloadBytes==r.maxPayloadBytes&&verificationRequired==r.verificationRequired&&keyId.equals(r.keyId)&&java.util.Arrays.equals(secret,r.secret)&&maximumClockSkewSeconds==r.maximumClockSkewSeconds&&replayWindowSeconds==r.replayWindowSeconds&&handlerType.equals(r.handlerType)&&command.equals(r.command)&&java.util.Objects.equals(pattern(payloadRegex),pattern(r.payloadRegex))&&active==r.active&&legacy==r.legacy;}
    @Override public int hashCode(){return 31*java.util.Objects.hash(id,topic,qos,maxPayloadBytes,verificationRequired,keyId,maximumClockSkewSeconds,replayWindowSeconds,handlerType,command,pattern(payloadRegex),active,legacy)+java.util.Arrays.hashCode(secret);}
    private static String pattern(Pattern value){return value==null?null:value.pattern();}
}
