package mc.venyx.pvpquests;
import java.util.*;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.entity.PlayerDeathEvent;
public final class Main extends Activity {
    boolean bw;
    final Map<String,Integer> goals=new LinkedHashMap<>();
    void configure(){
        bw=enabled("BedWars1058");
        for(String cycle:List.of("day","week")){
            var section=getConfig().getConfigurationSection(cycle);
            for(String key:section.getKeys(false))if(bw||key.equals("kill"))
                goals.put(cycle+":"+key,Math.max(1,section.getInt(key)));
        }
    }
    void start(){if(bw)Bukkit.getPluginManager().registerEvents(new Bed(this),this);}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void death(PlayerDeathEvent e){
        if(!bw)kill(e.getEntity().getKiller(),e.getEntity(),false);
    }
    void kill(Player p,Player victim,boolean last){
        if(p==null||victim==null)return;
        String u=uid(p);
        duel(p,victim,()->{count(u,"kill");if(last)count(u,"final");});
    }
    public void match(UUID player,boolean victory){
        work(()->{count(player.toString(),"match");if(victory)count(player.toString(),"win");});
    }
    String key(String cycle,String action){return (bw?"bw.":"kit.")+period(cycle)+"."+action;}
    void count(String u,String type)throws Exception{
        for(String cycle:List.of("day","week")){
            Integer target=goals.get(cycle+":"+type);if(target==null)continue;
            String k=key(cycle,type);long n=db.add(u,k,1);
            cache(u,cycle+"_"+type,n);
            if(n==target){
                reward(u,k,prize*(cycle.equals("week")?3:1));
                player(u,p->{if(enabled("VenyxCosmetics"))Hooks.effect(p);});
            }
        }
        if(type.equals("kill"))db.add(u,"kills",1);
    }
    void command(Player p,String[] a){
        String u=uid(p);
        String level=enabled("VenyxLevels")?LevelsHook.value(this,u):"";
        work(()->{
            if(a.length>0&&a[0].equals("top")){top(u,"kills");return;}
            List<Card> cards=new ArrayList<>();
            for(var goal:goals.entrySet()){
                String[] parts=goal.getKey().split(":");String type=parts[1];
                long n=db.get(u,key(parts[0],type));
                String label=switch(type){case "kill"->"Eliminazioni";case "final"->"Final kill";case "bed"->"Letti distrutti";case "match"->"Partite concluse";default->"Vittorie";};
                cards.add(new Card(n>=goal.getValue()?Material.EMERALD:Material.IRON_SWORD,label+" • "+(parts[0].equals("day")?"Oggi":"Settimana"),
                    n+"/"+goal.getValue()+" |"+(n>=goal.getValue()?"Completata":"In corso")+level,""));
            }
            show(u,cards,0);
        });
    }
}
