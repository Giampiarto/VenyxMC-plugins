package mc.venyx.cosmetics;
import java.util.*;
final class Effects {
 static final List<String> IDS=List.of("flame","hat","companion","gadget","join","kill","victory",
   "sakura","frost","soul","emerald","spark","rainbow","halo","helix","hearts","music","wings","bloom","nova","pulse");
 static final List<String> TRAILS=List.of("flame","sakura","frost","soul","emerald","spark","rainbow");
 static final List<String> AURAS=List.of("halo","helix","hearts","music","wings");
 static final Set<String> BURSTS=Set.of("gadget","bloom","nova","pulse");
 static long toggle(long mask,String id){
   long b=bit(id);
   if((mask&b)!=0)return mask&~b;
   for(var group:List.of(TRAILS,AURAS))if(group.contains(id))for(String other:group)mask&=~bit(other);
   return mask|b;
 }
 static long bit(String id){int n=IDS.indexOf(id);if(n<0)throw new IllegalArgumentException(id);return 1L<<n;}
 static boolean visible(long mask,String id,boolean allowed,boolean blocked){return !blocked&&allowed&&(mask&bit(id))!=0;}
}
