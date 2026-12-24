package mc.venyx.cosmetics;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import java.util.*;
class CollectionTest {
 @Test void compatible(){
  assertEquals(List.of("flame","hat","companion","gadget","join","kill","victory"),Effects.IDS.subList(0,7));
  assertEquals(21,new HashSet<>(Effects.IDS).size());
  assertEquals(21,Effects.IDS.size());
 }
 @Test void combination(){
  for(String trail:Effects.TRAILS)for(String aura:Effects.AURAS){
   long keep=Effects.bit("victory")|Effects.bit("hat")|(1L<<33);
   long mask=Effects.toggle(Effects.toggle(keep,trail),aura);
   assertEquals(keep|Effects.bit(trail)|Effects.bit(aura),mask);
   assertEquals(keep,Effects.toggle(Effects.toggle(mask,trail),aura));
  }
 }
 @Test void swap(){
  long mask=Effects.toggle(Effects.bit("flame")|Effects.bit("wings"),"sakura");
  assertEquals(Effects.bit("sakura")|Effects.bit("wings"),mask);
  assertEquals(Effects.bit("sakura")|Effects.bit("halo"),Effects.toggle(mask,"halo"));
 }
}
