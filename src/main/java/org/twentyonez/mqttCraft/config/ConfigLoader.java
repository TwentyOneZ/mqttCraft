package org.twentyonez.mqttCraft.config;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.twentyonez.mqttCraft.security.SecretResolver;
import org.twentyonez.mqttCraft.util.PayloadValidator;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.regex.Pattern;

public final class ConfigLoader {
    private final SecretResolver secrets;
    private final Consumer<String> warning;
    public ConfigLoader(SecretResolver secrets, Consumer<String> warning) { this.secrets = secrets; this.warning = warning; }

    public AppConfig load(File dataFolder) {
        YamlConfiguration root = YamlConfiguration.loadConfiguration(new File(dataFolder, "config.yml"));
        String broker = root.getString("mqtt.broker", "tcp://localhost:1883"); PayloadValidator.broker(broker);
        String clientId = required(root.getString("mqtt.client-id", "minecraft-server"), "mqtt.client-id");
        if (clientId.length() > 128 || PayloadValidator.hasControl(clientId)) throw new IllegalArgumentException("invalid mqtt.client-id");
        int timeout = positive(root.getInt("mqtt.connection-timeout-seconds", 10), "connection timeout");
        int keepAlive = positive(root.getInt("mqtt.keep-alive-seconds", 30), "keep alive");
        int inflight = positive(root.getInt("mqtt.max-inflight", 20), "max inflight");
        AppConfig.Limits limits = new AppConfig.Limits(
                positive(root.getInt("limits.maximum-topic-length",512),"topic limit"),
                positive(root.getInt("limits.maximum-default-payload-bytes",16384),"payload limit"),
                positive(root.getInt("limits.maximum-envelope-bytes",32768),"envelope limit"),
                positive(root.getInt("limits.maximum-publishers",100),"publisher limit"),
                positive(root.getInt("limits.maximum-subscriptions",100),"subscription limit"),
                positive(root.getInt("limits.maximum-command-length",256),"command limit"));
        String legacyRegex = root.getString("compatibility.legacy-default-payload-regex", "^[A-Za-z0-9._:/-]{1,128}$"); PayloadValidator.regex(legacyRegex);
        AppConfig.Compatibility compatibility = new AppConfig.Compatibility(root.getBoolean("compatibility.legacy-subscriptions-enabled",true),
                positive(root.getInt("compatibility.legacy-default-max-payload-bytes",128),"legacy payload limit"), legacyRegex);
        String username = env(root.getString("mqtt.username-env"));
        String passwordText = env(root.getString("mqtt.password-env"));
        if(username==null||passwordText==null){username=null;passwordText=null;}
        char[] password = passwordText == null ? null : passwordText.toCharArray();
        AppConfig.LastWill will = new AppConfig.LastWill(root.getBoolean("mqtt.last-will.enabled",true), root.getString("mqtt.last-will.topic","minecraft/status"),
                root.getString("mqtt.last-will.payload","offline"), root.getInt("mqtt.last-will.qos",1), root.getBoolean("mqtt.last-will.retained",true));
        if (will.enabled()) { PayloadValidator.topic(will.topic(), limits.maximumTopicLength(), false); PayloadValidator.qos(will.qos());if(will.payload().getBytes(StandardCharsets.UTF_8).length>limits.maximumDefaultPayloadBytes())throw new IllegalArgumentException("last will payload exceeds limit"); }

        RouteLoad<PublisherRoute> publishers = loadPublishers(new File(dataFolder,"publishers.yml"), limits);
        RouteLoad<SubscriptionRoute> subscriptions = loadSubscriptions(new File(dataFolder,"subscriptions.yml"), limits, compatibility);
        return new AppConfig(broker, root.getBoolean("mqtt.auto-connect",true), clientId, root.getBoolean("mqtt.clean-session",false),
                root.getBoolean("mqtt.automatic-reconnect",true), timeout, keepAlive, inflight, username, password,
                root.getBoolean("mqtt.tls.hostname-verification",true), root.getString("mqtt.tls.ca-file",""), will,
                root.getBoolean("logging.log-payloads",false), root.getBoolean("logging.log-subscription-deliveries",true), limits, compatibility,
                positive(root.getInt("security.replay-cache-maximum-entries",10000),"replay cache limit"),
                Map.copyOf(publishers.routes), Map.copyOf(subscriptions.routes), publishers.invalid + subscriptions.invalid);
    }

    private RouteLoad<PublisherRoute> loadPublishers(File file, AppConfig.Limits limits) {
        rejectDuplicateTopLevelKeys(file);
        YamlConfiguration yml = YamlConfiguration.loadConfiguration(file); Map<String,PublisherRoute> result = new LinkedHashMap<>(); int invalid = 0;
        if (yml.getKeys(false).size() > limits.maximumPublishers()) throw new IllegalArgumentException("too many publishers");
        for (String id : yml.getKeys(false)) try {
            validateId(id); ConfigurationSection s = section(yml,id); String topic=required(s.getString("topic"),"topic"); PayloadValidator.topic(topic,limits.maximumTopicLength(),false);
            int qos=s.getInt("qos",0); PayloadValidator.qos(qos); int max=positive(s.getInt("max-payload-bytes",limits.maximumDefaultPayloadBytes()),"payload limit");
            if (!"base64url".equals(s.getString("input-encoding","base64url"))) throw new IllegalArgumentException("unsupported input encoding");
            if(s.contains("signing.secret"))throw new IllegalArgumentException("literal secrets are forbidden");
            boolean signing=s.getBoolean("signing.enabled",false); String key=signing?keyId(s.getString("signing.key-id")):"";
            Optional<byte[]> secret = signing ? secrets.resolve(s.getString("signing.secret-env"),s.getString("signing.secret-file")) : Optional.empty();
            boolean active=!signing||secret.isPresent(); if (!active) warning.accept("[MQTT] Route disabled: missing secret. route="+id);
            result.put(id,new PublisherRoute(id,topic,qos,s.getBoolean("retained",false),max,signing,key,secret.orElse(null),active));
        } catch (RuntimeException e) { invalid++; warning.accept("[MQTT] Invalid publisher route "+safe(id)+": "+e.getMessage()); }
        return new RouteLoad<>(result,invalid);
    }

    private RouteLoad<SubscriptionRoute> loadSubscriptions(File file, AppConfig.Limits limits, AppConfig.Compatibility compatibility) {
        rejectDuplicateTopLevelKeys(file);
        YamlConfiguration yml=YamlConfiguration.loadConfiguration(file); Map<String,SubscriptionRoute> result=new LinkedHashMap<>(); int invalid=0, legacyIndex=0;
        if (yml.getKeys(false).size()>limits.maximumSubscriptions()) throw new IllegalArgumentException("too many subscriptions");
        for (String id : yml.getKeys(false)) try {
            if (yml.isString(id)) {
                if (!compatibility.legacyEnabled()) throw new IllegalArgumentException("legacy routes disabled");
                String command=required(yml.getString(id),"legacy command"); PayloadValidator.topic(id,limits.maximumTopicLength(),true); PayloadValidator.command(command,limits.maximumCommandLength());
                String routeId="legacy-route-"+(++legacyIndex); result.put(routeId,new SubscriptionRoute(routeId,id,0,compatibility.maximumPayloadBytes(),false,"",null,0,0,
                        "legacy-text-argument",command,PayloadValidator.regex(compatibility.payloadRegex()),true,true));
                warning.accept("[MQTT] Deprecated scalar subscription loaded: topic="+safe(id)); continue;
            }
            validateId(id); ConfigurationSection s=section(yml,id); String topic=required(s.getString("topic"),"topic"); PayloadValidator.topic(topic,limits.maximumTopicLength(),true);
            int qos=s.getInt("qos",0); PayloadValidator.qos(qos); int max=positive(s.getInt("max-payload-bytes",limits.maximumDefaultPayloadBytes()),"payload limit");
            if(s.contains("verification.secret"))throw new IllegalArgumentException("literal secrets are forbidden");
            boolean verify=s.getBoolean("verification.required",false); String key=verify?keyId(s.getString("verification.key-id")):"";
            Optional<byte[]> secret=verify?secrets.resolve(s.getString("verification.secret-env"),s.getString("verification.secret-file")):Optional.empty(); boolean active=!verify||secret.isPresent();
            if (!active) warning.accept("[MQTT] Route disabled: missing secret. route="+id);
            String type=required(s.getString("handler.type"),"handler type"); String command=required(s.getString("handler.command"),"command"); PayloadValidator.command(command,limits.maximumCommandLength());
            boolean legacy="legacy-text-argument".equals(type); if (!(legacy||"command-base64url".equals(type))) throw new IllegalArgumentException("unsupported handler");
            Pattern regex=legacy?PayloadValidator.regex(s.getString("payload-regex",compatibility.payloadRegex())):null;
            if (legacy) warning.accept("[MQTT] Deprecated legacy handler loaded: route="+safe(id));
            result.put(id,new SubscriptionRoute(id,topic,qos,max,verify,key,secret.orElse(null),
                    positiveIfVerify(s.getLong("verification.maximum-clock-skew-seconds",30),verify,"clock skew"),
                    positiveIfVerify(s.getLong("verification.replay-window-seconds",120),verify,"replay window"),type,command,regex,active,legacy));
        } catch (RuntimeException e) { invalid++; warning.accept("[MQTT] Invalid subscription route "+safe(id)+": "+e.getMessage()); }
        return new RouteLoad<>(result,invalid);
    }
    private static String env(String name) { if (name==null||name.isBlank()) return null; String v=System.getenv(name); return v==null||v.isEmpty()?null:v; }
    private static ConfigurationSection section(YamlConfiguration y,String path){ ConfigurationSection s=y.getConfigurationSection(path); if(s==null)throw new IllegalArgumentException("route must be a map"); return s; }
    private static String required(String value,String name){ if(value==null||value.isBlank())throw new IllegalArgumentException(name+" is required"); return value; }
    private static int positive(int value,String name){ if(value<1)throw new IllegalArgumentException(name+" must be positive"); return value; }
    private static String keyId(String value){value=required(value,"key-id");if(value.length()>128||PayloadValidator.hasControl(value))throw new IllegalArgumentException("invalid key-id");return value;}
    private static long positiveIfVerify(long value,boolean verify,String name){ if(verify&&value<1)throw new IllegalArgumentException(name+" must be positive"); return value; }
    private static void validateId(String id){ if(id==null||id.isBlank()||id.length()>128||!id.matches("[A-Za-z0-9._-]+"))throw new IllegalArgumentException("invalid route id"); }
    private static String safe(String value){ return value==null?"?":value.replaceAll("[^A-Za-z0-9._/-]","?"); }
    private static void rejectDuplicateTopLevelKeys(File file){
        if(!file.exists())return;java.util.HashSet<String>seen=new java.util.HashSet<>();
        try{for(String line:Files.readAllLines(file.toPath(),StandardCharsets.UTF_8)){if(line.isBlank()||Character.isWhitespace(line.charAt(0))||line.startsWith("#"))continue;int colon=line.indexOf(':');if(colon<1)continue;String key=line.substring(0,colon).trim();if((key.startsWith("\"")&&key.endsWith("\""))||(key.startsWith("'")&&key.endsWith("'")))key=key.substring(1,key.length()-1);if(!seen.add(key))throw new IllegalArgumentException("duplicate route id: "+safe(key));}}
        catch(IOException e){throw new IllegalArgumentException("cannot read "+file.getName(),e);}
    }
    private record RouteLoad<T>(Map<String,T> routes,int invalid){}
}
