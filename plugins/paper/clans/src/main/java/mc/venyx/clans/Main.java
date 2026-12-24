package mc.venyx.clans;
import java.util.*;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.entity.PlayerDeathEvent;
public final class Main extends Activity {
    int max,goal;
    boolean wars;
    long cursor;
    void configure(){
        max=Math.clamp(getConfig().getInt("max-members"),2,50);
        goal=Math.max(10,getConfig().getInt("weekly-target"));
        wars=getConfig().getBoolean("wars");
    }
    void schema()throws Exception{
        db.exec("CREATE TABLE IF NOT EXISTS clans(id INTEGER PRIMARY KEY AUTOINCREMENT,tag TEXT UNIQUE,xp INTEGER DEFAULT 0)");
        db.exec("CREATE TABLE IF NOT EXISTS members(u TEXT PRIMARY KEY,c INTEGER,role INTEGER)");
        db.exec("CREATE INDEX IF NOT EXISTS clan_members ON members(c)");
        db.exec("CREATE TABLE IF NOT EXISTS invites(u TEXT,c INTEGER,until_ms INTEGER,PRIMARY KEY(u,c))");
        db.exec("CREATE TABLE IF NOT EXISTS links(a INTEGER,b INTEGER,kind TEXT,PRIMARY KEY(a,b))");
        db.exec("CREATE TABLE IF NOT EXISTS chat(id INTEGER PRIMARY KEY AUTOINCREMENT,c INTEGER,msg TEXT,t INTEGER)");
        cursor=db.number("SELECT max(id) FROM chat");
    }
    long clan(String u)throws Exception{return db.number("SELECT c FROM members WHERE u=?",u);}
    int role(String u)throws Exception{return (int)db.number("SELECT role FROM members WHERE u=?",u);}
    String tag(long c)throws Exception{return db.str("SELECT tag FROM clans WHERE id=?",c);}
    public String clanTag(UUID id){return cached(id,"tag");}
    void refresh(String u)throws Exception{
        long c=clan(u);cache(u,"tag",tag(c));cache(u,"level",c==0?0:1+db.number("SELECT xp FROM clans WHERE id=?",c)/500);
    }
    void start(){
        timer(40,()->{
            List<String> users=Bukkit.getOnlinePlayers().stream().map(Base::uid).toList();
            work(()->{
                long now=System.currentTimeMillis();
                db.exec("DELETE FROM chat WHERE t<?",now-60000);
                db.exec("DELETE FROM invites WHERE until_ms<?",now);
                var messages=db.rows("SELECT id,c,msg FROM chat WHERE id>? ORDER BY id LIMIT 100",cursor);
                for(String u:users){
                    refresh(u);
                    if(!messages.isEmpty()){
                        long c=clan(u);
                        for(var r:messages)if(c==Long.parseLong(r[1]))player(u,recipient->recipient.sendMessage(brand("Clan").append(color(" » "+r[2]))));
                    }
                }
                if(!messages.isEmpty())cursor=Long.parseLong(messages.getLast()[0]);
            });
        });
    }
    void hit(Hit h)throws Exception{
        if(!Set.of("mining","combat","farming","fishing","woodcutting").contains(h.type()))return;
        record(h.who(),1);
    }
    void record(String u,int amount)throws Exception{
        long c=clan(u);if(c==0)return;
        db.exec("UPDATE clans SET xp=xp+? WHERE id=?",amount,c);
        String k=period("week");
        long n=db.add("clan."+c,k,amount);
        if(n>=goal&&n-amount<goal)
            for(var row:db.rows("SELECT u FROM members WHERE c=?",c))reward(row[0],k,prize);
    }
    boolean mutual(long a,long b,String kind)throws Exception{
        return db.number("SELECT count(*) FROM links WHERE kind=? AND ((a=? AND b=?) OR (a=? AND b=?))",kind,a,b,b,a)==2;
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void death(PlayerDeathEvent e){
        var victim=e.getEntity();var p=victim.getKiller();if(p==null)return;
        String u=uid(p),v=uid(victim);
        duel(p,victim,()->{
            long a=clan(u),b=clan(v);
            if(a>0&&a!=b&&!mutual(a,b,"ally"))record(u,wars&&mutual(a,b,"war")?5:1);
        });
    }
    void command(Player p,String[] a){
        String u=uid(p);
        String op=a.length==0?"":a[0].toLowerCase(Locale.ROOT);
        String arg=a.length>1?a[1]:"";
        String message=a.length<2?"":String.join(" ",Arrays.copyOfRange(a,1,a.length));
        work(()->manage(u,op,arg,message));
    }
    String find(String name)throws Exception{
        var rows=db.rows("SELECT id FROM names WHERE label=? LIMIT 2",name);
        return rows.size()==1?rows.getFirst()[0]:"";
    }
    void manage(String u,String op,String arg,String msg)throws Exception{
        long c=clan(u);int rank=role(u);String tag=arg.toUpperCase(Locale.ROOT);
        long now=System.currentTimeMillis();
        if(op.equals("top")){
            StringBuilder t=new StringBuilder("Classifica clan");
            for(var r:db.rows("SELECT tag,xp FROM clans ORDER BY xp DESC,tag LIMIT 10"))t.append("\n").append(r[0]).append(" • ").append(r[1]);
            say(u,t.toString());return;
        }
        if(op.isEmpty()||op.equals("page")&&arg.matches("[0-9]{1,3}")){
            List<Card> cards=new ArrayList<>();
            if(c==0){
                cards.add(new Card(Material.SHIELD,"Crea il tuo clan","/clan crea TAG • 2-6 caratteri",""));
                for(var r:db.rows("SELECT tag FROM clans JOIN invites ON clans.id=invites.c WHERE u=? AND until_ms>?",u,now))
                    cards.add(new Card(Material.PAPER,r[0],"Clic per accettare","accetta "+r[0]));
            }else{
                long xp=db.number("SELECT xp FROM clans WHERE id=?",c);
                cards.add(new Card(Material.SHIELD,tag(c)+" • Lv. "+(1+xp/500),"XP • "+xp+"|/clan chat testo|/clan invita Nome",""));
                cards.add(new Card(Material.BEACON,"Missione settimanale",db.get("clan."+c,period("week"))+"/"+goal+" azioni",""));
                for(var r:db.rows("SELECT label,role FROM members JOIN names ON names.id=members.u WHERE c=? ORDER BY role DESC",c))
                    cards.add(new Card(Material.PLAYER_HEAD,r[0],List.of("Membro","Ufficiale","Capo").get(Integer.parseInt(r[1])),""));
                for(var r:db.rows("SELECT b,kind FROM links WHERE a=?",c)){
                    long b=Long.parseLong(r[0]);
                    cards.add(new Card(Material.MAP,tag(b)+" • "+r[1],mutual(c,b,r[1])?"Attiva":"Richiesta inviata",""));
                }
            }
            show(u,cards,op.equals("page")?Integer.parseInt(arg):0);return;
        }
        long target=db.number("SELECT id FROM clans WHERE tag=?",tag);
        if(c==0&&op.equals("crea")){
            if(!tag.matches("[A-Z0-9]{2,6}")||target!=0){say(u,"Usa un TAG libero di 2-6 lettere o cifre.");return;}
            db.exec("INSERT INTO clans(tag) VALUES(?)",tag);
            db.exec("INSERT INTO members VALUES(?,last_insert_rowid(),2)",u);
        }else if(c==0&&op.equals("accetta")&&target>0){
            if(db.number("SELECT count(*) FROM members WHERE c=?",target)>=max||
              db.exec("DELETE FROM invites WHERE u=? AND c=? AND until_ms>?",u,target,now)!=1){say(u,"Invito scaduto o clan pieno.");return;}
            db.exec("INSERT INTO members VALUES(?,?,0)",u,target);
        }else if(c==0){say(u,"/clan crea TAG • /clan accetta TAG");return;}
        else if(op.equals("chat")&&!msg.isBlank()&&msg.length()<=180){
            db.exec("INSERT INTO chat(c,msg,t) VALUES(?,?,?)",c,name(u)+" » "+msg,now);return;
        }else if(op.equals("esci")&&rank<2){
            db.exec("DELETE FROM members WHERE u=?",u);
        }else if(op.equals("sciogli")&&rank==2&&tag.equals(tag(c))){
            db.exec("DELETE FROM members WHERE c=?",c);db.exec("DELETE FROM invites WHERE c=?",c);
            db.exec("DELETE FROM links WHERE a=? OR b=?",c,c);db.exec("DELETE FROM clans WHERE id=?",c);
        }else if(rank==2&&Set.of("alleanza","guerra","pace").contains(op)&&target>0&&target!=c){
            if(op.equals("guerra")&&!wars){say(u,"Guerre disattivate.");return;}
            if(op.equals("pace"))db.exec("DELETE FROM links WHERE (a=? AND b=?) OR (a=? AND b=?)",c,target,target,c);
            else{
                String kind=op.equals("guerra")?"war":"ally";
                db.exec("INSERT OR REPLACE INTO links VALUES(?,?,?)",c,target,kind);
                String text=mutual(c,target,kind)?"Patto attivo":"Proposta • per accettare /clan "+op+" "+tag(c);
                for(var r:db.rows("SELECT u FROM members WHERE c=? AND role=2",target))say(r[0],text);
            }
        }else if(rank>0&&Set.of("invita","promuovi","retrocedi","espelli","capo").contains(op)){
            String v=find(arg);
            if(v.isEmpty()||v.equals(u)){say(u,"Giocatore non trovato.");return;}
            if(op.equals("invita")&&clan(v)==0){
                db.exec("INSERT OR REPLACE INTO invites VALUES(?,?,?)",v,c,now+300000);
                say(v,"Invito • /clan accetta "+tag(c));
            }else if(clan(v)==c&&role(v)<rank&&!op.equals("invita")){
                if(op.equals("espelli"))db.exec("DELETE FROM members WHERE u=?",v);
                else if(rank==2){
                    if(op.equals("capo"))db.exec("UPDATE members SET role=1 WHERE u=?",u);
                    db.exec("UPDATE members SET role=? WHERE u=?",op.equals("capo")?2:op.equals("promuovi")?1:0,v);
                }else{say(u,"Solo il capo può cambiare i ruoli.");return;}
                refresh(v);
            }else{say(u,"Controlla ruolo e appartenenza.");return;}
        }else{say(u,"/clan invita Nome • chat testo • esci • capo Nome • sciogli TAG");return;}
        refresh(u);say(u,"Clan aggiornato • /clan");
        after(()->getLogger().info(u+" "+op+" "+arg));
    }
    List<String> options(Player p,String[] a){
        if(a.length==1)return List.of("crea","invita","accetta","esci","sciogli","espelli","promuovi","retrocedi","capo","chat","alleanza","pace","guerra","top","premi");
        return Set.of("invita","espelli","promuovi","retrocedi","capo").contains(a[0])?Bukkit.getOnlinePlayers().stream().filter(p::canSee).map(Player::getName).toList():List.of();
    }
}
