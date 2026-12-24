package mc.venyx.tutorial;
import org.bukkit.event.*;
import net.citizensnpcs.api.event.NPCRightClickEvent;
final class Talk implements Listener {
 private final Main owner;
 Talk(Main owner){this.owner=owner;}
 @EventHandler(priority=EventPriority.LOWEST) public void talk(NPCRightClickEvent e){
   if(owner.at(e.getClicker(),"npc",e.getNPC().getId()))e.setCancelled(true);
 }
}
