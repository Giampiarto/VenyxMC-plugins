package mc.venyx.collections;
import java.util.*;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
public final class Main extends Activity {
    record Entry(Material icon,boolean secret){}
    final Map<String,Entry> catalog=new LinkedHashMap<>();
    List<Integer> goals;
    void configure(){
        goals=getConfig().getIntegerList("thresholds").stream().filter(n->n>0).distinct().sorted().toList();
        if(goals.isEmpty())throw new IllegalArgumentException("thresholds");
        var section=getConfig().getConfigurationSection("catalog");
        for(String k:section.getKeys(false))catalog.put(k,new Entry(Material.valueOf(section.getString(k+".icon")),section.getBoolean(k+".secret")));
    }
    void hit(Hit h)throws Exception{
        if(!catalog.containsKey(h.item()))return;
        String u=h.who(),k=h.item();
        long n=db.add(u,k,1);cache(u,"total",db.add(u,"total",1));
        if(n==1)say(u,"Scoperta • "+k);
        if(goals.contains((int)n)){
            reward(u,k+"."+n,prize);
            player(u,p->{if(enabled("VenyxSkills"))SkillsHook.bonus(p,h.type());});
        }
    }
    void refresh(String u)throws Exception{cache(u,"total",db.get(u,"total"));}
    void command(Player p,String[] a){
        String u=uid(p);
        work(()->{
            if(a.length>0&&a[0].equals("top")){
                String k=a.length>1&&catalog.containsKey(a[1])?a[1]:"total";
                if(!k.equals("total")&&catalog.get(k).secret()&&db.get(u,k)==0)return;
                top(u,k);return;
            }
            int page=a.length==2&&a[0].equals("page")&&a[1].matches("[0-9]{1,3}")?Integer.parseInt(a[1]):0;
            List<Card> cards=new ArrayList<>();
            for(var item:catalog.entrySet()){
                String k=item.getKey();long n=db.get(u,k);
                if(item.getValue().secret()&&n==0){cards.add(new Card(Material.BARRIER,"???","Collezione segreta",""));continue;}
                String next=goals.stream().filter(x->x>n).findFirst().map(x->"Prossima soglia • "+x).orElse("Completata");
                cards.add(new Card(item.getValue().icon(),k.replace('_',' ')+" • "+n,next+"|Clic per la classifica","top "+k));
            }
            show(u,cards,page);
        });
    }
}
