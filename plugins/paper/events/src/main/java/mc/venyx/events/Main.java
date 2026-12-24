package mc.venyx.events;
import java.util.*;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.boss.*;
import org.bukkit.event.player.*;
import org.bukkit.command.CommandSender;

public final class Main extends Activity {
    final List<String> all=List.of("mining","fishing","farming","combat","gather","treasure","parkour");
    List<String> rotation,materials;
    int delay,duration,countdown;
    BossBar bar;
    volatile String current="";
    volatile long until;
    String active="";
    long seq,finish,startTime,nextTime;
    void configure(){
        rotation=getConfig().getStringList("rotation");
        materials=getConfig().getStringList("materials");
        if(!all.containsAll(rotation))throw new IllegalArgumentException("rotation");
        delay=Math.max(60,getConfig().getInt("interval"));
        duration=Math.max(30,getConfig().getInt("duration"));
        countdown=Math.max(5,getConfig().getInt("countdown"));
    }
    void schema()throws Exception{
        db.exec("CREATE TABLE IF NOT EXISTS schedule(id INTEGER PRIMARY KEY CHECK(id=1),seq INTEGER,kind TEXT,start INTEGER,finish INTEGER,next INTEGER)");
        db.exec("INSERT OR IGNORE INTO schedule VALUES(1,0,'',0,0,?)",System.currentTimeMillis()+delay*1000L);
        var row=db.rows("SELECT seq,kind,start,finish,next FROM schedule").getFirst();
        seq=Long.parseLong(row[0]);active=row[1];startTime=Long.parseLong(row[2]);finish=Long.parseLong(row[3]);nextTime=Long.parseLong(row[4]);
        db.exec("CREATE TABLE IF NOT EXISTS checkpoints(kind TEXT,idx INTEGER,pos TEXT,PRIMARY KEY(kind,idx))");
    }
    void save()throws Exception{db.exec("UPDATE schedule SET seq=?,kind=?,start=?,finish=?,next=? WHERE id=1",seq,active,startTime,finish,nextTime);}
    void start(){
        if(lobby)return;
        bar=Bukkit.createBossBar("Venyx",BarColor.BLUE,BarStyle.SEGMENTED_10);
        timer(20,()->work(this::pulse));
    }
    void stop(){if(bar!=null)bar.removeAll();}
    void announce(String s){
        after(()->{for(Player p:Bukkit.getOnlinePlayers())tell(p,s);getLogger().info(s);});
    }
    void begin(String type)throws Exception{
        if(!active.isEmpty())return;
        if((type.equals("parkour")||type.equals("treasure"))&&db.number("SELECT count(*) FROM checkpoints WHERE kind=?",type)<2){
            announce("Imposta almeno due tappe con /eventi punto "+type+" 1, 2, …");nextTime=System.currentTimeMillis()+delay*1000L;save();return;
        }
        active=type;seq++;startTime=System.currentTimeMillis()+countdown*1000L;finish=startTime+duration*1000L;
        save();announce("Gara "+type+" tra "+countdown+" s • /eventi");
    }
    void end(boolean prizes)throws Exception{
        if(active.isEmpty())return;
        if(prizes){
            int rank=0;
            for(var row:db.rows("SELECT owner,n FROM score WHERE k=? ORDER BY n DESC,owner LIMIT 3","race."+seq)){
                rank++;
                reward(row[0],"race."+seq,prize*(4-rank));
                announce("#"+rank+" "+name(row[0])+" • "+row[1]+" punti");
            }
        }
        announce(prizes?"Gara conclusa • /eventi premi":"Evento annullato");
        active="";nextTime=System.currentTimeMillis()+delay*1000L;save();
        after(()->{current="";bar.removeAll();});
    }
    void pulse()throws Exception{
        long now=System.currentTimeMillis();
        if(active.isEmpty()&&!rotation.isEmpty()&&now>=nextTime)begin(rotation.get((int)(seq%rotation.size())));
        if(active.isEmpty())return;
        if(now>=finish){end(true);return;}
        boolean waiting=now<startTime;
        long remaining=((waiting?startTime:finish)-now+999)/1000;
        String type=active;
        String text=type+" • "+(waiting?"inizio tra ":"")+remaining+" s • /eventi";
        after(()->{
            current=waiting?"":type;until=remaining;
            bar.setTitle(text);bar.setProgress(Math.min(1,remaining/(double)(waiting?countdown:duration)));
            for(Player p:Bukkit.getOnlinePlayers())if(can(p)&&!bar.getPlayers().contains(p))bar.addPlayer(p);
        });
    }
    boolean live(){long now=System.currentTimeMillis();return !active.isEmpty()&&now>=startTime&&now<finish;}
    public String currentEvent(){return current;}
    void hit(Hit h)throws Exception{
        if(live()&&(active.equals(h.type())||active.equals("gather")&&materials.contains(h.item())))point(h.who());
    }
    void point(String u)throws Exception{
        long n=db.add(u,"race."+seq,1);cache(u,"score",n);
        if(n==1||n%10==0)say(u,active+" • "+n+" punti");
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void step(PlayerMoveEvent e){
        if(e.getPlayer().isFlying()||e.getPlayer().isInsideVehicle()||!current.equals("parkour")||!e.hasChangedBlock()||!valid(e.getPlayer()))return;
        pass(e.getPlayer(),"parkour",key(e.getTo().clone().subtract(0,1,0).getBlock()));
    }
    @EventHandler(priority=EventPriority.MONITOR)
    public void treasure(PlayerInteractEvent e){
        if(current.equals("treasure")&&e.getAction()==org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK&&e.getClickedBlock()!=null&&valid(e.getPlayer()))
            pass(e.getPlayer(),"treasure",key(e.getClickedBlock()));
    }
    void pass(Player p,String type,String pos){
        String u=uid(p);
        work(()->{
            if(!live()||!active.equals(type))return;
            long idx=db.get(u,"race."+seq)+1;
            if(db.str("SELECT pos FROM checkpoints WHERE kind=? AND idx=?",type,idx).equals(pos)){
                point(u);say(u,"Tappa "+idx+" raggiunta!");
            }
        });
    }
    @Override public boolean onCommand(CommandSender who,org.bukkit.command.Command c,String alias,String[] a){
        if(!lobby&&!(who instanceof Player)&&who.hasPermission("venyx.events.admin")&&a.length>0){
            String op=String.join(" ",a);
            if(a[0].equals("start")&&a.length==2&&all.contains(a[1]))work(()->begin(a[1]));
            else if(a[0].equals("stop"))work(()->end(false));else return false;
            getLogger().info("Console • "+op);return true;
        }
        return super.onCommand(who,c,alias,a);
    }
    void command(Player p,String[] a){
        String u=uid(p);
        if(lobby){work(()->survival(u,a.length>0&&a[0].equals("top")));return;}
        if(a.length>0&&a[0].equals("top")){work(()->top(u,"race."+seq));return;}
        if(a.length>0&&admin(p)){
            getLogger().info(u+" • "+String.join(" ",a));
            if(a[0].equals("start")&&a.length==2&&all.contains(a[1])){
                work(()->{if(!active.isEmpty())say(u,"Evento già attivo");else begin(a[1]);});return;
            }
            if(a[0].equals("stop")){work(()->end(false));return;}
            if(a[0].equals("punto")&&a.length==3&&Set.of("parkour","treasure").contains(a[1])&&a[2].matches("[1-9][0-9]?")){
                var b=p.getTargetBlockExact(7);if(b==null){tell(p,"Guarda un blocco vicino.");return;}
                String pos=key(b);
                work(()->{
                    if(active.equals(a[1])||Integer.parseInt(a[2])>1+db.number("SELECT count(*) FROM checkpoints WHERE kind=?",a[1])){say(u,"Termina la gara e imposta i punti in ordine.");return;}
                    db.exec("INSERT OR REPLACE INTO checkpoints VALUES(?,?,?)",a[1],a[2],pos);say(u,"Tappa impostata.");
                });return;
            }
        }
        work(()->show(u,List.of(new Card(Material.CLOCK,active.isEmpty()?"Prossimo evento":active,
            active.isEmpty()?(rotation.isEmpty()?"Solo manuale":Math.max(0,(nextTime-System.currentTimeMillis())/1000)+" s"):
            "Punti • "+db.get(u,"race."+seq)+"|"+(active.equals("gather")?String.join(", ",materials):"Premi per i primi tre"),"top")),0));
    }
    void survival(String u,boolean ranking)throws Exception{
        var file=java.nio.file.Path.of("").toAbsolutePath().resolveSibling("survival/plugins/VenyxEvents/events.sqlite");
        if(java.nio.file.Files.isRegularFile(file)){
            try(var c=java.sql.DriverManager.getConnection("jdbc:sqlite:"+file.toUri()+"?mode=ro");
                var q=c.prepareStatement("SELECT seq,kind,start,finish,next FROM schedule WHERE id=1");
                var r=q.executeQuery()){
                if(r.next()){
                    String k="race."+r.getLong(1);
                    if(ranking){
                        try(var t=c.prepareStatement("SELECT label,n FROM score JOIN names ON names.id=score.owner WHERE k=? ORDER BY n DESC LIMIT 10")){
                            t.setString(1,k);
                            StringBuilder result=new StringBuilder("Survival • Classifica");
                            try(var rows=t.executeQuery()){while(rows.next())result.append("\n").append(rows.getString(1)).append(" • ").append(rows.getLong(2));}
                            say(u,result.toString());return;
                        }
                    }
                    long now=System.currentTimeMillis();
                    String kind=r.getString(2);
                    long seconds=((kind.isEmpty()?r.getLong(5):now<r.getLong(3)?r.getLong(3):r.getLong(4))-now)/1000;
                    long points=0;
                    try(var t=c.prepareStatement("SELECT n FROM score WHERE owner=? AND k=?")){
                        t.setString(1,u);t.setString(2,k);
                        try(var rows=t.executeQuery()){if(rows.next())points=rows.getLong(1);}
                    }
                    String stage=kind.isEmpty()?"Prossimo evento":now<r.getLong(3)?kind+" • inizio":kind+" • fine";
                    show(u,List.of(new Card(Material.CLOCK,"Survival • "+stage,(seconds>0?seconds+" s":"Aggiornamento in attesa")+"|Punti gara • "+points+"|Clic per la classifica","top")),0);
                    return;
                }
            }catch(java.sql.SQLException ex){getLogger().warning("Archivio eventi Survival non disponibile");}
        }
        show(u,List.of(new Card(Material.CLOCK,"Survival","Calendario non disponibile","")),0);
    }
    List<String> options(Player p,String[] a){
        if(lobby||!admin(p))return super.options(p,a);
        return a.length==1?List.of("start","stop","punto","top","premi"):a[0].equals("punto")?List.of("treasure","parkour"):all;
    }
}
