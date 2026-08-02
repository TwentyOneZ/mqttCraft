package org.twentyonez.mqttCraft.mqtt;

import org.eclipse.paho.client.mqttv3.MqttAsyncClient;
import org.eclipse.paho.client.mqttv3.MqttMessage;
import org.twentyonez.mqttCraft.config.PublisherRoute;
import org.twentyonez.mqttCraft.security.HmacService;
import org.twentyonez.mqttCraft.security.SecureEnvelope;
import org.twentyonez.mqttCraft.util.Base64Url;
import java.time.Clock;
import java.util.UUID;

public final class MqttPublisherService {
    private final Clock clock; private final HmacService hmac=new HmacService();
    public MqttPublisherService(Clock clock){this.clock=clock;}
    public void publish(MqttAsyncClient client,PublisherRoute route,String encoded){
        if(!route.active())throw new IllegalStateException("route is inactive: secret missing");
        byte[] payload=Base64Url.decode(encoded,route.maxPayloadBytes());
        String keyId=route.signingEnabled()?route.keyId():"unsigned";
        SecureEnvelope envelope=SecureEnvelope.unsigned(keyId,clock.instant().getEpochSecond(),UUID.randomUUID().toString(),Base64Url.encode(payload));
        if(route.signingEnabled())envelope=envelope.signed(hmac.sign(route.topic(),envelope,route.secret()));
        MqttMessage message=new MqttMessage(envelope.toJson());message.setQos(route.qos());message.setRetained(route.retained());
        try{client.publish(route.topic(),message);}catch(org.eclipse.paho.client.mqttv3.MqttException e){throw new IllegalStateException("publication failed: "+e.getMessage(),e);}
    }
    public void sendLegacy(MqttAsyncClient client,String topic,byte[] payload,int maximumBytes){
        if(payload.length>maximumBytes)throw new IllegalArgumentException("payload exceeds limit"); MqttMessage message=new MqttMessage(payload);
        try{client.publish(topic,message);}catch(org.eclipse.paho.client.mqttv3.MqttException e){throw new IllegalStateException("publication failed: "+e.getMessage(),e);}
    }
}
