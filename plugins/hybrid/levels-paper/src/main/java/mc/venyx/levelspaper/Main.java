package mc.venyx.levelspaper;
import mc.venyx.game.Game;
import mc.venyx.storage.Store;
import java.util.*;
import java.util.concurrent.*;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.*;
import org.bukkit.permissions.PermissionAttachment;

public final class Main extends Game {
 private Store db;
 private final Map<UUID,Long> xp=new ConcurrentHashMap<>();
 private final Map<UUID,Integer> levels=new ConcurrentHashMap<>();
 private final Map<UUID,int[]> activity=new HashMap<>();
 private final Map<UUID,PermissionAttachment> grants=new HashMap<>();
 private final Map<UUID,Long> recent=new HashMap<>();
 public void onEnable(){
   start();level(0);db=new Store("LEVELS");
   placeholders("venyxlevels",(u,k)->switch(k){case "level"->""+levels.getOrDefault(u,1);case "xp"->""+xp.getOrDefault(u,0L);default->null;});
   win(p->earn(p,"win",null));
   for(Player p:Bukkit.getOnlinePlayers())load(p);
   Bukkit.getScheduler().runTaskTimer(this,()->{
     for(Player p:Bukkit.getOnlinePlayers()){
       int[] a=activity.remove(p.getUniqueId());
       if(a!=null&&Curve.active(a[0],a[1]))earn(p,"active",null);
     }
   },1200,1200);
 }
 public void onDisable(){if(db!=null)db.close();}
 public int level(long value){return Curve.level(value,getConfig().getInt("max-level"),getConfig().getInt("base"),getConfig().getInt("growth"));}
 public CompletableFuture<Map<String,Long>> profile(UUID u){return db.profile(u);}
 void apply(Player p,long total){
   UUID u=p.getUniqueId();int next=level(total);
   xp.put(u,total);Integer old=levels.put(u,next);
   if(old!=null&&next>old)say(p,"reward",next);
   if(old!=null&&next==old)return;
   var grant=grants.computeIfAbsent(u,id->p.addAttachment(this));
   var rewards=getConfig().getConfigurationSection("rewards");
   if(rewards!=null)for(String threshold:rewards.getKeys(false))if(next>=Integer.parseInt(threshold))
     grant.setPermission("venyx.cosmetics."+rewards.getString(threshold),true);
 }
 void load(Player p){deliver(p,profile(p.getUniqueId()),m->apply(p,m.getOrDefault("xp",0L)));}
 @EventHandler public void join(PlayerJoinEvent e){load(e.getPlayer());}
 @EventHandler public void leave(PlayerQuitEvent e){
   UUID u=e.getPlayer().getUniqueId();xp.remove(u);levels.remove(u);grants.remove(u);activity.remove(u);recent.remove(u);
 }
 @EventHandler(ignoreCancelled=true,priority=EventPriority.MONITOR) public void move(PlayerMoveEvent e){
   if(e.getTo()==null||e.getPlayer().isInsideVehicle())return;
   var a=activity.computeIfAbsent(e.getPlayer().getUniqueId(),k->new int[2]);
   if(e.hasChangedBlock())a[0]++;
   if(Math.abs(e.getFrom().getYaw()-e.getTo().getYaw())>8)a[1]++;
 }
 @EventHandler public void death(PlayerDeathEvent e){
   var p=e.getEntity().getKiller();if(p!=null&&!p.equals(e.getEntity()))earn(p,"kill",e.getEntity().getUniqueId());
 }
 void earn(Player p,String event,UUID victim){
   if(!allowed(p,"earn")||p.getGameMode()==GameMode.CREATIVE||p.getGameMode()==GameMode.SPECTATOR)return;
   UUID u=p.getUniqueId();String name=p.getName();long now=System.currentTimeMillis();
   if(victim!=null&&now-recent.getOrDefault(u,0L)<4000)return;
   if(victim!=null)recent.put(u,now);
   long amount=Math.round(getConfig().getInt("xp."+event)*getConfig().getDouble("multiplier")*(allowed(p,"bonus")?getConfig().getDouble("bonus"):1));
   if(amount<=0||amount>100000)return;
   long delay=1000L*Math.max(1,getConfig().getInt("victim-delay"));
   deliver(p,db.submit(c->{
     if(victim!=null){
       String key="kill."+victim;
       Store.write(c,u,name,key,0,"max");
       if(now-Store.read(c,u).get(key)<delay)return -1L;
       Store.write(c,u,name,key,now,"set");
     }
     Store.write(c,u,name,"xp",amount,"add");return Store.read(c,u).get("xp");
   }),v->{if(v>=0)apply(p,v);});
 }
 public boolean onCommand(CommandSender s,Command cmd,String label,String[] args){
   if(s instanceof Player p&&ready(p)&&allowed(p,"view"))deliver(p,profile(p.getUniqueId()),m->{
     long v=m.getOrDefault("xp",0L);apply(p,v);say(p,"profile",level(v)+" • "+v+" XP");
   });return true;
 }
}
