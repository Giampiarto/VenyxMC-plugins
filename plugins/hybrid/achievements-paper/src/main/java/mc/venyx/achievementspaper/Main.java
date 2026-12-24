package mc.venyx.achievementspaper;
import mc.venyx.game.Game;
import mc.venyx.storage.Store;
import java.util.*;
import java.util.concurrent.*;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.permissions.PermissionAttachment;
import net.kyori.adventure.text.Component;

public final class Main extends Game {
 record Goal(String id,String event,int target,String mode,Material icon,String it,String en,String reward){}
 private final List<Goal> goals=new ArrayList<>();
 private final Map<UUID,PermissionAttachment> grants=new HashMap<>();
 private final Map<UUID,Long> totals=new ConcurrentHashMap<>();
 private final Map<UUID,Long> kills=new HashMap<>();
 private Store db;
 public void onEnable(){
   start();db=new Store("ACHIEVEMENTS");
   var section=getConfig().getConfigurationSection("goals");
   for(String id:section.getKeys(false)){
     var g=section.getConfigurationSection(id);
     if(!id.matches("[a-z0-9_-]{1,48}")||goals.size()>=54||g.getInt("target")<=0)throw new IllegalArgumentException(id);
     goals.add(new Goal(id,g.getString("event"),g.getInt("target"),g.getString("mode","*"),Material.valueOf(g.getString("icon")),g.getString("it",id),g.getString("en",id),g.getString("reward","")));
   }
   win(p->record(p,"win",1));placeholders("venyxachievements",(u,k)->k.equals("total")?totals.getOrDefault(u,0L).toString():null);
   for(Player p:Bukkit.getOnlinePlayers())load(p,false);
   Bukkit.getScheduler().runTaskTimer(this,()->{
     var levels=Bukkit.getPluginManager().getPlugin("VenyxLevels");
     if(levels!=null&&levels.isEnabled())for(Player p:Bukkit.getOnlinePlayers())LevelReader.read(this,levels,p,l->record(p,"level",l));
   },100,600);
 }
 public void onDisable(){if(db!=null)db.close();}
 public CompletableFuture<Map<String,Long>> profile(UUID u){return db.profile(u);}
 @EventHandler public void join(PlayerJoinEvent e){load(e.getPlayer(),false);}
 @EventHandler public void quit(PlayerQuitEvent e){var u=e.getPlayer().getUniqueId();grants.remove(u);totals.remove(u);kills.remove(u);}
 @EventHandler public void death(PlayerDeathEvent e){
   Player p=e.getEntity().getKiller();if(p==null||p.equals(e.getEntity()))return;
   long now=System.currentTimeMillis();if(now-kills.getOrDefault(p.getUniqueId(),0L)<10000)return;
   kills.put(p.getUniqueId(),now);record(p,"kill",1);
 }
 @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true) public void craft(CraftItemEvent e){if(e.getWhoClicked() instanceof Player p&&e.getAction()!=InventoryAction.NOTHING)record(p,"craft",1);}
 public void record(Player p,String event,int amount){
   if(!Bukkit.isPrimaryThread())throw new IllegalStateException("main thread");
   if(amount<1||amount>10000||!allowed(p,"earn")||p.getGameMode()==GameMode.CREATIVE||p.getGameMode()==GameMode.SPECTATOR)return;
   UUID id=p.getUniqueId();String name=p.getName();
   for(Goal g:goals)if(g.event.equals(event)&&(g.mode.equals("*")||g.mode.equals(getConfig().getString("mode")))){
     deliver(p,db.submit(c->Goals.update(c,id,name,g.id,amount,g.target,event.equals("level"))),first->{
       if(first){say(p,"done",en(p)?g.en:g.it);load(p,false);}
     });
   }
 }
 final class Menu implements InventoryHolder {
   final Inventory inv;
   Menu(Player p){inv=Bukkit.createInventory(this,Math.max(9,9*((goals.size()+8)/9)),message(p,"title"));}
   public Inventory getInventory(){return inv;}
 }
 void load(Player p,boolean show){
   deliver(p,profile(p.getUniqueId()),m->{
     var u=p.getUniqueId();totals.put(u,m.getOrDefault("completed",0L));Menu menu=show?new Menu(p):null;
     for(Goal g:goals){
       boolean done=m.containsKey("done."+g.id);
       if(done&&!g.reward.isBlank())grants.computeIfAbsent(u,k->p.addAttachment(this)).setPermission("venyx.cosmetics."+g.reward,true);
       if(show){
         var item=new ItemStack(done?Material.EMERALD:g.icon);
         item.editMeta(meta->{meta.displayName(Component.text((done?"✓ ":"")+(en(p)?g.en:g.it)));meta.lore(List.of(Component.text(Math.min(g.target,m.getOrDefault("goal."+g.id,0L))+"/"+g.target+" • "+g.mode)));});
         menu.inv.addItem(item);
       }
     }
     if(show)p.openInventory(menu.inv);
   });
 }
 public boolean onCommand(CommandSender s,Command c,String label,String[] args){if(s instanceof Player p&&allowed(p,"view")&&ready(p))load(p,true);return true;}
 @EventHandler public void click(InventoryClickEvent e){if(e.getView().getTopInventory().getHolder() instanceof Menu)e.setCancelled(true);}
 @EventHandler public void drag(InventoryDragEvent e){if(e.getView().getTopInventory().getHolder() instanceof Menu)e.setCancelled(true);}
}
