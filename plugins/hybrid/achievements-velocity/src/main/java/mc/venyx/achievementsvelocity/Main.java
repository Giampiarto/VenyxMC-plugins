package mc.venyx.achievementsvelocity;
import mc.venyx.storage.Store;
import mc.venyx.proxy.Settings;
import com.google.inject.Inject;
import com.velocitypowered.api.proxy.*;
import com.velocitypowered.api.command.SimpleCommand;
import com.velocitypowered.api.plugin.annotation.DataDirectory;
import com.velocitypowered.api.event.*;
import com.velocitypowered.api.event.proxy.*;
import java.util.*;
import java.util.concurrent.*;
import java.nio.file.Path;

public final class Main implements SimpleCommand {
 private final ProxyServer proxy;private final Path dir;private Settings config;private Store db;
 private final Map<UUID,Long> requests=new ConcurrentHashMap<>();
 @Inject public Main(ProxyServer p,@DataDirectory Path d){proxy=p;dir=d;}
 @Subscribe public void init(ProxyInitializeEvent e)throws Exception{
   config=new Settings(dir,Main.class);db=new Store("ACHIEVEMENTS");
   var cm=proxy.getCommandManager();cm.register(cm.metaBuilder("obiettivi").plugin(this).build(),this);
 }
 @Subscribe public void stop(ProxyShutdownEvent e){if(db!=null)db.close();}
 @Subscribe public void quit(com.velocitypowered.api.event.connection.DisconnectEvent e){requests.remove(e.getPlayer().getUniqueId());}
 public CompletableFuture<Map<String,Long>> profile(UUID owner){return db.profile(owner);}
 public CompletableFuture<List<String>> leaderboard(){return db.top("completed");}
 public void execute(Invocation inv){
   if(!(inv.source() instanceof Player p))return;
   boolean top=inv.arguments().length==1&&inv.arguments()[0].equalsIgnoreCase("top");
   if(!config.allowed(p,top?"top":"view")){config.send(p,"error","");return;}
   long now=System.currentTimeMillis();Long prev=requests.put(p.getUniqueId(),now);if(prev!=null&&now-prev<1200)return;
   CompletableFuture<String> result=top?leaderboard().thenApply(l->String.join(" • ",l)):profile(p.getUniqueId()).thenApply(map->""+map.getOrDefault("completed",0L)+" ✓");
   result.whenComplete((v,err)->{if(p.isActive())config.send(p,err==null?"result":"error",err==null?v:"");});
 }
}
