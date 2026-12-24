package mc.venyx.engine;

import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.plugin.java.JavaPlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.*;

public abstract class Base extends JavaPlugin implements Listener {
    final String id=getClass().getPackageName().substring(9);
    final Map<String,String> values=new ConcurrentHashMap<>();
    final Map<UUID,Long> clicks=new HashMap<>();
    final ThreadPoolExecutor worker=new ThreadPoolExecutor(1,1,1,TimeUnit.MINUTES,new ArrayBlockingQueue<>(4096)){
        @Override protected void terminated(){
            CompletableFuture.runAsync(()->{try{if(db!=null)db.close();}catch(Exception e){getLogger().warning(e.toString());}});
        }
    };
    Db db;
    ZoneId zone;
    int prize;
    String provider,crate;
    String title;
    boolean lobby;
    String claimCommand;
    volatile boolean stopping;
    Object expansion;
    public void onEnable(){
        saveDefaultConfig();
        lobby=getConfig().getBoolean("bw-lobby");
        title=switch(id){
            case "community" -> "Comunità";
            case "events" -> "Eventi";
            case "skills" -> "Abilità";
            case "pvpquests" -> "Missioni PvP";
            case "collections" -> "Collezioni";
            default -> "Clan";
        };
        claimCommand=getDescription().getCommands().keySet().iterator().next();
        zone=ZoneId.of(getConfig().getString("timezone","Europe/Rome"));
        prize=Math.clamp(getConfig().getInt("reward.amount",15),0,10000);
        provider=getConfig().getString("reward.type","xp");
        crate=getConfig().getString("reward.crate","default");
        if(!Set.of("xp","vault","points","crate").contains(provider)||!crate.matches("[a-zA-Z0-9_-]{1,32}"))throw new IllegalArgumentException("reward");
        Path root=getConfig().getBoolean("network")?Path.of(System.getProperty("user.home"),".venyx-progress"):getDataFolder().toPath();
        configure();
        worker.execute(()->{
            try{
                db=new Db(root.resolve(id+".sqlite"));
                db.atomic(this::schema);
                getLogger().info("Archivio V1 pronto • "+id);
            }catch(Exception e){
                getLogger().log(java.util.logging.Level.SEVERE,"Errore archivio",e);
                main(()->Bukkit.getPluginManager().disablePlugin(this));
            }
        });
        Bukkit.getPluginManager().registerEvents(this,this);
        if(enabled("PlaceholderAPI")){var ex=new Placeholders(this);if(ex.register())expansion=ex;}
        for(Player p:Bukkit.getOnlinePlayers())remember(p);
        timer(12000,()->work(()->db.exec("DELETE FROM flags WHERE until_ms<=?",System.currentTimeMillis())));
        start();
    }
    boolean enabled(String name){return Bukkit.getPluginManager().isPluginEnabled(name);}
    void configure(){}
    void schema()throws Exception{}
    void start(){}
    void stop(){}
    public void onDisable(){
        stopping=true;stop();
        if(expansion!=null)((Placeholders)expansion).unregister();

        worker.shutdown();
    }
    void timer(long ticks,Runnable action){Bukkit.getScheduler().runTaskTimer(this,action,20,ticks);}
    void main(Runnable r){if(!stopping)Bukkit.getScheduler().runTask(this,r);}
    void work(Db.Task task){
        if(stopping)return;
        try{worker.execute(()->{
            try{if(db!=null)db.atomic(task);}
            catch(Exception e){getLogger().log(java.util.logging.Level.WARNING,"Transazione annullata",e);}
        });}catch(RejectedExecutionException e){getLogger().warning("Coda piena");}
    }
    void after(Runnable r){db.after.add(()->main(r));}
    void player(String u,Consumer<Player> action){
        after(()->{var p=Bukkit.getPlayer(UUID.fromString(u));if(p!=null)action.accept(p);});
    }
    LocalDate today(){return LocalDate.now(zone);}
    String period(String type){return Db.period(type,today());}
    static String uid(Player p){return p.getUniqueId().toString();}
    boolean can(Player p){return p.hasPermission("venyx."+id+".use");}
    boolean admin(Player p){return p.hasPermission("venyx."+id+".admin");}
    void remember(Player p){
        String u=uid(p),label=p.getName();
        work(()->{
            db.exec("INSERT OR REPLACE INTO names VALUES(?,?)",u,label);
            refresh(u);
        });
    }
    void refresh(String u)throws Exception{}
    void cache(String u,String key,Object value){db.after.add(()->values.put(u+":"+key,String.valueOf(value)));}
    public String cached(UUID u,String key){return values.getOrDefault(u+":"+key,"");}
    @EventHandler public void login(PlayerJoinEvent e){remember(e.getPlayer());}
    @EventHandler public void quit(PlayerQuitEvent e){
        UUID u=e.getPlayer().getUniqueId();clicks.remove(u);
        values.keySet().removeIf(k->k.startsWith(u+":"));
    }
    static Component color(String text){return Component.text(text,net.kyori.adventure.text.format.TextColor.color(0xB9E6FA));}
    static Component brand(String s){return MiniMessage.miniMessage().deserialize("<bold><gradient:#59BCE9:#F3D16C:#E36B5D>"+s+"</gradient></bold>");}
    String localize(Player p,String text){
        if(!"en".equals(p.locale().getLanguage()))return text;
        return English.translate(text);
    }
    void tell(Player p,String msg){p.sendMessage(brand(title).append(color(" » "+localize(p,msg))));}
    void say(String u,String msg){player(u,p->tell(p,msg));}
    String name(String u)throws Exception{return db.str("SELECT label FROM names WHERE id=?",u);}
    void progress(String u,String key){
        player(u,p->{if(enabled("VenyxAchievements"))Hooks.progress(p,key);});
    }
    void reward(String u,String key,int amount)throws Exception{
        if(db.award(u,key,amount)){
            say(u,"Premio disponibile! Apri il menu e seleziona il forziere.");
            progress(u,id);
        }
    }
    void claim(String u)throws Exception{
        if(lobby){say(u,"Ritira i premi nella modalità di gioco con /"+claimCommand+" premi.");return;}
        var r=db.rows("SELECT id,amount FROM prizes WHERE owner=? AND state=0 ORDER BY id LIMIT 1",u);
        if(r.isEmpty()){say(u,"Nessun premio in attesa.");return;}
        String ticket=r.getFirst()[0];int amount=Integer.parseInt(r.getFirst()[1]);
        if(db.exec("UPDATE prizes SET state=1 WHERE id=? AND state=0",ticket)!=1)return;
        after(()->{
            var p=Bukkit.getPlayer(UUID.fromString(u));
            if(p==null){work(()->db.exec("UPDATE prizes SET state=0 WHERE id=?",ticket));return;}
            boolean ok=switch(provider){
                case "vault" -> enabled("Vault")&&Hooks.vault(p,amount);
                case "points" -> enabled("PlayerPoints")&&Bukkit.dispatchCommand(Bukkit.getConsoleSender(),"points give "+p.getName()+" "+amount);
                case "crate" -> enabled("CrazyCrates")&&Bukkit.dispatchCommand(Bukkit.getConsoleSender(),"cc give virtual "+crate+" "+amount+" "+p.getName());
                default -> {p.giveExp(amount);yield true;}
            };
            getLogger().info("Premio "+ticket+" "+u+" "+provider+" "+amount+" ok="+ok);
            work(()->db.exec("UPDATE prizes SET state=? WHERE id=?",ok?2:0,ticket));
            tell(p,ok?"Premio • "+amount+" "+provider:"Servizio premi non disponibile.");
        });
    }
    void top(String u,String key)throws Exception{
        var list=db.rows("SELECT names.label,n FROM score JOIN names ON names.id=score.owner WHERE k=? AND n>0 ORDER BY n DESC, label LIMIT 10",key);
        StringBuilder text=new StringBuilder("Classifica • "+key);
        int i=0;for(var r:list)text.append("\n").append(++i).append(". ").append(r[0]).append(" • ").append(r[1]);
        say(u,text.toString());
    }
    record Card(Material icon,String label,String detail,String action){}

    static Component bar(long n,long total){
        double ratio=total<=0?0:Math.min(1.0,(double)n/total);
        int filled=(int)(ratio*16);
        return Component.text("▰".repeat(filled),net.kyori.adventure.text.format.TextColor.color(0x61D6FA))
            .append(Component.text("▰".repeat(16-filled),net.kyori.adventure.text.format.TextColor.color(0x464E60)))
            .append(Component.text(" "+(int)(ratio*100)+"%",net.kyori.adventure.text.format.TextColor.color(0xF3D16C)));
    }
    final class View implements InventoryHolder {
        final Inventory inv;
        final Player viewer;
        View(Player viewer){this(viewer,title);}
        View(Player viewer,String caption){
            this.viewer=viewer;
            inv=Bukkit.createInventory(this,54,brand("Venyx • "+caption));
            for(int i=0;i<54;i++)if(i<9||i>=45||i%9==0||i%9==8){
                Material frame=switch(i){
                    case 0,1,9,36,45,46 -> Material.LIGHT_BLUE_STAINED_GLASS_PANE;
                    case 3,4,5,48,49,50 -> Material.YELLOW_STAINED_GLASS_PANE;
                    case 7,8,17,44,52,53 -> Material.ORANGE_STAINED_GLASS_PANE;
                    default -> Material.BLACK_STAINED_GLASS_PANE;
                };
                put(i,new Card(frame," ","",""));
            }
        }
        final Map<Integer,String> actions=new HashMap<>();
        public Inventory getInventory(){return inv;}
        void put(int slot,Card card){
            var i=new ItemStack(card.icon());
            i.editMeta(m->{
                boolean completed=card.icon()==Material.EMERALD;
                int tint=completed?0x80F7A4:slot>=45?0xF5CE6B:slot<18?0x65DAFF:slot<27?0xFFDB78:0xFF9588;
                m.displayName(Component.text(localize(viewer,card.label()),net.kyori.adventure.text.format.TextColor.color(tint))
                    .decoration(net.kyori.adventure.text.format.TextDecoration.ITALIC,false).decorate(net.kyori.adventure.text.format.TextDecoration.BOLD));
                if(completed)m.setEnchantmentGlintOverride(true);
                m.addItemFlags(org.bukkit.inventory.ItemFlag.HIDE_ATTRIBUTES);
                List<Component> lines=new ArrayList<>();
                for(String part:card.detail().split("\\|")){
                    if(part.isBlank())continue;
                    var match=java.util.regex.Pattern.compile("^(\\d+)/(\\d+)").matcher(part);
                    if(match.find())lines.add(bar(Long.parseLong(match.group(1)),Long.parseLong(match.group(2))));
                    lines.add(color(localize(viewer,part)).decoration(net.kyori.adventure.text.format.TextDecoration.ITALIC,false));
                }
                if(card.action().startsWith("open "))lines.add(Component.text("➜ Clic per aprire",net.kyori.adventure.text.format.TextColor.color(0x9CEF7A)));
                m.lore(lines);
            });
            inv.setItem(slot,i);if(!card.action().isEmpty())actions.put(slot,card.action());
        }
    }
    void show(String u,List<Card> items,int page)throws Exception{
        long pending=db.number("SELECT count(*) FROM prizes WHERE owner=? AND state=0",u);
        player(u,p->{
            View v=new View(p);
            int start=page*28;
            for(int i=0;i<28&&start+i<items.size();i++)v.put(10+i%7+i/7*9,items.get(i+start));
            if(lobby)v.put(48,new Card(Material.ARROW,"Menu progressi","Torna alle categorie","hub"));
            v.put(46,new Card(Material.GOLD_INGOT,"Classifica","Mostra i primi 10","top"));
            if(lobby&&id.equals("events"))v.put(49,new Card(Material.CLOCK,"Gare Survival","Premi e classifica in Survival",""));
            else v.put(49,new Card(Material.CHEST,"Premi • "+pending,lobby?"Ritira in modalità con /"+claimCommand+" premi":"Clic per ritirare un premio","premi"));
            v.put(52,new Card(Material.BARRIER,"Chiudi","","close"));
            if(page>0)v.put(45,new Card(Material.ARROW,"Indietro","","page "+(page-1)));
            if(start+28<items.size())v.put(53,new Card(Material.ARROW,"Avanti","","page "+(page+1)));
            p.openInventory(v.inv);
        });
    }
    @EventHandler public void drag(InventoryDragEvent e){if(e.getView().getTopInventory().getHolder() instanceof View)e.setCancelled(true);}
    @EventHandler public void click(InventoryClickEvent e){
        if(!(e.getView().getTopInventory().getHolder() instanceof View v))return;
        e.setCancelled(true);
        var a=v.actions.get(e.getRawSlot());
        if(a!=null&&e.getWhoClicked() instanceof Player p)main(()->{
            if(p.getOpenInventory().getTopInventory()!=v.inv&&!p.getOpenInventory().getTopInventory().equals(v.inv))return;
            p.closeInventory();
            if(lobby&&a.equals("hub"))p.performCommand("venyxpvpquests:progressi");
            else if(lobby&&a.startsWith("open "))p.performCommand(a.substring(5));
            else if(!a.equals("close"))run(p,a.split(" "));
        });
    }
    public boolean onCommand(CommandSender who,Command c,String alias,String[] a){
        if(who instanceof Player p)run(p,a);
        return true;
    }
    void run(Player p,String[] a){
        if(!can(p)){tell(p,"Permesso mancante.");return;}
        long now=System.currentTimeMillis();
        if(now-clicks.getOrDefault(p.getUniqueId(),0L)<250)return;
        clicks.put(p.getUniqueId(),now);
        String u=uid(p);
        if(a.length>0&&a[0].equalsIgnoreCase("premi")){work(()->claim(u));return;}
        command(p,a);
    }
    abstract void command(Player p,String[] args);
    List<String> options(Player p,String[] a){return List.of("top","premi");}
    public List<String> onTabComplete(CommandSender s,Command c,String alias,String[] a){
        if(!(s instanceof Player p)||!can(p)||a.length==0)return List.of();
        return options(p,a).stream().filter(x->x.toLowerCase(Locale.ROOT).startsWith(a[a.length-1].toLowerCase(Locale.ROOT))).toList();
    }
}
