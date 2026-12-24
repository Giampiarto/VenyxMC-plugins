package mc.venyx.game;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.event.*;
import org.bukkit.event.player.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.*;
import net.kyori.adventure.text.*;
import net.kyori.adventure.text.minimessage.MiniMessage;

public abstract class Game extends JavaPlugin implements Listener {
 private final Map<UUID,Long> clicks=new HashMap<>();
 public void start(){
   saveDefaultConfig();getServer().getPluginManager().registerEvents(this,this);
 }
 public boolean allowed(Player p,String action){return p.hasPermission(getConfig().getString("permission")+"."+action);}
 public boolean ready(Player p){Long t=clicks.put(p.getUniqueId(),System.currentTimeMillis());return t==null||System.currentTimeMillis()-t>=600;}
 public boolean en(Player p){return p.locale().getLanguage().equals("en");}
 public Component message(Player p,String key){return MiniMessage.miniMessage().deserialize(getConfig().getString((en(p)?"en.":"it.")+key,key));}
 public void say(Player p,String key,Object suffix){p.sendMessage(message(p,key).append(Component.text(String.valueOf(suffix))));}
 public <T> void deliver(Player p,CompletableFuture<T> data,Consumer<T> action){
   data.whenComplete((result,err)->{
     if(isEnabled())Bukkit.getScheduler().runTask(this,()->{
       if(!p.isOnline())return;
       if(err==null)action.accept(result);else say(p,"error","");
     });
   });
 }
 @EventHandler public void cleanup(PlayerQuitEvent e){clicks.remove(e.getPlayer().getUniqueId());}
 public void win(Consumer<Player> callback){if(Bukkit.getPluginManager().isPluginEnabled("BedWars1058"))Bukkit.getPluginManager().registerEvents(new Wins(callback),this);}
 public void placeholders(String key,BiFunction<UUID,String,String> fn){
   if(Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI"))new Expansion(this,key,fn).register();
 }
}
