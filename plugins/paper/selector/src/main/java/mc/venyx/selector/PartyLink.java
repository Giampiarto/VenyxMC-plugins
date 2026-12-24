package mc.venyx.selector;
import org.bukkit.entity.Player;
import mc.venyx.bridge.Bridge;
import java.util.UUID;
final class PartyLink implements Selector.Link {
 private final Bridge bridge;
 PartyLink(org.bukkit.plugin.Plugin plugin){bridge=(Bridge)plugin;}
 public String status(String id){return bridge.status(id);}
 public String previous(UUID id){return bridge.previous(id);}
 public void refresh(Player p){bridge.refresh(p);}
 public boolean solo(Player p){return bridge.ready(p.getUniqueId())&&bridge.members(p.getUniqueId()).isEmpty();}
 public boolean transfer(Player p,String id){return bridge.transfer(p,id);}
}
