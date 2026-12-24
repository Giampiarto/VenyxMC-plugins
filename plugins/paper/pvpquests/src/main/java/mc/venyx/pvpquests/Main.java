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
        bw=lobby||enabled("BedWars1058");
        for(String cycle:List.of("day","week")){
            var section=getConfig().getConfigurationSection(cycle);
            for(String key:section.getKeys(false))if(bw||key.equals("kill"))
                goals.put(cycle+":"+key,Math.max(1,section.getInt(key)));
        }
    }
    void start(){if(bw&&!lobby)Bukkit.getPluginManager().registerEvents(new Bed(this),this);}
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
        if(lobby)return;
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
    @Override public boolean onCommand(org.bukkit.command.CommandSender sender,org.bukkit.command.Command cmd,String label,String[] args){
        if(!cmd.getName().equals("progressi"))return super.onCommand(sender,cmd,label,args);
        if(sender instanceof Player p&&can(p)){
            if(!lobby){run(p,new String[0]);return true;}
            hub(p);
        }
        return true;
    }
    @EventHandler public void welcome(org.bukkit.event.player.PlayerJoinEvent e){
        if(!lobby)return;
        var p=e.getPlayer();
        Bukkit.getScheduler().runTaskLater(this,()->{
            if(p.isOnline()&&can(p))p.sendMessage(brand("✦ Venyx").append(color("  [Apri i tuoi progressi]"))
                .clickEvent(net.kyori.adventure.text.event.ClickEvent.runCommand("/progressi")));
        },50);
    }
    void hub(Player p){
        String u=uid(p);
        work(()->{
            int daily=0,weekly=0;
            for(var g:goals.entrySet()){
                String[] parts=g.getKey().split(":");
                if(db.get(u,key(parts[0],parts[1]))>=g.getValue()){
                    if(parts[0].equals("day"))daily++;else weekly++;
                }
            }
            int day=daily,week=weekly;
            long kills=db.get(u,key("day","kill")),wins=db.get(u,key("day","win"));
            player(u,v->{
                View panel=new View(v,"Progressi");
                panel.put(4,new Card(Material.NETHER_STAR,v.getName(),"BedWars • oggi|Vittorie  "+wins+"   Eliminazioni  "+kills,""));
                panel.put(11,new Card(Material.RED_BED,"Missioni BedWars","Giornaliere|"+day+"/5 completate|Settimanali|"+week+"/5 completate","open venyxpvpquests:missionipvp"));
                panel.put(13,new Card(Material.SHIELD,"Il tuo clan","Ruoli, inviti e classifica|Missione settimanale","open venyxclans:clan"));
                panel.put(15,new Card(Material.CLOCK,"Eventi Survival","Gara attuale e prossima partenza|Punti personali","open venyxevents:eventi"));
                panel.put(29,new Card(Material.BEACON,"Comunità","Obiettivi collettivi|Contributi di Survival e SMP","open venyxcommunity:comunita"));
                panel.put(31,new Card(Material.ENCHANTED_BOOK,"Abilità","Sette discipline RPG|Livelli e specializzazioni","open venyxskills:abilita"));
                panel.put(33,new Card(Material.ENDER_CHEST,"Collezioni","40 collezioni da completare|Scopri quelle segrete","open venyxcollections:collezioni"));
                panel.put(49,new Card(Material.BARRIER,"Chiudi","Torna alla lobby","close"));
                v.openInventory(panel.inv);
            });
        });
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
