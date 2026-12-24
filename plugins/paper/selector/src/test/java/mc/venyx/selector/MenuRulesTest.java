package mc.venyx.selector;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class MenuRulesTest {
 @Test void slots(){
   var used=new HashSet<Integer>();used.add(40);MenuRules.validate("bw-lobby",0,used,45);
   assertThrows(IllegalArgumentException.class,()->MenuRules.validate("smp",0,used,45));
   assertThrows(IllegalArgumentException.class,()->MenuRules.validate("smp",40,used,45));
   assertThrows(IllegalArgumentException.class,()->MenuRules.validate("smp",45,used,45));
   assertThrows(IllegalArgumentException.class,()->MenuRules.validate("bad,server",1,used,45));
 }
 @Test void state(){
   assertEquals("smp",MenuRules.toggle("smp,survival","survival"));assertEquals("smp",MenuRules.toggle("","smp"));
   assertFalse(MenuRules.available(true,"1/4"));assertFalse(MenuRules.available(false,"-"));
   assertTrue(MenuRules.available(false,"0/50"));
 }
 @Test void onlineOnly(){
   for(String raw:List.of("0","0/20","0 online"))assertEquals("Online 0",MenuRules.format("Online {online}",MenuRules.online(raw)));
   assertEquals("Online 17",MenuRules.format("Online ",MenuRules.online("17/200")));
   assertEquals("<gold>7",MenuRules.format("<gold>{online}",MenuRules.online("7/20")));
 }
 @Test void unknown(){assertNull(MenuRules.online(null));for(String n:List.of("?","-","4/X","<bold>2"))assertNull(MenuRules.online(n));}
}
