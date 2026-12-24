package mc.venyx.community;
import java.util.*;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
public final class Main extends Activity {
    final Map<String,Integer> goals=new LinkedHashMap<>();
    final Map<String,List<String>> types=new HashMap<>();
    int bonus;
    void configure(){
        for(String period:List.of("day","week","month")){
            goals.put(period,Math.max(2,getConfig().getInt(period+".target")));
            types.put(period,getConfig().getStringList(period+".activities"));
        }
        bonus=Math.clamp(getConfig().getInt("event-bonus"),0,10);
    }
    void schema()throws Exception{
        db.exec("CREATE TABLE IF NOT EXISTS milestones(k TEXT PRIMARY KEY,period TEXT,target INTEGER)");
    }
    void start(){
        timer(200,()->{
            var online=Bukkit.getOnlinePlayers().stream().map(Base::uid).toList();
            if(!online.isEmpty())work(()->{for(String u:online)refresh(u);});
        });
    }
    void refresh(String u)throws Exception{
        for(var type:goals.keySet())cache(u,type,db.get("*",period(type)));
        for(var row:db.rows("SELECT m.k FROM milestones m JOIN score s ON s.k=m.period AND s.owner=? WHERE NOT EXISTS (SELECT 1 FROM prizes p WHERE p.owner=? AND p.k=m.k)",u,u))
            reward(u,row[0],prize);
    }
    @Override void emit(Player p,String type,String item,String place){
        boolean event=enabled("VenyxEvents")&&EventsHook.matches(type);
        super.emit(p,type,event?"bonus":item,place);
    }
    public void contribute(Player p,String kind){if(valid(p))emit(p,kind,"api",null);}
    void hit(Hit h)throws Exception{
        for(var entry:goals.entrySet()){
            String type=entry.getKey(),k=period(type);
            if(!types.get(type).contains(h.type()))continue;
            int target=entry.getValue();
            long before=db.get("*",k);
            if(before>=target)continue;
            long added=Math.min(target-before,h.item().equals("bonus")?1+bonus:1);
            long now=db.add("*",k,added);db.add(h.who(),k,added);
            if(before<target/2)db.set(h.who(),k+".half",1);
            for(int gate:new int[]{target/2,target})if(before<gate&&now>=gate){
                db.exec("INSERT OR IGNORE INTO milestones VALUES(?,?,?)",k+"."+gate,gate==target?k:k+".half",gate);
                after(()->Bukkit.broadcast(color("Venyx Community • "+type+" • "+gate+"/"+target+" • /comunita")));
            }
        }
    }
    void command(Player p,String[] a){
        String u=uid(p);
        work(()->{
            refresh(u);
            if(a.length>0&&a[0].equals("top")){top(u,period(a.length>1&&goals.containsKey(a[1])?a[1]:"day"));return;}
            List<Card> list=new ArrayList<>();
            for(String type:goals.keySet()){
                String k=period(type);
                String label=switch(type){case "day"->"Oggi";case "week"->"Settimana";default->"Mese";};
                list.add(new Card(Material.BEACON,label+" • "+db.get("*",k)+"/"+goals.get(type),
                  String.join(", ",types.get(type))+"|Il tuo contributo • "+db.get(u,k)+"|Premi al 50% e 100% • clic per la classifica","top "+type));
            }
            show(u,list,0);
        });
    }
}
