package org.twentyonez.mqttCraft.security;
import org.junit.jupiter.api.Test;
import java.nio.charset.StandardCharsets;
import static org.junit.jupiter.api.Assertions.*;
class SecureEnvelopeTest {
 @Test void serializesAndParsesIndependentOfPropertyOrder(){String json="{\"payload\":\"YQ\",\"nonce\":\"550e8400-e29b-41d4-a716-446655440000\",\"timestamp\":1,\"signature\":\"\",\"key_id\":\"k\",\"schema\":1}";SecureEnvelope e=SecureEnvelope.parse(json.getBytes(StandardCharsets.UTF_8),1000);assertEquals("k",e.keyId());assertEquals(e,SecureEnvelope.parse(e.toJson(),1000));}
 @Test void rejectsBadInputs(){for(String json:new String[]{"nope","{}","{\"schema\":2,\"key_id\":\"k\",\"timestamp\":1,\"nonce\":\"550e8400-e29b-41d4-a716-446655440000\",\"payload\":\"YQ\",\"signature\":\"\"}","{\"schema\":1,\"key_id\":\"k\",\"timestamp\":1,\"nonce\":\"bad\",\"payload\":\"YQ\",\"signature\":\"\"}"})assertThrows(IllegalArgumentException.class,()->SecureEnvelope.parse(json.getBytes(StandardCharsets.UTF_8),1000));}
 @Test void rejectsOversize(){assertThrows(IllegalArgumentException.class,()->SecureEnvelope.parse(new byte[20],10));}
}
