package org.twentyonez.mqttCraft.config;

public record PublisherRoute(String id, String topic, int qos, boolean retained, int maxPayloadBytes,
                             boolean signingEnabled, String keyId, byte[] secret, boolean active) {
    public PublisherRoute { secret = secret == null ? null : secret.clone(); }
    @Override public byte[] secret() { return secret == null ? null : secret.clone(); }
    @Override public boolean equals(Object other){return other instanceof PublisherRoute r&&id.equals(r.id)&&topic.equals(r.topic)&&qos==r.qos&&retained==r.retained&&maxPayloadBytes==r.maxPayloadBytes&&signingEnabled==r.signingEnabled&&keyId.equals(r.keyId)&&java.util.Arrays.equals(secret,r.secret)&&active==r.active;}
    @Override public int hashCode(){return 31*java.util.Objects.hash(id,topic,qos,retained,maxPayloadBytes,signingEnabled,keyId,active)+java.util.Arrays.hashCode(secret);}
}
