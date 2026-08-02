package org.twentyonez.mqttCraft.security;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;
class SecretResolverTest {
 @TempDir Path dir;
 @Test void readsFileAndRemovesOnlyOneFinalNewline()throws Exception{Path f=dir.resolve("secret");Files.writeString(f,"abc\n\n");assertEquals("abc\n",new String(new SecretResolver().resolve(null,f.toString()).orElseThrow(),StandardCharsets.UTF_8));}
 @Test void rejectsBothSources(){assertThrows(IllegalArgumentException.class,()->new SecretResolver().resolve("ENV","file"));}
 @Test void missingIsEmpty(){assertTrue(new SecretResolver().resolve(null,dir.resolve("none").toString()).isEmpty());}
}
