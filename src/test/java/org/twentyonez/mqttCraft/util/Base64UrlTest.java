package org.twentyonez.mqttCraft.util;
import org.junit.jupiter.api.Test;
import java.nio.charset.StandardCharsets;
import static org.junit.jupiter.api.Assertions.*;
class Base64UrlTest {
 @Test void roundTripsOpaqueValues(){for(String v:new String[]{"olá 世界","with spaces","with\nlines","{\"command\":\"/stop\"}"})assertArrayEquals(v.getBytes(StandardCharsets.UTF_8),Base64Url.decode(Base64Url.encode(v.getBytes(StandardCharsets.UTF_8)),100));}
 @Test void rejectsPaddingAndInvalidAlphabet(){assertThrows(IllegalArgumentException.class,()->Base64Url.decode("YQ==",10));assertThrows(IllegalArgumentException.class,()->Base64Url.decode("a+b/",10));assertThrows(IllegalArgumentException.class,()->Base64Url.decode("A",10));}
 @Test void enforcesDecodedLimit(){assertThrows(IllegalArgumentException.class,()->Base64Url.decode(Base64Url.encode(new byte[11]),10));}
}
