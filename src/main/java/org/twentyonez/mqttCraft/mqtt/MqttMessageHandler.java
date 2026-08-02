package org.twentyonez.mqttCraft.mqtt;

import org.eclipse.paho.client.mqttv3.MqttTopic;
import org.twentyonez.mqttCraft.config.AppConfig;
import org.twentyonez.mqttCraft.config.SubscriptionRoute;
import org.twentyonez.mqttCraft.handler.Base64CommandHandler;
import org.twentyonez.mqttCraft.handler.LegacyTextCommandHandler;
import org.twentyonez.mqttCraft.handler.PayloadHandler;
import org.twentyonez.mqttCraft.security.HmacService;
import org.twentyonez.mqttCraft.security.ReplayProtection;
import org.twentyonez.mqttCraft.security.SecureEnvelope;
import org.twentyonez.mqttCraft.util.Base64Url;

import java.time.Clock;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

public final class MqttMessageHandler {
    private final AtomicReference<AppConfig> config; private final ReplayProtection replay; private final Clock clock;
    private final BiConsumer<String,String> dispatcher; private final Consumer<String> log; private final HmacService hmac=new HmacService();
    public MqttMessageHandler(AtomicReference<AppConfig> config,ReplayProtection replay,Clock clock,BiConsumer<String,String> dispatcher,Consumer<String> log){
        this.config=config;this.replay=replay;this.clock=clock;this.dispatcher=dispatcher;this.log=log;
    }
    public void handle(String actualTopic,byte[] raw){
        for(SubscriptionRoute route:config.get().subscriptions().values()) if(route.active()&&MqttTopic.isMatched(route.topic(),actualTopic)) process(route,actualTopic,raw);
    }
    private void process(SubscriptionRoute route,String actualTopic,byte[] raw){
        try{
            byte[] payload; String encoded;
            if(route.legacy()) { payload=raw; encoded=""; }
            else {
                if(raw.length>config.get().limits().maximumEnvelopeBytes())throw new IllegalArgumentException("envelope exceeds limit");
                SecureEnvelope envelope=SecureEnvelope.parse(raw,config.get().limits().maximumEnvelopeBytes());
                if(route.verificationRequired()){
                    if(!route.keyId().equals(envelope.keyId()))throw new IllegalArgumentException("key id mismatch");
                    long now=clock.instant().getEpochSecond(),difference=Math.abs(now-envelope.timestamp());
                    if(difference>route.maximumClockSkewSeconds())throw new IllegalArgumentException("timestamp outside allowed skew");
                    if(!hmac.verify(actualTopic,envelope,route.secret()))throw new IllegalArgumentException("invalid signature");
                    payload=Base64Url.decode(envelope.payload(),route.maxPayloadBytes());
                    if(!replay.accept(envelope.keyId(),envelope.nonce(),now,route.replayWindowSeconds()))throw new IllegalArgumentException("replay detected");
                } else {
                    payload=Base64Url.decode(envelope.payload(),route.maxPayloadBytes());
                }
                encoded=envelope.payload();
            }
            if(payload.length>route.maxPayloadBytes())throw new IllegalArgumentException("payload exceeds limit");
            PayloadHandler handler=route.legacy()
                    ?new LegacyTextCommandHandler(route.command(),route.payloadRegex(),route.maxPayloadBytes(),config.get().limits().maximumCommandLength())
                    :new Base64CommandHandler(route.command(),config.get().limits().maximumCommandLength());
            dispatcher.accept(route.id(),handler.commandFor(payload,encoded));
            if(config.get().logDeliveries())log.accept("[MQTT] Delivered message. route="+route.id()+" topic="+actualTopic);
        }catch(IllegalArgumentException e){log.accept("[MQTT] Rejected message: "+e.getMessage()+". route="+route.id()+" topic="+actualTopic);}
        catch(RuntimeException e){log.accept("[MQTT] Unexpected message handling failure. route="+route.id());}
    }
}
