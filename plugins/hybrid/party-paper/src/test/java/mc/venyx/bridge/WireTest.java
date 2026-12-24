package mc.venyx.bridge;
import mc.venyx.wire.Wire;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
class WireTest {
 @Test void signed(){
   String k=UUID.randomUUID().toString();var sender=new Wire(k);var receiver=new Wire(k);
   var u=UUID.randomUUID();var packet=sender.sign("go",u,"bw-lobby");
   assertNull(receiver.read(packet,"sync",u));assertNull(receiver.read(packet,"go",UUID.randomUUID()));
   assertNull(new Wire(UUID.randomUUID().toString()).read(packet,"go",u));
   var copy=packet.clone();copy[copy.length-1]^=1;assertNull(receiver.read(copy,"go",u));
   assertEquals("bw-lobby",receiver.read(packet,"go",u));assertNull(receiver.read(packet,"go",u));
 }
}
