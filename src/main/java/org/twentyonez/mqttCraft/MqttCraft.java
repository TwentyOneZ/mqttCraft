package org.twentyonez.mqttCraft;

import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;
import org.twentyonez.mqttCraft.command.MqttCommand;
import org.twentyonez.mqttCraft.command.MqttTabCompleter;
import org.twentyonez.mqttCraft.config.AppConfig;
import org.twentyonez.mqttCraft.config.ConfigLoader;
import org.twentyonez.mqttCraft.mqtt.*;
import org.twentyonez.mqttCraft.security.ReplayProtection;
import org.twentyonez.mqttCraft.security.SecretResolver;

import java.io.File;
import java.time.Clock;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Level;

public final class MqttCraft extends JavaPlugin {
    private AtomicReference<AppConfig> config; private ConfigLoader loader; private ReplayProtection replay;
    private MqttConnectionManager connection; private MqttPublisherService publisher;
    @Override public void onEnable(){
        saveDefaults(); loader=new ConfigLoader(new SecretResolver(),message->getLogger().warning(message));
        try{
            AppConfig loaded=loader.load(getDataFolder());config=new AtomicReference<>(loaded);replay=new ReplayProtection(loaded.replayMaximumEntries());
            MqttMessageHandler handler=new MqttMessageHandler(config,replay,Clock.systemUTC(),(route,command)->Bukkit.getScheduler().runTask(this,()->{
                if(!Bukkit.dispatchCommand(Bukkit.getConsoleSender(),command))getLogger().warning("[MQTT] Handler command was not accepted. route="+route);
            }),message->getLogger().info(message));
            MqttSubscriptionService subscriptionService=new MqttSubscriptionService(message->getLogger().warning(message));
            connection=new MqttConnectionManager(config,handler,subscriptionService,message->getLogger().info(message)); publisher=new MqttPublisherService(Clock.systemUTC());
            MqttCommand executor=new MqttCommand(this,connection,publisher); PluginCommand mqtt=Objects.requireNonNull(getCommand("mqtt"));mqtt.setExecutor(executor);mqtt.setTabCompleter(new MqttTabCompleter(this));
            if(loaded.autoConnect()){
                try{connection.connect(null,message->getLogger().info("[MQTT] "+message));}
                catch(RuntimeException e){getLogger().warning("[MQTT] Auto-connect could not start; plugin remains enabled: "+e.getMessage());}
            }
            getLogger().info("[MQTT] mqttCraft 2.0.0 enabled.");
        }catch(RuntimeException e){getLogger().log(Level.SEVERE,"[MQTT] Invalid configuration; plugin disabled.",e);getServer().getPluginManager().disablePlugin(this);}
    }
    @Override public void onDisable(){if(connection!=null)connection.shutdown();if(replay!=null)replay.clear();}
    public synchronized boolean reloadConfiguration(){
        try{AppConfig replacement=loader.load(getDataFolder());AppConfig previous=config.get();connection.refreshSubscriptions(previous,replacement);config.set(replacement);return true;}
        catch(RuntimeException e){getLogger().warning("[MQTT] Reload rejected; previous configuration retained: "+e.getMessage());return false;}
    }
    public AppConfig configuration(){return config.get();} public ReplayProtection replay(){return replay;}
    private void saveDefaults(){if(!getDataFolder().exists()&&!getDataFolder().mkdirs())throw new IllegalStateException("cannot create plugin data folder");saveResourceIfMissing("config.yml");saveResourceIfMissing("publishers.yml");saveResourceIfMissing("subscriptions.yml");}
    private void saveResourceIfMissing(String name){if(!new File(getDataFolder(),name).exists())saveResource(name,false);}
}
