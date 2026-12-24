package mc.venyx.bridge;
import mc.venyx.wire.Wire;
import java.util.*;
import org.bukkit.*;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.player.*;

public final class Bridge extends JavaPlugin implements Listener {
 private final Map<UUID,List<UUID>> teams=new HashMap<>();
 private final Map<UUID,String> last=new HashMap<>();
 private final Map<String,String> status=new HashMap<>();
 private long updated;
 public String previous(UUID id){return last.get(id);}
 public String status(String id){return System.currentTimeMillis()-updated<25000?status.get(id):null;}
 private Wire wire; private Runnable restore;
 public void onEnable(){
   saveDefaultConfig();wire=new Wire(System.getenv("VENYX_PARTY_KEY"));
   var messenger=Bukkit.getMessenger();
   messenger.registerOutgoingPluginChannel(this,Wire.CHANNEL);
   messenger.registerIncomingPluginChannel(this,Wire.CHANNEL,(channel,p,data)->{
     var u=p.getUniqueId();String body=wire.read(data,"sync",u);
     if(body==null)return;
     String[] parts=body.split(";",-1);if(parts.length!=3)return;
     if(!parts[1].isEmpty())last.put(u,parts[1]);
     status.clear();
     for(String pair:parts[2].split(",")){
       var item=pair.split("=",2);if(item.length==2)status.put(item[0],item[1]);
     }
     updated=System.currentTimeMillis();body=parts[0];
     if(body.isEmpty()){teams.put(u,List.of());return;}
     var list=Arrays.stream(body.split(",")).map(UUID::fromString).toList();
     if(list.size()<=64&&list.contains(u))teams.put(u,list);
   });
   Bukkit.getPluginManager().registerEvents(this,this);
   if(getConfig().getBoolean("bedwars")&&Bukkit.getPluginManager().isPluginEnabled("BedWars1058"))
     restore=BedHook.install(this);
   for(Player p:Bukkit.getOnlinePlayers())refresh(p);
 }
 public void onDisable(){if(restore!=null)restore.run();teams.clear();}
 public void refresh(Player p){if(p.isOnline())p.sendPluginMessage(this,Wire.CHANNEL,wire.sign("refresh",p.getUniqueId(),""));}
 @EventHandler public void join(PlayerJoinEvent e){
   Bukkit.getScheduler().runTaskLater(this,()->refresh(e.getPlayer()),10);
 }
 @EventHandler public void quit(PlayerQuitEvent e){teams.remove(e.getPlayer().getUniqueId());last.remove(e.getPlayer().getUniqueId());}
 public List<UUID> members(UUID player){return teams.getOrDefault(player,List.of());}
 public boolean ready(UUID player){return teams.containsKey(player);}
 public boolean transfer(Player p,String server){
   if(!ready(p.getUniqueId())){refresh(p);return false;}
   var ids=members(p.getUniqueId());
   if(ids.isEmpty()||!ids.getFirst().equals(p.getUniqueId()))return false;
   p.sendPluginMessage(this,Wire.CHANNEL,wire.sign("go",p.getUniqueId(),server));return true;
 }
}
