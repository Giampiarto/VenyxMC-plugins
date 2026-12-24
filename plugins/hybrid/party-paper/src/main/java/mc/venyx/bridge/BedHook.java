package mc.venyx.bridge;
import com.andrei1058.bedwars.api.BedWars;
import com.andrei1058.bedwars.api.party.Party;
import java.util.*;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

// The proxy owns mutations. BedWars reads the online roster for its TeamAssigner.
final class BedHook implements Party {
 final Bridge bridge;
 BedHook(Bridge b){bridge=b;}
 static Runnable install(Bridge bridge){
   var api=Objects.requireNonNull(Bukkit.getServicesManager().load(BedWars.class),"BedWars API");
   Party original=api.getPartyUtil();var hook=new BedHook(bridge);
   api.setPartyAdapter(hook);
   bridge.getLogger().info("Adapter BedWars1058 attivo");
   return ()->{if(api.getPartyUtil()==hook&&original!=null)api.setPartyAdapter(original);};
 }
 public boolean hasParty(Player p){return !bridge.members(p.getUniqueId()).isEmpty();}
 public int partySize(Player p){return getMembers(p).size();}
 public boolean isOwner(Player p){return p.equals(getOwner(p));}
 public Player getOwner(Player p){var list=bridge.members(p.getUniqueId());return list.isEmpty()?null:Bukkit.getPlayer(list.getFirst());}
 public List<Player> getMembers(Player p){
   var players=new ArrayList<Player>();
   for(UUID id:bridge.members(p.getUniqueId())){var member=Bukkit.getPlayer(id);if(member!=null)players.add(member);}
   return players;
 }
 public boolean isMember(Player a,Player b){return bridge.members(a.getUniqueId()).contains(b.getUniqueId());}
 public boolean isInternal(){return false;}
 public void createParty(Player p,Player... others){}
 public void addMember(Player p,Player other){}
 public void removeFromParty(Player p){}
 public void disband(Player p){}
 public void removePlayer(Player a,Player b){}
 public void promote(Player a,Player b){}
}
