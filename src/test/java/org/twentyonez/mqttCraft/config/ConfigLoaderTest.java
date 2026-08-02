package org.twentyonez.mqttCraft.config;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.twentyonez.mqttCraft.security.SecretResolver;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class ConfigLoaderTest {
 @TempDir Path dir;
 private final List<String>warnings=new ArrayList<>();
 private void base()throws Exception{Files.copy(Path.of("src/main/resources/config.yml"),dir.resolve("config.yml"));}
 private AppConfig load() {return new ConfigLoader(new SecretResolver(),warnings::add).load(dir.toFile());}
 @Test void loadsValidLegacyAndWildcardSubscription()throws Exception{base();Files.writeString(dir.resolve("publishers.yml"),"safe:\n  topic: out/topic\n  qos: 1\n  input-encoding: base64url\n");Files.writeString(dir.resolve("subscriptions.yml"),"iot/lampada: \"mqttstate lampada\"\nwild:\n  topic: in/+\n  qos: 1\n  verification:\n    required: false\n  handler:\n    type: command-base64url\n    command: externalmqtt\n");AppConfig c=load();assertEquals(1,c.publishers().size());assertEquals(2,c.subscriptions().size());assertEquals(0,c.invalidRoutes());assertTrue(c.subscriptions().values().stream().anyMatch(SubscriptionRoute::legacy));}
 @Test void invalidRoutesAreIsolated()throws Exception{base();Files.writeString(dir.resolve("publishers.yml"),"badqos:\n  topic: out\n  qos: 9\nbadwild:\n  topic: out/#\n");Files.writeString(dir.resolve("subscriptions.yml"),"");AppConfig c=load();assertEquals(0,c.publishers().size());assertEquals(2,c.invalidRoutes());}
 @Test void missingSecretDisablesOnlyRoute()throws Exception{base();Files.writeString(dir.resolve("publishers.yml"),"signed:\n  topic: out\n  signing:\n    enabled: true\n    key-id: k\n    secret-env: MQTTCRAFT_TEST_VARIABLE_THAT_DOES_NOT_EXIST\n");Files.writeString(dir.resolve("subscriptions.yml"),"");AppConfig c=load();assertFalse(c.publishers().get("signed").active());assertTrue(warnings.stream().anyMatch(v->v.contains("missing secret")));}
 @Test void invalidRootConfigFails()throws Exception{base();Files.writeString(dir.resolve("config.yml"),Files.readString(dir.resolve("config.yml")).replace("max-inflight: 20","max-inflight: 0"));Files.writeString(dir.resolve("publishers.yml"),"");Files.writeString(dir.resolve("subscriptions.yml"),"");assertThrows(IllegalArgumentException.class,this::load);}
 @Test void duplicateRouteIdsFail()throws Exception{base();Files.writeString(dir.resolve("publishers.yml"),"same:\n  topic: one\nsame:\n  topic: two\n");Files.writeString(dir.resolve("subscriptions.yml"),"");assertThrows(IllegalArgumentException.class,this::load);}
 @Test void upgradesVersionOneMinimalConfigWithoutRewritingIt()throws Exception{String original="mqtt:\n  broker: tcp://localhost:1883\n";Files.writeString(dir.resolve("config.yml"),original);Files.writeString(dir.resolve("publishers.yml"),"");Files.writeString(dir.resolve("subscriptions.yml"),"iot/lampada: \"mqttstate lampada\"\n");AppConfig c=load();assertEquals("minecraft-server",c.clientId());assertEquals(1,c.subscriptions().size());assertEquals(original,Files.readString(dir.resolve("config.yml")));}
}
