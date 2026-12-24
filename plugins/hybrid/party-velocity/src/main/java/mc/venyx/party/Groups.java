package mc.venyx.party;
import java.util.*;

public final class Groups {
 private record Invite(UUID leader,long expires){}
 private final Map<UUID,Invite> invites=new HashMap<>();
 private final Map<UUID,List<UUID>> byMember=new HashMap<>();
 public synchronized List<UUID> members(UUID id){return byMember.getOrDefault(id,List.of());}
 private void save(List<UUID> next){
   List<UUID> copy=List.copyOf(next);for(UUID u:copy)byMember.put(u,copy);
 }
 public synchronized boolean leader(UUID id){return !members(id).isEmpty()&&members(id).getFirst().equals(id);}
 public synchronized Optional<UUID> inviter(UUID id){
   Invite i=invites.get(id);
   if(i==null)return Optional.empty();
   if(i.expires<=System.currentTimeMillis()||!leader(i.leader)){invites.remove(id);return Optional.empty();}
   return Optional.of(i.leader);
 }
 public synchronized boolean decline(UUID id){return invites.remove(id)!=null;}
 public synchronized boolean change(String op,UUID actor,UUID other,int max,long ttl){
   var team=new ArrayList<>(members(actor));long now=System.currentTimeMillis();
   invites.entrySet().removeIf(e->e.getValue().expires<=now);
   if(op.equals("create")&&team.isEmpty()){invites.remove(actor);save(List.of(actor));return true;}
   if(op.equals("accept")){
     var i=invites.get(actor);
     if(!team.isEmpty()||i==null||!i.leader.equals(other)||!leader(other)||members(other).size()>=max)return false;
     team.addAll(members(other));team.add(actor);save(team);invites.remove(actor);return true;
   }
   if(op.equals("invite")&&team.isEmpty()&&other!=null&&!actor.equals(other)
       &&!byMember.containsKey(other)&&!invites.containsKey(other)&&max>1){
     invites.remove(actor);team.add(actor);save(team);
   }
   if(team.isEmpty()||(!op.equals("leave")&&!leader(actor)))return false;
   switch(op){
     case "invite":
       if(other==null||byMember.containsKey(other)||team.size()>=max||invites.containsKey(other))return false;
       invites.put(other,new Invite(actor,now+ttl));return true;
     case "kick":
       if(actor.equals(other)||!team.remove(other))return false;
       byMember.remove(other);break;
     case "leave":team.remove(actor);byMember.remove(actor);break;
     case "promote":
       if(actor.equals(other)||!team.remove(other))return false;
       team.addFirst(other);break;
     case "disband":team.forEach(byMember::remove);team.clear();break;
     default:return false;
   }
   save(team);
   if(!leader(actor))invites.values().removeIf(i->i.leader.equals(actor));
   return true;
 }
 public synchronized void disconnect(UUID u){invites.remove(u);change("leave",u,null,0,0);}
}
