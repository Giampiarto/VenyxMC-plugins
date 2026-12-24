package mc.venyx.achievementspaper;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import java.util.function.IntConsumer;
final class LevelReader {
 static void read(Main owner,Plugin plugin,Player p,IntConsumer callback){
   var levels=(mc.venyx.levelspaper.Main)plugin;
   owner.deliver(p,levels.profile(p.getUniqueId()),m->callback.accept(levels.level(m.getOrDefault("xp",0L))));
 }
}
