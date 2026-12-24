package mc.venyx.skills;
import java.util.*;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
public final class Main extends Activity {
    final List<String> skills=List.of("mining","farming","fishing","combat","crafting","woodcutting","enchanting");
    final List<Material> icons=List.of(Material.IRON_PICKAXE,Material.WHEAT,Material.FISHING_ROD,Material.IRON_SWORD,Material.CRAFTING_TABLE,Material.IRON_AXE,Material.ENCHANTING_TABLE);
    int cost,master,gain,extra;
    void configure(){
        cost=Math.max(10,getConfig().getInt("xp-per-level"));
        master=Math.clamp(getConfig().getInt("mastery-percent"),0,100);
        gain=Math.clamp(getConfig().getInt("experience"),1,100);
        extra=Math.clamp(getConfig().getInt("insight-xp"),0,10);
    }
    public void awardExperience(Player p,String skill,int points){
        if(lobby||!skills.contains(skill)||points<1||points>500||!valid(p))return;
        String u=uid(p);work(()->hit(new Hit(u,skill,"api",points)));
    }
    public int level(UUID u,String skill){return Integer.parseInt(values.getOrDefault(u+":"+skill,"0"));}
    void refresh(String u)throws Exception{for(String k:skills)cache(u,k,db.get(u,k)/cost);}
    void hit(Hit h)throws Exception{
        String u=h.who(),k=h.type();
        if(!skills.contains(k))return;
        long before=db.get(u,k),path=db.get(u,k+".path");
        long add=h.count()*gain;
        if(path==1)add+=Math.round(add*master/100.0);
        long now=db.add(u,k,add);db.add(u,"xp",add);cache(u,k,now/cost);
        if(path==2&&extra>0&&now/50>before/50)player(u,p->p.giveExp(extra));
        if(now/cost>before/cost){
            say(u,k+" • Livello "+now/cost+(now/cost>=3&&path==0?" • Scegli un ramo in /abilita":""));
            for(long i=before/cost+1;i<=now/cost;i++)if(i%5==0)reward(u,k+"."+i,prize);
            progress(u,"skill");
        }
    }
    void command(Player p,String[] a){
        String u=uid(p);
        work(()->{
            if(a.length>0&&a[0].equals("top")){top(u,a.length==2&&skills.contains(a[1])?a[1]:"xp");return;}
            if(a.length>0&&skills.contains(a[0])){
                String k=a[0];
                if(a.length==2&&Set.of("1","2").contains(a[1])){
                    if(lobby){say(u,"Scegli il ramo in Survival o SMP.");return;}
                    if(db.get(u,k)/cost<3||db.get(u,k+".path")!=0){say(u,"Serve il livello 3 e un ramo libero.");return;}
                    db.set(u,k+".path",Long.parseLong(a[1]));say(u,"Specializzazione scelta • "+k);return;
                }
                show(u,List.of(new Card(Material.DIAMOND,"Maestria","Dal livello 3 • +"+master+"% XP abilità|Scelta permanente",k+" 1"),
                    new Card(Material.EXPERIENCE_BOTTLE,"Intuizione","Dal livello 3 • "+extra+" XP vanilla ogni 50 XP|Scelta permanente",k+" 2"),
                    new Card(Material.GOLD_INGOT,"Classifica",k,"top "+k)),0);return;
            }
            List<Card> cards=new ArrayList<>();
            for(String k:skills){
                long n=db.get(u,k),path=db.get(u,k+".path");
                cards.add(new Card(icons.get(cards.size()),k+" • Lv. "+n/cost,n%cost+"/"+cost+" XP|"+(path==0?"Scegli un ramo dal livello 3":path==1?"Maestria":"Intuizione"),k));
            }
            show(u,cards,0);
        });
    }
    List<String> options(Player p,String[] a){var list=new ArrayList<>(skills);list.addAll(super.options(p,a));return list;}
}
