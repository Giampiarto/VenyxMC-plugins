package mc.venyx.tutorial;
import mc.venyx.game.Game;
import mc.venyx.storage.Store;
import java.util.*;
import java.util.concurrent.*;
import java.nio.file.*;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.command.*;
import org.bukkit.event.*;
import org.bukkit.event.player.*;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.title.Title;
import net.kyori.adventure.text.*;

public final class Main extends Game {
 record Step(String type,int id,String it,String en,String world,double x,double y,double z){}
 private final List<Step> steps=new ArrayList<>();
 private final Map<UUID,Integer> positions=new HashMap<>();
 private final Map<UUID,BossBar> bars=new HashMap<>();
 private final Map<UUID,Location> start=new HashMap<>();
 private final Set<UUID> pending=new HashSet<>(),rewarded=new HashSet<>();
 private Store db;private String mode;private boolean editing;
 public void onEnable(){
   start();mode=getConfig().getString("mode");
   if(!mode.matches("[a-z0-9_-]{1,32}"))throw new IllegalArgumentException("mode");
   var section=getConfig().getConfigurationSection("steps");
   for(String id:section.getKeys(false)){
     var g=section.getConfigurationSection(id);String type=g.getString("type","");
     if(!Set.of("walk","sneak","interact","npc","point").contains(type))throw new IllegalArgumentException(id);
     steps.add(new Step(type,g.getInt("id",-1),g.getString("it",id),g.getString("en",id),g.getString("world",""),g.getDouble("x"),g.getDouble("y"),g.getDouble("z")));
   }
   if(steps.isEmpty())throw new IllegalArgumentException("steps");
   db=new Store("TUTORIAL");
   if(Bukkit.getPluginManager().isPluginEnabled("Citizens"))Bukkit.getPluginManager().registerEvents(new Talk(this),this);
   for(Player p:Bukkit.getOnlinePlayers())load(p,getConfig().getBoolean("auto-start"));
 }
 public void onDisable(){for(Player p:Bukkit.getOnlinePlayers())hide(p);if(db!=null)db.close();}
 public CompletableFuture<Map<String,Long>> profile(UUID u){return db.profile(u);}
 @EventHandler public void join(PlayerJoinEvent e){load(e.getPlayer(),getConfig().getBoolean("auto-start"));}
 @EventHandler public void quit(PlayerQuitEvent e){hide(e.getPlayer());UUID u=e.getPlayer().getUniqueId();pending.remove(u);rewarded.remove(u);}
 void reward(Player p){
   String id=getConfig().getString("reward","");
   if(id.matches("[a-z0-9_-]{1,32}")&&rewarded.add(p.getUniqueId()))p.addAttachment(this,"venyx.cosmetics."+id,true);
 }
 void load(Player p,boolean show){
   var u=p.getUniqueId();if(!pending.add(u))return;
   deliver(p,profile(u).handle((v,e)->v),m->{
     pending.remove(u);if(m==null){say(p,"error","");return;}
     if(m.containsKey("won."+mode))reward(p);
     if(show&&allowed(p,"use"))display(p,m.getOrDefault("step."+mode,0L).intValue());
   });
 }
 void hide(Player p){
   UUID u=p.getUniqueId();positions.remove(u);start.remove(u);var bar=bars.remove(u);if(bar!=null)p.hideBossBar(bar);
 }
 void display(Player p,int n){
   hide(p);if(n>=steps.size())return;
   UUID u=p.getUniqueId();positions.put(u,n);start.put(u,p.getLocation());
   Step s=steps.get(n);Component text=Component.text(en(p)?s.en:s.it);
   var bar=BossBar.bossBar(text,(n+1f)/steps.size(),BossBar.Color.BLUE,BossBar.Overlay.PROGRESS);
   bars.put(u,bar);p.showBossBar(bar);p.showTitle(Title.title(Component.text((n+1)+" / "+steps.size()),text));
 }
 void save(Player p,int next,boolean skip){
   UUID u=p.getUniqueId();String name=p.getName();if(!pending.add(u))return;
   deliver(p,db.submit(c->{Progress.save(c,u,name,mode,next,steps.size(),skip);return true;}).exceptionally(e->false),ok->{
     pending.remove(u);if(!ok){say(p,"error","");return;}
     if(skip){hide(p);say(p,"skip","");return;}
     display(p,next);if(next==steps.size()){reward(p);say(p,"done","");}
   });
 }
 boolean at(Player p,String action,int id){
   Integer n=positions.get(p.getUniqueId());if(n==null||!allowed(p,"use"))return false;
   Step step=steps.get(n);if(!action.equals(step.type)||action.equals("npc")&&step.id!=id)return false;
   save(p,n+1,false);return true;
 }
 @EventHandler(ignoreCancelled=true) public void sneak(PlayerToggleSneakEvent e){if(e.isSneaking())at(e.getPlayer(),"sneak",0);}
 @EventHandler public void interact(PlayerInteractEvent e){if(e.getAction()==org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK)at(e.getPlayer(),"interact",0);}
 @EventHandler(ignoreCancelled=true) public void walk(PlayerMoveEvent e){
   if(!e.hasChangedBlock())return;
   Player p=e.getPlayer();UUID u=p.getUniqueId();Integer n=positions.get(u);if(n==null||pending.contains(u))return;
   Step s=steps.get(n);var l=e.getTo();
   if(s.type.equals("walk")&&start.get(u).getWorld()==l.getWorld()&&start.get(u).distanceSquared(l)>=25)at(p,"walk",0);
   if(s.type.equals("point")&&l.getWorld().getName().equals(s.world)&&l.distanceSquared(new Location(l.getWorld(),s.x,s.y,s.z))<=4)at(p,"point",0);
 }
 public boolean onCommand(CommandSender sender,Command cmd,String label,String[] args){
   if(!(sender instanceof Player p)||!ready(p))return true;
   String op=args.length==0?"start":args[0];
   if(op.equals("edit")&&allowed(p,"admin"))edit(p,args);
   else if(!allowed(p,"use"))say(p,"error","");
   else if(op.equals("start"))load(p,true);
   else if(op.equals("skip"))save(p,steps.size(),true);
   else if(op.equals("repeat"))save(p,0,false);
   else say(p,"help","");return true;
 }
 void edit(Player p,String[] a){
   if(editing||a.length<4||!a[1].matches("[a-z0-9_-]{1,32}")||!Set.of("point","walk","sneak","interact","npc").contains(a[2])){say(p,"error","");return;}
   int i=a[2].equals("npc")?4:3;
   if(a.length<=i||i==4&&!a[3].matches("[0-9]{1,8}")){say(p,"error","");return;}
   var l=p.getLocation();var g=getConfig().createSection("steps."+a[1]);g.set("type",a[2]);if(i==4)g.set("id",Integer.parseInt(a[3]));
   g.set("world",l.getWorld().getName());g.set("x",l.getX());g.set("y",l.getY());g.set("z",l.getZ());
   String title=String.join(" ",Arrays.copyOfRange(a,i,a.length));g.set("it",title);g.set("en",title);
   String yaml=getConfig().saveToString();var dir=getDataFolder().toPath();editing=true;
   getLogger().info("Tutorial edit "+p.getUniqueId()+" "+a[1]+" "+a[2]);
   Bukkit.getScheduler().runTaskAsynchronously(this,()->{
     boolean success=false;
     try{Path temp=Files.createTempFile(dir,"tutorial",".tmp");Files.writeString(temp,yaml);Files.move(temp,dir.resolve("config.yml"),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);success=true;}
     catch(Exception e){getLogger().warning("Tutorial config write failed");}
     String key=success?"saved":"error";
     if(isEnabled())Bukkit.getScheduler().runTask(this,()->{editing=false;if(p.isOnline())say(p,key,"");});
   });
 }
}
