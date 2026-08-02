package org.twentyonez.mqttCraft.mqtt;

import org.eclipse.paho.client.mqttv3.*;
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence;
import org.twentyonez.mqttCraft.config.AppConfig;
import org.twentyonez.mqttCraft.util.PayloadValidator;

import javax.net.ssl.*;
import java.io.FileInputStream;
import java.security.KeyStore;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

public final class MqttConnectionManager {
    public enum State { DISCONNECTED, CONNECTING, CONNECTED, RECONNECTING, DISCONNECTING }
    private final AtomicReference<AppConfig> config; private final MqttMessageHandler handler;
    private final MqttSubscriptionService subscriptions; private final Consumer<String> log;
    private final AtomicReference<State> state=new AtomicReference<>(State.DISCONNECTED);
    private volatile MqttAsyncClient client; private volatile String activeBroker;
    public MqttConnectionManager(AtomicReference<AppConfig> config,MqttMessageHandler handler,MqttSubscriptionService subscriptions,Consumer<String> log){
        this.config=config;this.handler=handler;this.subscriptions=subscriptions;this.log=log;
    }
    public synchronized State connect(String brokerOverride,Consumer<String> feedback){
        State current=state.get(); if(current!=State.DISCONNECTED){feedback.accept("MQTT state: "+current.name().toLowerCase());return current;}
        AppConfig c=config.get(); String broker=brokerOverride==null?c.broker():brokerOverride; PayloadValidator.broker(broker);
        state.set(State.CONNECTING); activeBroker=broker; log.accept("[MQTT] Connecting to broker.");
        try{
            MqttAsyncClient created=new MqttAsyncClient(broker,c.clientId(),new MemoryPersistence()); client=created;
            created.setCallback(new MqttCallbackExtended(){
                public void connectComplete(boolean reconnect,String serverURI){state.set(State.CONNECTED);int restored=subscriptions.restore(created,config.get().subscriptions().values());log.accept(reconnect?"[MQTT] Reconnected and restored "+restored+" subscriptions.":"[MQTT] Connected to broker. Restored "+restored+" subscriptions.");}
                public void connectionLost(Throwable cause){state.set(c.automaticReconnect()?State.RECONNECTING:State.DISCONNECTED);log.accept("[MQTT] Connection lost.");}
                public void messageArrived(String topic,MqttMessage message){handler.handle(topic,message.getPayload());}
                public void deliveryComplete(IMqttDeliveryToken token){}
            });
            created.connect(options(c,broker),null,new IMqttActionListener(){
                public void onSuccess(IMqttToken token){feedback.accept("MQTT connection established.");}
                public void onFailure(IMqttToken token,Throwable failure){state.set(State.DISCONNECTED);feedback.accept("MQTT connection failed: "+failure.getMessage());safeClose(created);}
            });
            feedback.accept("MQTT connection started asynchronously."); return State.CONNECTING;
        }catch(Exception e){state.set(State.DISCONNECTED);client=null;throw new IllegalStateException("cannot start MQTT connection: "+e.getMessage(),e);}
    }
    public synchronized void disconnect(Consumer<String> feedback){
        MqttAsyncClient current=client;if(current==null){state.set(State.DISCONNECTED);feedback.accept("MQTT is already disconnected.");return;}
        state.set(State.DISCONNECTING);
        try{
            if(current.isConnected()) current.disconnect(null,new IMqttActionListener(){
                public void onSuccess(IMqttToken token){safeClose(current);client=null;state.set(State.DISCONNECTED);feedback.accept("MQTT disconnected.");}
                public void onFailure(IMqttToken token,Throwable e){safeClose(current);client=null;state.set(State.DISCONNECTED);feedback.accept("MQTT disconnect failed: "+e.getMessage());}
            });
            else {safeClose(current);client=null;state.set(State.DISCONNECTED);feedback.accept("MQTT connection attempt cancelled.");}
        }catch(MqttException e){safeClose(current);client=null;state.set(State.DISCONNECTED);feedback.accept("MQTT disconnect failed: "+e.getMessage());}
    }
    public synchronized void shutdown(){
        MqttAsyncClient current=client; client=null; state.set(State.DISCONNECTED); if(current==null)return;
        try{if(current.isConnected())current.disconnectForcibly(1000,1000,false);}catch(MqttException ignored){} safeClose(current);
    }
    public MqttAsyncClient connectedClient(){MqttAsyncClient current=client;if(current==null||!current.isConnected())throw new IllegalStateException("MQTT is not connected");return current;}
    public State state(){return state.get();} public String broker(){return activeBroker==null?config.get().broker():activeBroker;}
    public synchronized void refreshSubscriptions(AppConfig oldConfig,AppConfig newConfig){
        if(client==null||!client.isConnected())return;
        oldConfig.subscriptions().values().stream().filter(old->!newConfig.subscriptions().containsKey(old.id())||!old.equals(newConfig.subscriptions().get(old.id())))
                .forEach(old->subscriptions.unsubscribe(client,old.topic()));
        newConfig.subscriptions().values().stream().filter(next->!oldConfig.subscriptions().containsKey(next.id())||!next.equals(oldConfig.subscriptions().get(next.id())))
                .forEach(next->{if(next.active())try{client.subscribe(next.topic(),next.qos());}catch(MqttException e){log.accept("[MQTT] Failed to update subscription. route="+next.id());}});
    }
    private MqttConnectOptions options(AppConfig c,String broker) throws Exception{
        MqttConnectOptions o=new MqttConnectOptions();o.setAutomaticReconnect(c.automaticReconnect());o.setCleanSession(c.cleanSession());o.setConnectionTimeout(c.connectionTimeoutSeconds());o.setKeepAliveInterval(c.keepAliveSeconds());o.setMaxInflight(c.maxInflight());
        if(c.username()!=null)o.setUserName(c.username());if(c.password()!=null)o.setPassword(c.password());
        if(c.lastWill().enabled())o.setWill(c.lastWill().topic(),c.lastWill().payload().getBytes(java.nio.charset.StandardCharsets.UTF_8),c.lastWill().qos(),c.lastWill().retained());
        if(broker.startsWith("ssl://")){o.setSSLHostnameVerifier(c.tlsHostnameVerification()?HttpsURLConnection.getDefaultHostnameVerifier():(host,session)->true);if(c.tlsCaFile()!=null&&!c.tlsCaFile().isBlank())o.setSocketFactory(caSocketFactory(c.tlsCaFile()));}
        return o;
    }
    private SSLSocketFactory caSocketFactory(String path)throws Exception{
        CertificateFactory factory=CertificateFactory.getInstance("X.509"); X509Certificate certificate;
        try(FileInputStream in=new FileInputStream(path)){certificate=(X509Certificate)factory.generateCertificate(in);}
        KeyStore store=KeyStore.getInstance(KeyStore.getDefaultType());store.load(null);store.setCertificateEntry("mqttcraft-ca",certificate);
        TrustManagerFactory tmf=TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());tmf.init(store);SSLContext context=SSLContext.getInstance("TLS");context.init(null,tmf.getTrustManagers(),null);return context.getSocketFactory();
    }
    private void safeClose(MqttAsyncClient value){try{value.close();}catch(MqttException ignored){}}
}
