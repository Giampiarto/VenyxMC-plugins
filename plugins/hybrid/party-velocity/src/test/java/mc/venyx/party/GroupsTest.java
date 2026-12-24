package mc.venyx.party;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class GroupsTest {
 UUID a=UUID.randomUUID(),b=UUID.randomUUID(),c=UUID.randomUUID();Groups g=new Groups();
 boolean op(String s,UUID x,UUID y){return g.change(s,x,y,2,5000);}
 @Test void roles(){
   assertTrue(op("create",a,null));assertFalse(op("accept",b,a));assertTrue(op("invite",a,b));
   assertTrue(op("invite",a,c));assertTrue(op("accept",b,a));assertFalse(op("accept",c,a));
   assertFalse(op("kick",b,a));assertTrue(op("promote",a,b));assertTrue(g.leader(b));g.disconnect(b);assertTrue(g.leader(a));assertFalse(op("accept",c,a));
 }
 @Test void expired(){
   op("create",a,null);g.change("invite",a,b,2,-1);assertFalse(op("accept",b,a));
   op("invite",a,b);op("disband",a,null);op("create",a,null);assertFalse(op("accept",b,a));
 }
}
