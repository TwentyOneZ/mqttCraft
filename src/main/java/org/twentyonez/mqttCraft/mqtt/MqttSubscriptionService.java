package org.twentyonez.mqttCraft.mqtt;

import org.eclipse.paho.client.mqttv3.IMqttActionListener;
import org.eclipse.paho.client.mqttv3.IMqttToken;
import org.eclipse.paho.client.mqttv3.MqttAsyncClient;
import org.twentyonez.mqttCraft.config.SubscriptionRoute;
import java.util.Collection;
import java.util.function.Consumer;

public final class MqttSubscriptionService {
    private final Consumer<String> log;
    public MqttSubscriptionService(Consumer<String> log){this.log=log;}
    public int restore(MqttAsyncClient client,Collection<SubscriptionRoute> routes){
        int count=0; for(SubscriptionRoute route:routes) if(route.active()){
            try{client.subscribe(route.topic(),route.qos(),null,new LogListener("subscribe "+route.id()));count++;}
            catch(Exception e){log.accept("[MQTT] Failed to schedule subscription. route="+route.id());}
        } return count;
    }
    public void unsubscribe(MqttAsyncClient client,String topic){try{client.unsubscribe(topic,null,new LogListener("unsubscribe"));}catch(Exception e){log.accept("[MQTT] Failed to schedule unsubscribe: "+e.getMessage());}}
    private final class LogListener implements IMqttActionListener{
        private final String action; private LogListener(String action){this.action=action;}
        public void onSuccess(IMqttToken token){}
        public void onFailure(IMqttToken token,Throwable exception){log.accept("[MQTT] Failed to "+action+": "+exception.getMessage());}
    }
}
