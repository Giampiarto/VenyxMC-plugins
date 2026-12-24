package mc.venyx.game;
import java.util.*;
import java.util.function.BiFunction;
import org.bukkit.OfflinePlayer;
final class Expansion extends me.clip.placeholderapi.expansion.PlaceholderExpansion {
 final Game plugin;final String id;final BiFunction<UUID,String,String> fn;
 Expansion(Game plugin,String id,BiFunction<UUID,String,String> fn){this.plugin=plugin;this.id=id;this.fn=fn;}
 public String getIdentifier(){return id;}
 public String getAuthor(){return "Venyx";}
 public String getVersion(){return "1.0.0";}
 public boolean persist(){return true;}
 public String onRequest(OfflinePlayer p,String key){return p==null||!plugin.isEnabled()?"":fn.apply(p.getUniqueId(),key);}
}
