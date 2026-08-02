package org.twentyonez.mqttCraft.command;

import org.bukkit.Bukkit;
import org.bukkit.command.*;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.twentyonez.mqttCraft.MqttCraft;
import org.twentyonez.mqttCraft.config.AppConfig;
import org.twentyonez.mqttCraft.config.PublisherRoute;
import org.twentyonez.mqttCraft.config.SubscriptionRoute;
import org.twentyonez.mqttCraft.mqtt.MqttConnectionManager;
import org.twentyonez.mqttCraft.mqtt.MqttPublisherService;
import org.twentyonez.mqttCraft.util.PayloadValidator;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.Arrays;
import java.util.Map;

public final class MqttCommand implements CommandExecutor {
    private final MqttCraft plugin; private final MqttConnectionManager connection; private final MqttPublisherService publisher;
    public MqttCommand(MqttCraft plugin,MqttConnectionManager connection,MqttPublisherService publisher){this.plugin=plugin;this.connection=connection;this.publisher=publisher;}
    @Override public boolean onCommand(CommandSender sender,Command command,String label,String[] args){
        if(args.length==0){message(sender,"Usage: /mqtt <connect|disconnect|status|send|publish|sub|unsub|migrate|reload>");return true;}
        String sub=args[0].toLowerCase();String permission=permission(sub);if(permission==null){message(sender,"Unknown subcommand.");return true;}if(!allowed(sender,permission)){message(sender,"You do not have permission.");return true;}
        try{switch(sub){
            case "connect"->{if(args.length>2)throw new IllegalArgumentException("Usage: /mqtt connect [broker]");connection.connect(args.length==2?args[1]:null,async(sender));}
            case "disconnect"->{exact(args,1,"Usage: /mqtt disconnect");connection.disconnect(async(sender));}
            case "status"->{exact(args,1,"Usage: /mqtt status");status(sender);}
            case "send"->send(sender,args);
            case "publish"->publish(sender,args);
            case "sub"->subscribe(sender,args);
            case "unsub"->unsubscribe(sender,args);
            case "migrate"->{exact(args,1,"Usage: /mqtt migrate");migrate(sender);}
            case "reload"->{exact(args,1,"Usage: /mqtt reload");message(sender,plugin.reloadConfiguration()?"Configuration reloaded.":"Reload failed; previous configuration retained.");}
        }}catch(IllegalArgumentException|IllegalStateException e){message(sender,"Error: "+e.getMessage());}return true;
    }
    private void send(CommandSender sender,String[] args){if(args.length<3)throw new IllegalArgumentException("Usage: /mqtt send <topic> <message>");AppConfig c=plugin.configuration();PayloadValidator.topic(args[1],c.limits().maximumTopicLength(),false);String text=String.join(" ",Arrays.copyOfRange(args,2,args.length));publisher.sendLegacy(connection.connectedClient(),args[1],text.getBytes(StandardCharsets.UTF_8),c.limits().maximumDefaultPayloadBytes());message(sender,"Legacy UTF-8 message scheduled for publication.");}
    private void publish(CommandSender sender,String[] args){exact(args,3,"Usage: /mqtt publish <publisher-id> <payload-base64url>");PublisherRoute route=plugin.configuration().publishers().get(args[1]);if(route==null)throw new IllegalArgumentException("unknown publisher id");publisher.publish(connection.connectedClient(),route,args[2]);message(sender,"Secure publication scheduled. route="+route.id());}
    private void subscribe(CommandSender sender,String[] args){if(args.length<3)throw new IllegalArgumentException("Usage: /mqtt sub <topic> <command>");AppConfig c=plugin.configuration();String topic=args[1],base=String.join(" ",Arrays.copyOfRange(args,2,args.length));PayloadValidator.topic(topic,c.limits().maximumTopicLength(),true);PayloadValidator.command(base,c.limits().maximumCommandLength());
        File file=new File(plugin.getDataFolder(),"subscriptions.yml");YamlConfiguration y=YamlConfiguration.loadConfiguration(file);String id=uniqueId(y,"legacy-route");ConfigurationSection s=y.createSection(id);s.set("topic",topic);s.set("qos",0);s.set("max-payload-bytes",c.compatibility().maximumPayloadBytes());s.set("payload-regex",c.compatibility().payloadRegex());s.set("verification.required",false);s.set("handler.type","legacy-text-argument");s.set("handler.command",base);save(y,file);if(!plugin.reloadConfiguration())throw new IllegalStateException("route saved but reload failed");message(sender,"Legacy subscription saved. route="+id);}
    private void unsubscribe(CommandSender sender,String[] args){exact(args,2,"Usage: /mqtt unsub <topic-or-route-id>");File file=new File(plugin.getDataFolder(),"subscriptions.yml");YamlConfiguration y=YamlConfiguration.loadConfiguration(file);String found=null;for(String key:y.getKeys(false)){if(key.equals(args[1])||args[1].equals(y.getString(key+".topic"))||y.isString(key)&&key.equals(args[1])){found=key;break;}}if(found==null)throw new IllegalArgumentException("subscription not found");y.set(found,null);save(y,file);if(!plugin.reloadConfiguration())throw new IllegalStateException("route removed but reload failed");message(sender,"Subscription removed: "+found);}
    private void migrate(CommandSender sender){File file=new File(plugin.getDataFolder(),"subscriptions.yml");YamlConfiguration y=YamlConfiguration.loadConfiguration(file);int count=0;for(String key:y.getKeys(false))if(y.isString(key))count++;if(count==0){message(sender,"No scalar legacy subscriptions to migrate.");return;}
        File backup=new File(plugin.getDataFolder(),"subscriptions.yml.backup-"+Instant.now().getEpochSecond());try{Files.copy(file.toPath(),backup.toPath(),StandardCopyOption.COPY_ATTRIBUTES);}catch(IOException e){throw new IllegalStateException("backup failed; migration cancelled",e);}
        AppConfig c=plugin.configuration();int index=1;for(String topic:java.util.List.copyOf(y.getKeys(false)))if(y.isString(topic)){String base=y.getString(topic);y.set(topic,null);String id;do{id="legacy-route-"+index++;}while(y.contains(id));ConfigurationSection s=y.createSection(id);s.set("topic",topic);s.set("qos",0);s.set("max-payload-bytes",c.compatibility().maximumPayloadBytes());s.set("payload-regex",c.compatibility().payloadRegex());s.set("verification.required",false);s.set("handler.type","legacy-text-argument");s.set("handler.command",base);}save(y,file);if(!plugin.reloadConfiguration())throw new IllegalStateException("migration saved but reload failed; backup="+backup.getName());message(sender,"Migrated "+count+" subscription(s). Backup: "+backup.getName());}
    private void status(CommandSender sender){AppConfig c=plugin.configuration();message(sender,"state: "+connection.state().name().toLowerCase());message(sender,"broker: "+connection.broker());message(sender,"client-id: "+c.clientId());message(sender,"publishers: "+c.publishers().size()+", subscriptions: "+c.subscriptions().size()+", invalid routes: "+c.invalidRoutes());message(sender,"TLS: "+(connection.broker().startsWith("ssl://")?"enabled":"disabled")+", authentication: "+(c.username()!=null?"configured":"not configured"));message(sender,"last-will: "+(c.lastWill().enabled()?"enabled":"disabled")+", replay-cache: "+plugin.replay().size());for(PublisherRoute r:c.publishers().values())if(r.signingEnabled())message(sender,"publisher "+r.id()+" secret: "+(r.active()?"available":"missing"));for(SubscriptionRoute r:c.subscriptions().values())if(r.verificationRequired())message(sender,"subscription "+r.id()+" secret: "+(r.active()?"available":"missing"));}
    private java.util.function.Consumer<String> async(CommandSender sender){return text->Bukkit.getScheduler().runTask(plugin,()->message(sender,text));}
    private static boolean allowed(CommandSender sender,String permission){return sender instanceof ConsoleCommandSender||sender.hasPermission(permission);}
    private static String permission(String sub){return switch(sub){case"connect"->"mqttcraft.connect";case"disconnect"->"mqttcraft.disconnect";case"status"->"mqttcraft.status";case"send"->"mqttcraft.send";case"publish"->"mqttcraft.publish";case"sub","unsub"->"mqttcraft.subscribe";case"reload"->"mqttcraft.reload";case"migrate"->"mqttcraft.migrate";default->null;};}
    private static void exact(String[] args,int expected,String usage){if(args.length!=expected)throw new IllegalArgumentException(usage);}private static void message(CommandSender sender,String text){sender.sendMessage("[mqttCraft] "+text);}private static String uniqueId(YamlConfiguration y,String prefix){int i=1;while(y.contains(prefix+"-"+i))i++;return prefix+"-"+i;}
    private static void save(YamlConfiguration y,File file){try{y.save(file);}catch(IOException e){throw new IllegalStateException("cannot save subscriptions.yml",e);}}
}
