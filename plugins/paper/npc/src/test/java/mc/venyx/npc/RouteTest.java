package mc.venyx.npc;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class RouteTest {
 @Test void routes(){new Route("bw-lobby","","",false);new Route("","Duos","",false);assertThrows(IllegalArgumentException.class,()->new Route("","op player","",false));assertThrows(IllegalArgumentException.class,()->new Route("a","Solo","",false));}
}
