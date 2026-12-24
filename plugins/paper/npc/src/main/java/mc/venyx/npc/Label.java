package mc.venyx.npc;
final class Label {
 static final String DEFAULT="<gradient:#95ff65:#00e6ff>{online} online</gradient>";
 static String format(String format,String value,String unknown,String offline){
   if("-".equals(value))return offline;
   if(value==null||!value.matches("[0-9]{1,9}(/\\d+| online)?"))return unknown;
   return format.replace("{online}",value.split("[/ ]")[0]);
 }
}
