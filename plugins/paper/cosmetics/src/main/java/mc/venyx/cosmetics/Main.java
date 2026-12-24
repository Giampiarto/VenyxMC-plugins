package mc.venyx.cosmetics;
import mc.venyx.game.Game;
import mc.venyx.storage.Store;
import java.util.*;
import java.util.concurrent.*;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.command.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.*;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.*;
import net.kyori.adventure.text.Component;

public final class Main extends Game {
 private final Map<UUID,Long> selected=new ConcurrentHashMap<>();
 private final Map<Integer,String> slots=new HashMap<>();
 private final Map<String,ItemDisplay> displays=new HashMap<>();
 private final Set<UUID> pending=new HashSet<>();
 private final Set<UUID> loading=new HashSet<>();
 private final Map<UUID,Long> retryAfter=new HashMap<>();
 private Store db;private boolean competitive;
 public void onEnable(){
   start();db=new Store("COSMETICS",true);
   db.submit(c->true).exceptionally(e->{getLogger().warning("MariaDB non raggiungibile. Nuovo tentativo al caricamento del profilo.");return false;});
   competitive=getConfig().getBoolean("competitive")||Bukkit.getPluginManager().isPluginEnabled("BedWars1058");
   for(String id:getConfig().getConfigurationSection("effects").getKeys(false)){
     Effects.bit(id);int slot=getConfig().getInt("effects."+id+".slot",-1);
     if(slot<0||slot==4||slot>=36||slots.put(slot,id)!=null)throw new IllegalArgumentException(id);
     Material.valueOf(getConfig().getString("effects."+id+".icon"));
   }
   placeholders("venyxcosmetics",(u,k)->k.equals("active")?String.join(", ",equipped(u)):null);
   Bukkit.getScheduler().runTaskTimer(this,()->{
     for(Player p:Bukkit.getOnlinePlayers())if(!selected.containsKey(p.getUniqueId()))load(p,false);
   },300,300);
   win(this::victory);for(Player p:Bukkit.getOnlinePlayers())load(p,false);
   Bukkit.getScheduler().runTaskTimer(this,this::tick,20,Math.max(8,getConfig().getInt("interval-ticks")));
 }
 public void onDisable(){displays.values().forEach(Entity::remove);if(db!=null)db.close();}
 public List<String> equipped(UUID u){long mask=selected.getOrDefault(u,0L);return Effects.IDS.stream().filter(id->(mask&Effects.bit(id))!=0).toList();}
 public CompletableFuture<Map<String,Long>> profile(UUID u){return db.profile(u);}
 private boolean blocked(Player p){return competitive||hidden(p);} private boolean hidden(Player p){return p.getGameMode()==GameMode.SPECTATOR||p.isInvisible()||p.getMetadata("vanished").stream().anyMatch(v->v.asBoolean())||getConfig().getStringList("disabled-worlds").contains(p.getWorld().getName());}
 boolean active(Player p,String id){return slots.containsValue(id)&&Effects.visible(selected.getOrDefault(p.getUniqueId(),0L),id,allowed(p,id),blocked(p));}
 public void victory(Player p){
   if(!Bukkit.isPrimaryThread())throw new IllegalStateException("main thread");
   if(slots.containsValue("victory")&&Effects.visible(selected.getOrDefault(p.getUniqueId(),0L),"victory",allowed(p,"victory"),hidden(p)||getConfig().getBoolean("competitive")))
     p.getWorld().spawnParticle(Particle.END_ROD,p.getLocation().add(0,1.5,0),24,0.5,0.5,0.5,0.06);
 }
 void burst(Player p,String id){if(active(p,id))p.getWorld().spawnParticle(Particle.FIREWORK,p.getLocation().add(0,1,0),16,0.4,0.5,0.4,0.05);}
 String tr(Player p,String it,String en){return en(p)?en:it;}
 void notice(Player p,String it,String en){p.sendMessage(Component.text(tr(p,it,en)));}
 void load(Player p,boolean join){
   UUID u=p.getUniqueId();
   if(retryAfter.getOrDefault(u,0L)>System.currentTimeMillis()||!loading.add(u))return;
   deliver(p,profile(u).exceptionally(err->null),m->{
     if(Bukkit.getPlayer(u)!=p)return;
     loading.remove(u);
     if(m==null)retryAfter.put(u,System.currentTimeMillis()+10000);
     else{
       retryAfter.remove(u);selected.put(u,m.getOrDefault("mask",0L));
       if(join)burst(p,"join");
     }
     if(p.getOpenInventory().getTopInventory().getHolder() instanceof Menu menu)render(p,menu);
   });
 }
 @EventHandler public void join(PlayerJoinEvent e){load(e.getPlayer(),true);}
 @EventHandler public void quit(PlayerQuitEvent e){UUID u=e.getPlayer().getUniqueId();selected.remove(u);pending.remove(u);loading.remove(u);retryAfter.remove(u);remove(u+"hat");remove(u+"companion");}
 @EventHandler public void death(PlayerDeathEvent e){var p=e.getEntity().getKiller();if(p!=null)burst(p,"kill");}
 void remove(String key){var d=displays.remove(key);if(d!=null)d.remove();}
 void tick(){
   double t=System.nanoTime()/1.0e9;
   for(Player p:Bukkit.getOnlinePlayers()){
     if(!selected.containsKey(p.getUniqueId()))continue;
     if(!p.isDead()&&!blocked(p)){
       long mask=selected.get(p.getUniqueId());
       for(String id:Effects.IDS)if((mask&Effects.bit(id))!=0&&(Effects.TRAILS.contains(id)||Effects.AURAS.contains(id))&&active(p,id))Art.play(p,id,t);
     }
     for(String id:List.of("hat","companion")){
       String key=p.getUniqueId()+id;var d=displays.get(key);
       if(!active(p,id)||p.isDead()){remove(key);continue;}
       var l=id.equals("hat")?p.getEyeLocation().add(0,0.55,0):p.getLocation().add(Math.sin(t),1.25,Math.cos(t));
       if(d==null||!d.isValid()||d.getWorld()!=p.getWorld()){
         remove(key);if(displays.size()>=getConfig().getInt("max-displays"))continue;
         d=l.getWorld().spawn(l,ItemDisplay.class,x->{x.setPersistent(false);x.setInvulnerable(true);x.setViewRange(0.45f);x.setTeleportDuration(8);x.setItemStack(new ItemStack(id.equals("hat")?Material.GOLDEN_HELMET:Material.AMETHYST_CLUSTER));});
         displays.put(key,d);
       }else d.teleport(l);
     }
   }
 }
 final class Menu implements InventoryHolder {
   final Inventory inv;Menu(Player p){inv=Bukkit.createInventory(this,45,message(p,"title"));}
   public Inventory getInventory(){return inv;}
 }
 ItemStack item(Material mat,Component title){var i=new ItemStack(mat);i.editMeta(meta->meta.displayName(title));return i;}
 void open(Player p){
   Menu menu=new Menu(p);render(p,menu);p.openInventory(menu.inv);
 }
 void render(Player p,Menu menu){
   boolean online=selected.containsKey(p.getUniqueId());
   if(!online)menu.inv.setItem(4,item(Material.CLOCK,Component.text(loading.contains(p.getUniqueId())?
     tr(p,"Caricamento profilo…","Loading profile…"):tr(p,"Solo anteprima • riprovo automaticamente","Preview only • retrying automatically"))));
   else menu.inv.clear(4);
   for(int i=0;i<45;i++)if(i!=4&&!slots.containsKey(i)){
     Material glass=switch(i){
       case 0,1,9,36,37 -> Material.LIGHT_BLUE_STAINED_GLASS_PANE;
       case 3,5,39,41 -> Material.YELLOW_STAINED_GLASS_PANE;
       case 7,8,17,43,44 -> Material.ORANGE_STAINED_GLASS_PANE;
       default -> Material.BLACK_STAINED_GLASS_PANE;
     };
     menu.inv.setItem(i,item(glass,Component.empty()));
   }
   if(online)menu.inv.setItem(4,item(Material.NETHER_STAR,Component.text(tr(p,"Collezione • ","Collection • ")+slots.size())));
   slots.forEach((slot,id)->{
     var cfg=getConfig().getConfigurationSection("effects."+id);
     var prefix=!allowed(p,id)?message(p,"locked"):active(p,id)?message(p,"active"):Component.empty();
     boolean on=active(p,id),unlocked=allowed(p,id);
     String kind=Effects.TRAILS.contains(id)?tr(p,"Scia • una alla volta","Trail • one at a time"):
       Effects.AURAS.contains(id)?tr(p,"Aura • una alla volta","Aura • one at a time"):
       Effects.BURSTS.contains(id)?tr(p,"Effetto istantaneo","Instant effect"):tr(p,"Accessori ed eventi","Accessories and events");
     String hint=!unlocked?tr(p,"Non ancora sbloccato","Not unlocked yet"):!online?tr(p,"Solo anteprima","Preview only"):
       Effects.BURSTS.contains(id)?tr(p,"Clic per usare","Click to use"):on?tr(p,"Clic per togliere","Click to remove"):tr(p,"Clic per attivare","Click to equip");
     var icon=item(Material.valueOf(cfg.getString("icon")),prefix.append(Component.text(cfg.getString(en(p)?"en":"it",id))));
     icon.editMeta(meta->{
       meta.setEnchantmentGlintOverride(on);
       meta.lore(List.of(Component.text(kind,net.kyori.adventure.text.format.TextColor.color(0x59BCE9)),
         Component.text(hint,net.kyori.adventure.text.format.TextColor.color(unlocked?0xF3D16C:0xE36B5D))));
     });
     menu.inv.setItem(slot,icon);
   });
   if(Bukkit.getPluginManager().isPluginEnabled("UltraCosmetics"))menu.inv.setItem(38,item(Material.CHEST,message(p,"classic")));
   menu.inv.setItem(40,item(Material.BARRIER,message(p,"clear")));
 }
 public boolean onCommand(CommandSender s,Command c,String label,String[] a){
   if(s instanceof Player p&&ready(p)){
     if(!allowed(p,"open"))notice(p,"Non hai il permesso di aprire i cosmetici.","You lack permission to open cosmetics.");
     else if(blocked(p))notice(p,"Cosmetici disattivati in questa modalità o mentre sei invisibile.","Cosmetics disabled here or while invisible.");
     else{
       if(!selected.containsKey(p.getUniqueId()))load(p,false);
       open(p);
     }
   }
   return true;
 }
 @EventHandler public void drag(InventoryDragEvent e){if(e.getView().getTopInventory().getHolder() instanceof Menu)e.setCancelled(true);}
 @EventHandler public void click(InventoryClickEvent e){
   if(!(e.getView().getTopInventory().getHolder() instanceof Menu))return;e.setCancelled(true);
   if(!(e.getWhoClicked() instanceof Player p)||blocked(p)||!allowed(p,"open")||!ready(p))return;
   int slot=e.getRawSlot();String id=slots.get(slot);var u=p.getUniqueId();
   if(slot==38&&Bukkit.getPluginManager().isPluginEnabled("UltraCosmetics")){
     Bukkit.getScheduler().runTask(this,()->{if(p.isOnline()&&!blocked(p)){p.closeInventory();p.performCommand("ultracosmetics menu");}});return;
   }
   if(slot!=40&&id==null)return;
   if(!selected.containsKey(u)){
     load(p,false);
     notice(p,"Profilo non ancora sincronizzato. Nessuna modifica salvata.","Profile not synced yet. No changes saved.");return;
   }
   if(slot!=40&&!allowed(p,id)){notice(p,"Questo cosmetico è ancora bloccato.","This cosmetic is locked.");return;}
   if(id!=null&&Effects.BURSTS.contains(id)){
     p.closeInventory();
     Art.play(p,id,System.nanoTime()/1.0e9);
     return;
   }
   if(!pending.add(u))return;
   String name=p.getName();long mask=slot==40?0:Effects.toggle(selected.getOrDefault(u,0L),id);
   var write=db.submit(c->Store.write(c,u,name,"mask",mask,"set"));
   deliver(p,write.handle((n,error)->error==null),ok->{
     if(Bukkit.getPlayer(u)!=p)return;
     pending.remove(u);
     if(!ok){
       selected.remove(u);retryAfter.put(u,System.currentTimeMillis()+10000);
       notice(p,"Salvataggio non confermato. Ricarico il profilo.","Save not confirmed. Reloading profile.");
     }else selected.put(u,mask);
     if(p.getOpenInventory().getTopInventory().getHolder() instanceof Menu menu)render(p,menu);
   });
 }
}


