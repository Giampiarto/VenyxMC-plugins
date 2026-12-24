package mc.venyx.pvpquests;
import org.bukkit.event.*;
import com.andrei1058.bedwars.api.events.gameplay.GameEndEvent;
import com.andrei1058.bedwars.api.events.player.*;
final class Bed implements Listener {
    final Main owner;
    Bed(Main m){owner=m;}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void kill(PlayerKillEvent e){owner.kill(e.getKiller(),e.getVictim(),e.getCause().isFinalKill());}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void bed(PlayerBedBreakEvent e){
        String u=Base.uid(e.getPlayer());
        owner.work(()->owner.count(u,"bed"));
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void end(GameEndEvent e){
        var ids=new java.util.HashSet<>(e.getWinners());ids.addAll(e.getLosers());
        for(var id:ids)owner.match(id,e.getWinners().contains(id));
    }
}
