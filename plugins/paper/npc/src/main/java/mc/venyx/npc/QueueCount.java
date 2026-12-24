package mc.venyx.npc;
import me.clip.placeholderapi.PlaceholderAPI;
import org.bukkit.entity.Player;
final class QueueCount {
 static String read(Player p,String queue){
   return PlaceholderAPI.setPlaceholders(p,"%bw1058_group_count_"+queue+"%");
 }
}
