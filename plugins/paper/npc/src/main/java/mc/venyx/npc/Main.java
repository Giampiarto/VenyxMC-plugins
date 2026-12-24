package mc.venyx.npc;
import mc.venyx.game.Game;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.command.*;
import java.util.*;
import java.io.*;
import java.nio.file.*;
import net.kyori.adventure.text.minimessage.MiniMessage;

public final class Main extends Game {
 interface Party {void refresh(Player p);String status(String id);boolean solo(Player p);boolean transfer(Player p,String id);}
 interface Source {Location location(int id);default void close(){}}
 private Party party;
 private Source source;
 private final Map<Integer,Route> routes=new LinkedHashMap<>();
 private final Map<Integer,TextDisplay> labels=new HashMap<>();
 private final Map<String,Integer> counts=new HashMap<>();
 private static final String CHANNEL="BungeeCord";
 private boolean own,saving;
 public void onEnable(){
   start();
   var plugin=Bukkit.getPluginManager().getPlugin("VenyxParty");
   if(plugin!=null&&plugin.isEnabled())party=new Hook(plugin);
   var cfg=getConfig().getConfigurationSection("routes");
   for(String id:cfg.getKeys(false)){
     var r=cfg.getConfigurationSection(id);
     routes.put(Integer.parseInt(id),new Route(r.getString("server",""),r.getString("queue",""),r.getString("title",""),r.getBoolean("maintenance")));
   }
   own=getConfig().getString("engine","citizens").equalsIgnoreCase("venyx");
   var pm=Bukkit.getPluginManager();
   if(own){
     if(pm.isPluginEnabled("Citizens"))throw new IllegalStateException("Rimuovere Citizens dalla copia di prova per evitare duplicati");
     if(!pm.isPluginEnabled("packetevents"))throw new IllegalStateException("Venyx richiede PacketEvents");
     source=new Actors(this,routes);
   }else{
     if(!pm.isPluginEnabled("Citizens"))throw new IllegalStateException("Attivare Citizens o configurare engine: venyx");
     source=new CitizensLink(this);
   }
   Bukkit.getMessenger().registerOutgoingPluginChannel(this,CHANNEL);
   Bukkit.getMessenger().registerIncomingPluginChannel(this,CHANNEL,(ch,p,data)->{
     try(var in=new DataInputStream(new ByteArrayInputStream(data))){
       if(!in.readUTF().equals("PlayerCount"))return;
       String server=in.readUTF();int n=in.readInt();
       if(n>=0&&routes.values().stream().anyMatch(r->r.server().equals(server)))counts.put(server,n);
     }catch(IOException ignored){}
   });
   Bukkit.getScheduler().runTaskTimer(this,this::poll,20,200);
   Bukkit.getScheduler().runTaskTimer(this,()->routes.forEach(this::render),40,40);
 }
 public void onDisable(){labels.values().forEach(Entity::remove);if(source!=null)source.close();}
 boolean has(int id){return routes.containsKey(id);}
 void send(Player p,String op,String id){
   try(var buffer=new ByteArrayOutputStream();var out=new DataOutputStream(buffer)){
     out.writeUTF(op);out.writeUTF(id);p.sendPluginMessage(this,CHANNEL,buffer.toByteArray());
   }catch(IOException ex){throw new UncheckedIOException(ex);}
 }
 void poll(){
   Bukkit.getOnlinePlayers().stream().findFirst().ifPresent(p->{
     if(party!=null)party.refresh(p);
     for(Route r:routes.values())if(!r.server().isEmpty())send(p,"PlayerCount",r.server());
   });
 }
 public String status(String server){
   String signed=party==null?null:party.status(server);
   if(signed!=null)return signed;
   return counts.containsKey(server)?counts.get(server)+" online":"?";
 }
 void render(int id,Route r){
   var pos=source.location(id);var d=labels.get(id);
   if(pos==null||!pos.isWorldLoaded()||!pos.getWorld().isChunkLoaded(pos.getBlockX()>>4,pos.getBlockZ()>>4)){
     if(d!=null){d.remove();labels.remove(id);}return;
   }
   var l=pos.clone().add(0,getConfig().getDouble("height",2.65),0);
   if(d==null||!d.isValid()||d.getWorld()!=l.getWorld()){
     if(d!=null)d.remove();
     d=l.getWorld().spawn(l,TextDisplay.class,x->{x.setPersistent(false);x.setBillboard(Display.Billboard.CENTER);x.setViewRange(0.7f);x.setShadowed(true);x.setBackgroundColor(Color.fromARGB(0));});
     labels.put(id,d);
   }else if(d.getLocation().distanceSquared(l)>0.01)d.teleport(l);
   String format=getConfig().getString("routes."+id+".format",getConfig().getString("format",Label.DEFAULT));
   String value=status(r.server());
   if(!r.queue().isEmpty())value=Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")?
     Bukkit.getOnlinePlayers().stream().findFirst().map(p->QueueCount.read(p,r.queue())).orElse("?"):"?";
   String line=Label.format(format,value,getConfig().getString("unknown","<gray>…"),getConfig().getString("offline","<red>Offline"));
   if(r.maintenance())line=Label.format(format,"0","","");
   var text=MiniMessage.miniMessage().deserialize(line);
   if(!text.equals(d.text()))d.text(text);
 }
 void activate(Player p,int id){
   Route r=routes.get(id);if(r==null||!ready(p))return;
   if(!allowed(p,"use")||r.maintenance()||"-".equals(status(r.server()))){say(p,"error","");return;}
   if(!r.queue().isEmpty()){p.performCommand("venyxjoin "+r.queue());return;}
   if(party!=null&&!party.solo(p)){if(!party.transfer(p,r.server()))say(p,"error","");}
   else send(p,"Connect",r.server());
 }
 public boolean onCommand(CommandSender sender,Command cmd,String label,String[] args){
   if(!(sender instanceof Player p)||!p.hasPermission("venyx.npc.admin"))return true;
   if(args.length==1&&args[0].equals("list")){p.sendMessage(routes.toString());return true;}
   if(args.length==1&&args[0].equals("reload")&&!saving){
     reloadConfig();routes.forEach(this::render);p.sendMessage("Formato ricaricato.");return true;
   }
   if(!own||saving||args.length<2||!args[1].matches("[0-9]{1,5}")){
     p.sendMessage("/vnpc list | reload | create ID server skin | move ID | skin ID nome | remove ID");return true;
   }
   String path="routes."+args[1];boolean exists=getConfig().contains(path);
   switch(args[0]){
     case "create":
       if(exists||args.length!=4||!args[2].matches("[a-z0-9_-]{1,48}")||!args[3].matches("[a-zA-Z0-9_]{1,16}"))return true;
       getConfig().set(path+".server",args[2]);getConfig().set(path+".skin",args[3]);getConfig().set(path+".title",args[2]);
       getConfig().set(path+".position",p.getLocation());break;
     case "move":if(!exists)return true;getConfig().set(path+".position",p.getLocation());break;
     case "skin":if(!exists||args.length!=3||!args[2].matches("[a-zA-Z0-9_]{1,16}"))return true;getConfig().set(path+".skin",args[2]);break;
     case "remove":if(!exists)return true;getConfig().set(path,null);break;
     default:return true;
   }
   String data=getConfig().saveToString();Path dir=getDataFolder().toPath();saving=true;
   getLogger().info(p.getUniqueId()+" "+args[0]+" "+path);
   Bukkit.getScheduler().runTaskAsynchronously(this,()->{
     boolean success=false;
     try{Path tmp=Files.createTempFile(dir,"npc",".tmp");Files.writeString(tmp,data);Files.move(tmp,dir.resolve("config.yml"),StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);success=true;}
     catch(IOException ex){getLogger().warning("Errore di salvataggio NPC");}
     String msg=success?"Salvato. Riavvia per applicare.":"Errore di salvataggio";
     if(isEnabled())Bukkit.getScheduler().runTask(this,()->{saving=false;if(p.isOnline())p.sendMessage(msg);});
   });return true;
 }
}

