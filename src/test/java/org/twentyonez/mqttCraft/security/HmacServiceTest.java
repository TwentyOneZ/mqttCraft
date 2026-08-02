package org.twentyonez.mqttCraft.security;
import org.junit.jupiter.api.Test;
import java.nio.charset.StandardCharsets;
import static org.junit.jupiter.api.Assertions.*;
class HmacServiceTest {
 private final HmacService h=new HmacService(); private final byte[] secret="correct horse".getBytes(StandardCharsets.UTF_8);
 private SecureEnvelope signed(){SecureEnvelope e=SecureEnvelope.unsigned("key",1785686400,"550e8400-e29b-41d4-a716-446655440000","anNvbg");return e.signed(h.sign("topic/a",e,secret));}
 @Test void validSignaturePasses(){assertTrue(h.verify("topic/a",signed(),secret));}
 @Test void mutationsAndWrongSecretFail(){SecureEnvelope e=signed();assertFalse(h.verify("topic/b",e,secret));assertFalse(h.verify("topic/a",e,"wrong".getBytes(StandardCharsets.UTF_8)));assertFalse(h.verify("topic/a",new SecureEnvelope(1,e.keyId(),e.timestamp()+1,e.nonce(),e.payload(),e.signature()),secret));assertFalse(h.verify("topic/a",new SecureEnvelope(1,e.keyId(),e.timestamp(),"550e8400-e29b-41d4-a716-446655440001",e.payload(),e.signature()),secret));assertFalse(h.verify("topic/a",new SecureEnvelope(1,e.keyId(),e.timestamp(),e.nonce(),"eA",e.signature()),secret));}
 @Test void rejectsEmptySecret(){assertThrows(IllegalArgumentException.class,()->h.sign("t",signed(),new byte[0]));}
}
