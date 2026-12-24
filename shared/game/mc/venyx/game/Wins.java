package mc.venyx.game;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import java.util.function.Consumer;
import com.andrei1058.bedwars.api.events.gameplay.GameEndEvent;
final class Wins implements Listener {
 final Consumer<Player> action;
 Wins(Consumer<Player> fn){action=fn;}
 @EventHandler public void end(GameEndEvent e){for(var id:e.getWinners()){var p=Bukkit.getPlayer(id);if(p!=null)action.accept(p);}}
}
