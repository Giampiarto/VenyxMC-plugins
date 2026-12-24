package mc.venyx.selector;
import java.util.*;
final class MenuRules {
 static void validate(String id,int slot,Set<Integer> slots,int size){
   if(!id.matches("[A-Za-z0-9_-]{1,48}")||slot<0||slot>=size||!slots.add(slot))
     throw new IllegalArgumentException("Destinazione o slot non valido/duplicato: "+id+" ("+slot+")");
 }
 static String online(String raw){
   if(raw==null||!raw.matches("[0-9]{1,9}(/[0-9]{1,9}| online)?"))return null;
   return raw.split("[/ ]",2)[0];
 }
 static String format(String template,String value){
   return template.contains("{online}")?template.replace("{online}",value):template.stripTrailing()+" "+value;
 }
 static String toggle(String csv,String id){
   var favorites=new TreeSet<>(Arrays.asList(csv.split(",")));favorites.remove("");
   if(!favorites.add(id))favorites.remove(id);return String.join(",",favorites);
 }
 static boolean available(boolean maintenance,String count){return !maintenance&&!"-".equals(count);}
}
