package mc.venyx.party;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ActionsTest {
 final Groups g=new Groups();
 final UUID a=UUID.randomUUID(),b=UUID.randomUUID();
 @Test void aliases(){
  for(int i=0;i<Actions.EN.size();i++)assertEquals(Actions.EN.get(i),Actions.op(Actions.IT.get(i).toUpperCase(Locale.ROOT)));
  assertEquals(List.of("Ada","Ada2"),Actions.filter(List.of("Ada2","Bob","Ada","Ada"),"aD"));
 }
 @Test void tabRoles(){
  assertTrue(Actions.available("invite",false,false,false));
  assertFalse(Actions.available("accept",false,false,false));
  assertTrue(Actions.available("accept",false,false,true));
  assertFalse(Actions.available("go",true,false,false));
  assertFalse(Actions.available("kick",true,false,false));
  assertTrue(Actions.available("promote",true,true,false));
 }
 @Test void directInvite(){
  assertFalse(g.change("invite",a,a,4,60000));
  assertTrue(g.members(a).isEmpty());
  assertTrue(g.change("invite",a,b,4,60000));
  assertEquals(Optional.of(a),g.inviter(b));
  assertTrue(g.decline(b));assertFalse(g.change("accept",b,a,4,60000));
  assertTrue(g.change("invite",a,b,4,60000));
  assertTrue(g.change("accept",b,a,4,60000));
  assertFalse(g.change("promote",a,a,4,60000));
  assertEquals(List.of(a,b),g.members(b));
 }
}
