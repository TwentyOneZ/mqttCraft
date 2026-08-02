package org.twentyonez.mqttCraft.handler;
import org.junit.jupiter.api.Test;
import org.twentyonez.mqttCraft.util.Base64Url;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;
import static org.junit.jupiter.api.Assertions.*;
class PayloadHandlerTest {
 @Test void secureHandlerAlwaysProducesOneOpaqueArgument(){Base64CommandHandler h=new Base64CommandHandler("externalmqtt",256);for(String attack:new String[]{"/stop","op Player","texto com espaços","texto\ncom\nquebras","<server.online_players>","&click_command[/op Player]"}){byte[] bytes=attack.getBytes(StandardCharsets.UTF_8);String encoded=Base64Url.encode(bytes),command=h.commandFor(bytes,encoded);assertEquals("externalmqtt "+encoded,command);assertEquals(2,command.split(" ",-1).length);assertFalse(command.contains(attack));}}
 @Test void legacyAllowsSafeTokens(){LegacyTextCommandHandler h=new LegacyTextCommandHandler("mqttstate lampada",Pattern.compile("^[A-Za-z0-9._:/-]{1,128}$"),128,256);assertEquals("mqttstate lampada on",h.commandFor("on".getBytes(StandardCharsets.UTF_8),""));assertEquals("mqttstate lampada off",h.commandFor("off".getBytes(StandardCharsets.UTF_8),""));}
 @Test void legacyRejectsUnsafeAndOversized(){LegacyTextCommandHandler h=new LegacyTextCommandHandler("mqttstate lampada",Pattern.compile("^[A-Za-z0-9._:/-]{1,128}$"),5,256);assertThrows(IllegalArgumentException.class,()->h.commandFor("two words".getBytes(StandardCharsets.UTF_8),""));assertThrows(IllegalArgumentException.class,()->h.commandFor("a\nb".getBytes(StandardCharsets.UTF_8),""));assertThrows(IllegalArgumentException.class,()->h.commandFor("123456".getBytes(StandardCharsets.UTF_8),""));}
}
