package mc.venyx.friends;
import com.google.inject.Inject;
import com.velocitypowered.api.plugin.annotation.DataDirectory;
import com.velocitypowered.api.proxy.*;
import com.velocitypowered.api.command.SimpleCommand;
import com.velocitypowered.api.event.*;
import com.velocitypowered.api.event.proxy.*;
import com.velocitypowered.api.event.connection.DisconnectEvent;
import com.velocitypowered.api.event.player.ServerConnectedEvent;
import com.zaxxer.hikari.*;
import mc.venyx.proxy.Settings;
import java.util.*;
import java.util.concurrent.*;
import java.nio.file.Path;
import org.slf4j.Logger;

public final class Friends implements SimpleCommand {
 private final ProxyServer proxy;
 private final Path dir;
 private final Logger log;
 private final ThreadPoolExecutor worker=new ThreadPoolExecutor(1,1,0,TimeUnit.SECONDS,new ArrayBlockingQueue<>(512));
 private final Map<UUID,Long> cooldown=new ConcurrentHashMap<>();
 private Settings cfg;
 private volatile HikariDataSource pool;
 @Inject public Friends(ProxyServer p,@DataDirectory Path d,Logger l){proxy=p;dir=d;log=l;}
 @Subscribe public void init(ProxyInitializeEvent event)throws Exception{
   cfg=new Settings(dir,Friends.class);
   var h=new HikariConfig();
   String url=System.getenv("VENYX_FRIENDS_URL");
   if(url==null||!url.startsWith("jdbc:mariadb://")||System.getenv("VENYX_FRIENDS_USER")==null||System.getenv("VENYX_FRIENDS_PASSWORD")==null){
     log.error("Friends disattivato. Configurare VENYX_FRIENDS_URL, VENYX_FRIENDS_USER e VENYX_FRIENDS_PASSWORD.");return;
   }
   h.setJdbcUrl(url);h.setUsername(System.getenv("VENYX_FRIENDS_USER"));h.setPassword(System.getenv("VENYX_FRIENDS_PASSWORD"));
   h.setDriverClassName("org.mariadb.jdbc.Driver");h.setMaximumPoolSize(2);h.setConnectionTimeout(4000);
   h.addDataSourceProperty("connectTimeout","3000");h.addDataSourceProperty("socketTimeout","5000");
   worker.execute(()->{
     try{var data=new HikariDataSource(h);
       try(var c=data.getConnection()){new Store(c).migrate();}catch(Exception e){data.close();throw e;}
       pool=data;log.info("Friends pronto");
       for(var p:proxy.getAllPlayers())if(p.getCurrentServer().isPresent())login(p);
     }catch(Exception e){log.error("Inizializzazione Friends fallita: {}",e.getClass().getSimpleName());}
   });
   var cm=proxy.getCommandManager();
   cm.register(cm.metaBuilder("amici").aliases("friends").plugin(this).build(),this);
 }
 @Subscribe public void stop(ProxyShutdownEvent e)throws InterruptedException{
   worker.shutdown();worker.awaitTermination(6,TimeUnit.SECONDS);if(pool!=null)pool.close();
 }
 interface Work<T>{T run(Store s)throws Exception;}
 private <T> CompletableFuture<T> db(Work<T> op){
   try{return CompletableFuture.supplyAsync(()->{
     if(pool==null)throw new IllegalStateException();
     try(var c=pool.getConnection()){
       c.setAutoCommit(false);
       try{T result=op.run(new Store(c));c.commit();return result;}
       catch(Exception e){c.rollback();throw e;}
     }catch(Exception e){log.warn("Friends: {}",e.getClass().getSimpleName());throw new CompletionException(e);}
   },worker);}catch(RejectedExecutionException e){return CompletableFuture.failedFuture(e);}
 }
 public record Friend(UUID uuid,String name,Optional<String> server){}
 // Trusted callers must first authenticate the owner of the list.
 public CompletableFuture<List<Friend>> friendsOf(UUID owner){
   return db(s->s.list(owner.toString(),"F").stream().map(x->{
     var u=UUID.fromString(x.id());
     return new Friend(u,x.name(),x.active(2)?proxy.getPlayer(u).flatMap(Player::getCurrentServer).map(c->c.getServerInfo().getName()):Optional.empty());
   }).toList());
 }
 @Subscribe public void connected(ServerConnectedEvent e){if(e.getPreviousServer().isEmpty())login(e.getPlayer());}
 void login(Player p){
   String id=p.getUniqueId().toString();
   db(s->{s.seen(id,p.getUsername());s.update("DELETE FROM vf_edges WHERE kind='R' AND expiry<=?",System.currentTimeMillis());
     return s.profile(id).active(2)?s.list(id,"F"):List.<Store.Profile>of();
   }).thenAccept(list->{for(var x:list)if(x.active(8))proxy.getPlayer(UUID.fromString(x.id())).ifPresent(t->cfg.send(t,"online",p.getUsername()));});
 }
 @Subscribe public void quit(DisconnectEvent e){cooldown.remove(e.getPlayer().getUniqueId());}
 public void execute(Invocation inv){
   if(!(inv.source() instanceof Player p))return;
   String[] args=inv.arguments();String op=args.length==0?"help":args[0].toLowerCase(Locale.ROOT);
   if(!Set.of("list","requests","privacy","join","block","unblock","add","accept","deny","remove").contains(op)){cfg.send(p,"help","");return;}
   if(!cfg.allowed(p,op)){cfg.send(p,"error","");return;}
   UUID u=p.getUniqueId();String a=u.toString();
   long now=System.currentTimeMillis();Long prev=cooldown.put(u,now);
   if(prev!=null&&now-prev<cfg.limit("cooldown-ms",60000)){cfg.send(p,"slow","");return;}
   CompletableFuture<?> result;
   if(op.equals("list"))result=friendsOf(u).thenAccept(l->cfg.send(p,"list",String.join(", ",l.stream().map(x->x.name()+" ("+x.server().orElse(cfg.get(cfg.lang(p)+"-hidden"))+")").toList())));
   else if(op.equals("requests"))result=db(s->s.list(a,"R")).thenAccept(l->cfg.send(p,"list",String.join(", ",l.stream().map(Store.Profile::name).toList())));
   else if(args.length!=2||args[1].length()>64){cfg.send(p,"help","");return;}
   else if(op.equals("privacy")){
     if(!Store.FLAGS.containsKey(args[1])){cfg.send(p,"help","");return;}
     result=db(s->s.toggle(a,args[1])).thenAccept(v->cfg.send(p,"ok",args[1]+(v?" ON":" OFF")));
   }else{
     result=db(s->{
       String b=s.resolve(args[1]);
       return s.change(op,a,b,cfg.limit("max-friends",500),TimeUnit.HOURS.toMillis(cfg.limit("request-hours",720)))?UUID.fromString(b):null;
     }).thenAccept(b->{
       if(b==null){cfg.send(p,"error","");return;}
       if(op.equals("join")){
         var dest=proxy.getPlayer(b).flatMap(Player::getCurrentServer).filter(c->cfg.targets().contains(c.getServerInfo().getName()));
         if(dest.isEmpty()||!p.isActive()){cfg.send(p,"error","");return;}
         p.createConnectionRequest(dest.get().getServer()).connectWithIndication();return;
       }
       if(op.equals("add"))proxy.getPlayer(b).ifPresent(t->cfg.send(t,"new",p.getUsername()));
       cfg.send(p,"ok","");
     });
   }
   result.exceptionally(err->{cfg.send(p,"error","");return null;});
 }
}
