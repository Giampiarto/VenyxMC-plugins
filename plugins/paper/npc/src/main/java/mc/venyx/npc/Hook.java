package mc.venyx.npc;
import mc.venyx.bridge.Bridge;
import org.bukkit.entity.Player;
final class Hook implements Main.Party {
 final Bridge b;
 Hook(org.bukkit.plugin.Plugin p){b=(Bridge)p;}
 public void refresh(Player p){b.refresh(p);}
 public String status(String id){return b.status(id);}
 public boolean solo(Player p){return b.ready(p.getUniqueId())&&b.members(p.getUniqueId()).isEmpty();}
 public boolean transfer(Player p,String server){return b.transfer(p,server);}
}
