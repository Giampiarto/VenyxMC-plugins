package mc.venyx.party;
import java.util.*;

final class Actions {
 static final List<String> EN=List.of("create","invite","accept","decline","list","chat","go","promote","kick","leave","disband","help");
 static final List<String> IT=List.of("crea","invita","accetta","rifiuta","lista","chat","vai","promuovi","espelli","esci","sciogli","aiuto");
 static String op(String input){
   String value=input.toLowerCase(Locale.ROOT);
   int n=IT.indexOf(value);
   return n<0?value:EN.get(n);
 }
 static String label(String op,boolean english){return (english?EN:IT).get(EN.indexOf(op));}
 static boolean available(String op,boolean member,boolean leader,boolean invited){
   return switch(op){
     case "help" -> true;
     case "create" -> !member;
     case "invite" -> !member||leader;
     case "accept","decline" -> !member&&invited;
     case "chat","list","leave" -> member;
     case "go" -> !member||leader;
     case "promote","kick","disband" -> leader;
     default -> false;
   };
 }
 static List<String> filter(Collection<String> options,String prefix){
   return options.stream().filter(x->x.regionMatches(true,0,prefix,0,prefix.length())).distinct()
     .sorted(String.CASE_INSENSITIVE_ORDER).limit(60).toList();
 }
}
