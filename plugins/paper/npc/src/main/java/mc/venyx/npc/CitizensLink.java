package mc.venyx.npc;
import net.citizensnpcs.api.CitizensAPI;
import net.citizensnpcs.api.event.NPCRightClickEvent;
import org.bukkit.*;
import org.bukkit.event.*;
final class CitizensLink implements Listener,Main.Source {
 final Main plugin;
 CitizensLink(Main p){plugin=p;Bukkit.getPluginManager().registerEvents(this,p);}
 public Location location(int id){
   var npc=CitizensAPI.getNPCRegistry().getById(id);
   return npc!=null&&npc.isSpawned()&&npc.getEntity()!=null?npc.getEntity().getLocation():null;
 }
 @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true) public void click(NPCRightClickEvent e){
   int id=e.getNPC().getId();
   if(plugin.getConfig().getBoolean("handle-clicks")&&plugin.has(id)){
     e.setCancelled(true);plugin.activate(e.getClicker(),id);
   }
 }
}
