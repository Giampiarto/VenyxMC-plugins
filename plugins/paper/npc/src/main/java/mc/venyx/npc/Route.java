package mc.venyx.npc;
import java.util.*;
record Route(String server,String queue,String title,boolean maintenance){
 Route {
   if(!server.isEmpty()&&!server.matches("[a-zA-Z0-9_-]{1,48}"))throw new IllegalArgumentException(server);
   if(!Set.of("","Solo","Duos","Trios").contains(queue)||(!server.isEmpty()&&!queue.isEmpty()))throw new IllegalArgumentException(queue);
   if(!maintenance&&server.isEmpty()&&queue.isEmpty())throw new IllegalArgumentException();
 }
}
