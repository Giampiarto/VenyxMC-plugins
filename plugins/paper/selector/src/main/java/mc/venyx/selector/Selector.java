package mc.venyx.selector;
import java.util.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.configuration.ConfigurationSection;
import java.nio.file.Files;
import net.kyori.adventure.text.format.TextDecoration;
import java.io.*;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.inventory.*;
import org.bukkit.command.*;
import org.bukkit.event.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;

public final class Selector extends JavaPlugin implements Listener {
 interface Link {
   String status(String id);String previous(UUID id);void refresh(Player p);
   boolean solo(Player p);boolean transfer(Player p,String id);
 }
 record Mode(String id,int slot,Material icon,String title,boolean maintenance,ConfigurationSection cfg){}
 private YamlConfiguration config;
 private int size,star;
 private Material starIcon;
 private Map<Integer,ItemStack> frame;
 private boolean loading;
 private static final MiniMessage MM=MiniMessage.miniMessage();
 private static Component text(String s){return MM.deserialize(s).decoration(TextDecoration.ITALIC,false);}
 private static Material icon(String s){
   Material m=Material.matchMaterial(s);
   if(m==null||!m.isItem()||m.isAir())throw new IllegalArgumentException("Icona non valida: "+s);
   return m;
 }
 private void install(YamlConfiguration next){
   int rows=next.getInt("rows",5);
   if(rows<2||rows>6)throw new IllegalArgumentException("rows: 2-6");
   int capacity=rows*9,button=next.getInt("favorites.slot",capacity-5);
   Material buttonIcon=icon(next.getString("favorites.icon","NETHER_STAR"));
   Set<Integer> used=new HashSet<>();MenuRules.validate("favorites",button,used,capacity);
   var pending=new LinkedHashMap<String,Mode>();
   var section=Objects.requireNonNull(next.getConfigurationSection("modes"),"modes");
   for(String id:section.getKeys(false)){
     var m=Objects.requireNonNull(section.getConfigurationSection(id),id);
     if(!m.getBoolean("enabled",true))continue;
     int slot=m.getInt("slot",-1);MenuRules.validate(id,slot,used,capacity);
     String title=Objects.requireNonNull(m.getString("title"),"title: "+id);
     Material material=icon(m.getString("icon",""));
     item(material,text(title),List.of(),m.getBoolean("glow"));
     pending.put(id,new Mode(id,slot,material,title,m.getBoolean("maintenance"),m));
   }
   if(pending.isEmpty())throw new IllegalArgumentException("Nessuna modalità attiva");
   var panes=new HashMap<Integer,ItemStack>();
   for(var row:next.getMapList("decorations")){
     Material mat=icon(String.valueOf(row.get("icon")));
     var lore=new ArrayList<Component>();
     if(row.get("lore") instanceof List<?> lines)for(var line:lines)lore.add(text(line.toString()));
     var stack=item(mat,text(Objects.toString(row.get("title")," ")),lore,false);
     if(!(row.get("slots") instanceof List<?> cells))throw new IllegalArgumentException("decorations.slots");
     for(Object cell:cells){
       int pos=Integer.parseInt(cell.toString());
       if(pos<0||pos>=capacity)throw new IllegalArgumentException("Slot decorazione: "+pos);
       if(!used.contains(pos))panes.put(pos,stack);
     }
   }
   closeMenus();config=next;size=capacity;star=button;starIcon=buttonIcon;frame=panes;
   modes.clear();modes.putAll(pending);counts.keySet().retainAll(pending.keySet());polled=0;
   getLogger().info("Selettore pronto: "+rows+" righe, "+pending.size()+" modalità");
 }
 record Count(int n,long time){}
 private final Map<String,Mode> modes=new LinkedHashMap<>();
 private final Map<String,Count> counts=new HashMap<>();
 private final Map<UUID,Long> cooldown=new HashMap<>();
 private NamespacedKey favorites,last;
 private Link link;
 private long polled;
 private static final String CHANNEL="BungeeCord";
 public void onEnable(){
   saveDefaultConfig();
   favorites=new NamespacedKey(this,"favorites");last=new NamespacedKey(this,"last");
   try{var cfg=new YamlConfiguration();cfg.load(new File(getDataFolder(),"config.yml"));install(cfg);}
   catch(Exception e){throw new IllegalArgumentException("config.yml: "+e.getMessage(),e);}
   var plugin=Bukkit.getPluginManager().getPlugin("VenyxParty");
   if(plugin!=null&&plugin.isEnabled())link=new PartyLink(plugin);
   Bukkit.getPluginManager().registerEvents(this,this);
   Bukkit.getMessenger().registerOutgoingPluginChannel(this,CHANNEL);
   Bukkit.getMessenger().registerIncomingPluginChannel(this,CHANNEL,(ch,p,data)->{
     try(var in=new DataInputStream(new ByteArrayInputStream(data))){
       if(!"PlayerCount".equals(in.readUTF()))return;
       String id=in.readUTF();int n=in.readInt();
       if(modes.containsKey(id)&&n>=0)counts.put(id,new Count(n,System.currentTimeMillis()));
     }catch(IOException ignored){}
   });
   Bukkit.getScheduler().runTaskTimer(this,()->{
     for(Player p:Bukkit.getOnlinePlayers())if(p.getOpenInventory().getTopInventory().getHolder() instanceof Menu menu){
       poll(p);draw(p,menu);
     }
   },20,40);
 }
 public void onDisable(){closeMenus();}
 private void closeMenus(){
   for(Player p:Bukkit.getOnlinePlayers())if(p.getOpenInventory().getTopInventory().getHolder() instanceof Menu)p.closeInventory();
 }
 final class Menu implements InventoryHolder {
   final Inventory inv;boolean editing;
   Menu(Player p){inv=Bukkit.createInventory(this,size,msg(p,"title"));frame.forEach(inv::setItem);}
   public Inventory getInventory(){return inv;}
 }
 private boolean allow(Player p,String action){return p.hasPermission(config.getString("permission","venyx.selector")+"."+action);}
 private String language(Player p){
   String lang=config.getString("language","auto");
   if(lang.equals("auto"))lang="en".equals(p.locale().getLanguage())?"en":"it";
   return lang;
 }
 private String raw(Player p,String key){return config.getString(language(p)+"."+key,config.getString("it."+key,key));}
 private Component msg(Player p,String key){return text(raw(p,key));}
 private void send(Player p,String op,String id){
   try(var buffer=new ByteArrayOutputStream();var out=new DataOutputStream(buffer)){
     out.writeUTF(op);out.writeUTF(id);p.sendPluginMessage(this,CHANNEL,buffer.toByteArray());
   }catch(IOException ex){throw new UncheckedIOException(ex);}
 }
 private void poll(Player p){
   long now=System.currentTimeMillis();if(now-polled<5000)return;polled=now;
   if(link!=null)link.refresh(p);
   for(String id:modes.keySet())send(p,"PlayerCount",id);
 }
 private String count(String id){
   String signed=link==null?null:link.status(id);if(signed!=null&&!signed.equals("?"))return signed;
   var c=counts.get(id);return c==null||System.currentTimeMillis()-c.time>16000?null:""+c.n;
 }
 private static ItemStack item(Material icon,Component title,List<Component> lore,boolean glow){
   var stack=new ItemStack(icon);
   stack.editMeta(m->{m.displayName(title);m.lore(lore);m.addItemFlags(ItemFlag.values());m.setEnchantmentGlintOverride(glow);});
   return stack;
 }
 private Component state(Player p,Mode m){
   if(m.maintenance)return msg(p,"maintenance");
   String rawCount=count(m.id);
   if("-".equals(rawCount))return msg(p,"offline");
   String n=MenuRules.online(rawCount);
   if(n==null)return msg(p,"unknown");
   return text(MenuRules.format(m.cfg.getString("online",raw(p,"online")),n));
 }
 private String get(Player p,NamespacedKey key){return p.getPersistentDataContainer().getOrDefault(key,PersistentDataType.STRING,"");}
 private void draw(Player p,Menu menu){
   String previous=link==null?null:link.previous(p.getUniqueId());
   if(previous!=null&&modes.containsKey(previous)&&!previous.equals(get(p,last)))p.getPersistentDataContainer().set(last,PersistentDataType.STRING,previous);
   var fav=Arrays.asList(get(p,favorites).split(","));
   boolean en=language(p).equals("en");
   for(Mode m:modes.values()){
     var lore=new ArrayList<Component>();
     String key=en&&m.cfg.contains("lore-en")?"lore-en":"lore";
     var lines=m.cfg.contains(key)?m.cfg.getStringList(key):List.of("{status}","{badges}","","{action}");
     boolean liked=fav.contains(m.id);
     for(String line:lines)switch(line){
       case "{status}"->lore.add(state(p,m));
       case "{badges}"->{if(liked)lore.add(msg(p,"favorite"));if(get(p,last).equals(m.id))lore.add(msg(p,"previous"));}
       case "{action}"->{if(!m.maintenance||menu.editing)lore.add(msg(p,menu.editing?"toggle":"hint"));}
       default->lore.add(text(line));
     }
     if(!lines.contains("{status}"))lore.add(state(p,m));
     String title=en?m.cfg.getString("title-en",m.title):m.title;
     var stack=item(m.maintenance?Material.BARRIER:m.icon,text(title),lore,liked||m.cfg.getBoolean("glow"));
     if(!stack.equals(menu.inv.getItem(m.slot)))menu.inv.setItem(m.slot,stack);
   }
   var control=item(starIcon,msg(p,menu.editing?"play":"edit"),List.of(),menu.editing);
   if(!control.equals(menu.inv.getItem(star)))menu.inv.setItem(star,control);
 }
 private void reload(CommandSender sender){
   if(!sender.hasPermission("venyx.selector.reload")){sender.sendMessage("Permesso mancante.");return;}
   if(loading)return;loading=true;
   var path=new File(getDataFolder(),"config.yml").toPath();
   Bukkit.getScheduler().runTaskAsynchronously(this,()->{
     var next=new YamlConfiguration();String problem=null;
     try{next.loadFromString(Files.readString(path));}catch(Exception e){problem=e.getMessage()==null?"YAML":e.getMessage();}
     String error=problem;
     if(isEnabled())Bukkit.getScheduler().runTask(this,()->{
       try{
         if(error!=null)throw new IllegalArgumentException(error);
         install(next);sender.sendMessage("VenyxServerSelector aggiornato.");
       }catch(Exception e){sender.sendMessage("Configurazione rifiutata: "+e.getMessage());}
       finally{loading=false;}
     });
   });
 }
 public boolean onCommand(CommandSender source,Command command,String label,String[] args){
   if(args.length==1&&args[0].equalsIgnoreCase("reload")){reload(source);return true;}
   if(source instanceof Player p){
     if(!allow(p,"open")){p.sendMessage(msg(p,"error"));return true;}
     poll(p);Menu menu=new Menu(p);draw(p,menu);p.openInventory(menu.inv);
   }return true;
 }
 @EventHandler public void drag(InventoryDragEvent e){if(e.getView().getTopInventory().getHolder() instanceof Menu)e.setCancelled(true);}
 @EventHandler public void click(InventoryClickEvent e){
   if(!(e.getView().getTopInventory().getHolder() instanceof Menu menu))return;
   e.setCancelled(true);if(!(e.getWhoClicked() instanceof Player p)||!allow(p,"open"))return;
   int slot=e.getRawSlot();
   if(slot==star&&allow(p,"favorite")){menu.editing=!menu.editing;draw(p,menu);return;}
   for(Mode m:modes.values())if(m.slot==slot){
     if(menu.editing&&allow(p,"favorite")){
       p.getPersistentDataContainer().set(favorites,PersistentDataType.STRING,MenuRules.toggle(get(p,favorites),m.id));draw(p,menu);return;
     }
     long now=System.currentTimeMillis();Long prev=cooldown.put(p.getUniqueId(),now);
     if(prev!=null&&now-prev<1200)return;
     if(menu.editing||!allow(p,"connect")||!MenuRules.available(m.maintenance,count(m.id))){p.sendMessage(msg(p,"error"));return;}
     Bukkit.getScheduler().runTask(this,()->{
       if(!p.isOnline()||p.getOpenInventory().getTopInventory()!=menu.inv)return;
       p.closeInventory();
       if(link!=null&&!link.solo(p)){
         if(!link.transfer(p,m.id))p.sendMessage(msg(p,"error"));
       }else{
         if(link==null)p.getPersistentDataContainer().set(last,PersistentDataType.STRING,m.id);
         send(p,"Connect",m.id);
       }
     });return;
   }
 }
 @EventHandler public void quit(PlayerQuitEvent e){cooldown.remove(e.getPlayer().getUniqueId());}
}
