package mc.venyx.storage;
import java.sql.*;
import java.util.*;
import java.util.concurrent.*;
import com.zaxxer.hikari.*;
import static java.nio.charset.StandardCharsets.UTF_8;

public final class Store implements AutoCloseable {
 private final ThreadPoolExecutor queue=new ThreadPoolExecutor(1,1,30,TimeUnit.SECONDS,new ArrayBlockingQueue<>(512));
 private final CompletableFuture<HikariDataSource> pool;
 private final boolean deferred;
 private boolean migrated;
 public Store(String module){this(module,false);}
 public Store(String module,boolean deferred){
   this.deferred=deferred;
   String prefix="VENYX_"+module+"_";
   String url=System.getenv(prefix+"URL"),user=System.getenv(prefix+"USER"),pass=System.getenv(prefix+"PASSWORD");
   if(url==null||!url.startsWith("jdbc:mariadb://")||user==null||pass==null)throw new IllegalArgumentException(prefix+"URL / USER / PASSWORD");
   pool=CompletableFuture.supplyAsync(()->{
     HikariConfig cfg=new HikariConfig();cfg.setJdbcUrl(url);cfg.setUsername(user);cfg.setPassword(pass);
     cfg.setDriverClassName("org.mariadb.jdbc.Driver");cfg.setMaximumPoolSize(2);cfg.setConnectionTimeout(4000);
     cfg.addDataSourceProperty("connectTimeout","3000");cfg.addDataSourceProperty("socketTimeout","5000");
     if(deferred){
       // The worker serializes all operations. Open only on demand and retry migration before use.
       cfg.setMaximumPoolSize(1);cfg.setMinimumIdle(0);cfg.setIdleTimeout(60000);
       cfg.setInitializationFailTimeout(-1);
       return new HikariDataSource(cfg);
     }
     var ds=new HikariDataSource(cfg);
     try(var c=ds.getConnection()){migrate(c);return ds;}catch(Exception e){ds.close();throw new CompletionException(e);}
   },queue);
   pool.whenComplete((v,e)->System.getLogger(module).log(e==null?System.Logger.Level.INFO:System.Logger.Level.ERROR,module+(e==null?(deferred?" pool pronto, schema alla prima connessione":" schema V1 pronto"):" DB non disponibile, controllare configurazione e riavviare")));
 }
 public static void migrate(Connection c)throws Exception{
   try(var src=Store.class.getResourceAsStream("/V1.sql");var st=c.createStatement()){
     for(String q:new String(src.readAllBytes(),UTF_8).split(";"))if(!q.isBlank())st.execute(q);
   }
 }
 public interface Query<T>{T run(Connection c)throws Exception;}
 public <T> CompletableFuture<T> submit(Query<T> query){
   try{return CompletableFuture.supplyAsync(()->{
     try(var c=pool.join().getConnection()){
       if(deferred&&!migrated){
         migrate(c);migrated=true;
         System.getLogger("VenyxCosmetics").log(System.Logger.Level.INFO,"COSMETICS schema V1 pronto");
       }
       c.setAutoCommit(false);
       try{T v=query.run(c);c.commit();return v;}catch(Exception e){c.rollback();throw e;}
     }catch(Exception e){throw new CompletionException(e);}
   },queue);}catch(RejectedExecutionException e){return CompletableFuture.failedFuture(e);}
 }
 public static Map<String,Long> read(Connection c,UUID id)throws SQLException{
   Map<String,Long> map=new HashMap<>();
   try(var q=c.prepareStatement("SELECT metric,points FROM vx_state WHERE owner=?")){
     q.setString(1,id.toString());try(var r=q.executeQuery()){while(r.next())map.put(r.getString(1),r.getLong(2));}
   }return Map.copyOf(map);
 }
 public static int write(Connection c,UUID id,String name,String key,long value,String op)throws SQLException{
   if(!key.matches("[a-z0-9._-]{1,96}")||value<0)throw new IllegalArgumentException(key);
   String tail=switch(op){case "add"->"points=points+VALUES(points)";case "set"->"points=VALUES(points)";case "max"->"points=GREATEST(points,VALUES(points))";default->throw new IllegalArgumentException();};
   try(var q=c.prepareStatement("INSERT INTO vx_state(owner,metric,points,nickname) VALUES(?,?,?,?) ON DUPLICATE KEY UPDATE "+tail+",nickname=VALUES(nickname)")){
     q.setString(1,id.toString());q.setString(2,key);q.setLong(3,value);q.setString(4,name);return q.executeUpdate();
   }
 }
 public CompletableFuture<Map<String,Long>> profile(UUID u){return submit(c->read(c,u));}
 public CompletableFuture<List<String>> top(String metric){
   return submit(c->{var rows=new ArrayList<String>();
     try(var q=c.prepareStatement("SELECT nickname,points FROM vx_state WHERE metric=? ORDER BY points DESC,owner LIMIT 10")){
       q.setString(1,metric);try(var r=q.executeQuery()){while(r.next())rows.add(r.getString(1)+" · "+r.getLong(2));}
     }return List.copyOf(rows);});
 }
 public void close(){
   queue.shutdown();
   CompletableFuture.runAsync(()->{try{if(!queue.awaitTermination(12,TimeUnit.SECONDS))queue.shutdownNow();}catch(InterruptedException ex){Thread.currentThread().interrupt();}pool.thenAccept(HikariDataSource::close);});
 }
}
