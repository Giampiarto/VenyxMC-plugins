package mc.venyx.engine;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.enchantment.EnchantItemEvent;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import java.util.*;

abstract class Activity extends Base {
    record Hit(String who,String type,String item,int count){}
    void hit(Hit hit)throws Exception{}
    final Map<UUID,Long> next=new HashMap<>();
    boolean valid(Player p){return !lobby&&p!=null&&can(p)&&(p.getGameMode()==GameMode.SURVIVAL||p.getGameMode()==GameMode.ADVENTURE);}
    void emit(Player p,String type,String item,String place){
        if(lobby||id.equals("pvpquests")||!valid(p))return;
        long now=System.currentTimeMillis();
        if(next.getOrDefault(p.getUniqueId(),0L)>now)return;
        next.put(p.getUniqueId(),now+90);
        Hit h=new Hit(uid(p),type,item,1);
        work(()->{
            if(place!=null&&db.exec("DELETE FROM flags WHERE id=? AND until_ms>?",place,now)>0)return;
            hit(h);
        });
    }
    @EventHandler public void clear(PlayerQuitEvent e){next.remove(e.getPlayer().getUniqueId());}
    static String key(Block b){return "placed:"+b.getWorld().getUID()+":"+b.getX()+":"+b.getY()+":"+b.getZ();}
    static String category(Material m){
        String n=m.name();
        if(n.endsWith("_LOG")||n.endsWith("_STEM")||n.endsWith("_WOOD"))return "woodcutting";
        if(n.endsWith("_ORE")||Set.of("ANCIENT_DEBRIS","STONE","DEEPSLATE","NETHERRACK","END_STONE","SAND","GRAVEL","CLAY","OBSIDIAN","BLACKSTONE").contains(n))return "mining";
        return "";
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void place(BlockPlaceEvent e){
        if(lobby||id.equals("pvpquests")||category(e.getBlock().getType()).isEmpty())return;
        String pos=key(e.getBlock());
        work(()->db.first(pos,2592000000L));
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void mine(BlockBreakEvent e){
        var b=e.getBlock();String type=category(b.getType());
        if(!e.isDropItems())return;
        if(b.getBlockData() instanceof Ageable crop){
            if(crop.getAge()!=crop.getMaximumAge())return;
            type="farming";
        }
        if(!type.isEmpty())emit(e.getPlayer(),type,b.getType().name(),key(b));
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void fish(PlayerFishEvent e){
        if(e.getState()==PlayerFishEvent.State.CAUGHT_FISH&&e.getCaught() instanceof Item f)
            emit(e.getPlayer(),"fishing",f.getItemStack().getType().name(),null);
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void spawn(CreatureSpawnEvent e){
        if(lobby||id.equals("pvpquests"))return;
        switch(e.getSpawnReason()){
            case SPAWNER,SPAWNER_EGG,EGG,CUSTOM,COMMAND -> e.getEntity().getPersistentDataContainer().set(new NamespacedKey(this,"no_farm"),PersistentDataType.BYTE,(byte)1);
            default -> {}
        }
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void kill(EntityDeathEvent e){
        LivingEntity victim=e.getEntity();
        if(victim instanceof Monster&&!victim.getPersistentDataContainer().has(new NamespacedKey(this,"no_farm")))
            emit(victim.getKiller(),"combat",victim.getType().name(),null);
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void craft(CraftItemEvent e){
        if(e.getWhoClicked() instanceof Player p&&e.getAction()!=InventoryAction.NOTHING&&e.getCurrentItem()!=null)
            emit(p,"crafting",e.getRecipe().getResult().getType().name(),null);
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void enchant(EnchantItemEvent e){emit(e.getEnchanter(),"enchanting",e.getItem().getType().name(),null);}
    void duel(Player p,Player victim,Db.Task task){
        if(!valid(p)||p==victim||!valid(victim))return;
        String k="duel:"+uid(p)+":"+uid(victim);
        work(()->{if(db.first(k,120000))task.run();});
    }
}
