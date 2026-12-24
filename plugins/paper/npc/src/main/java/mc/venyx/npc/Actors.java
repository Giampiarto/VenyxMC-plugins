package mc.venyx.npc;
import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.*;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.*;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import com.github.retrooper.packetevents.protocol.entity.data.*;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientInteractEntity;
import com.github.retrooper.packetevents.wrapper.play.server.*;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerTeams.*;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.player.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;

final class Actors implements Main.Source,Listener {
 private static final AtomicInteger NEXT=new AtomicInteger(1900000000);
 private final Main owner;
 private final Map<Integer,Actor> actors=new HashMap<>();
 private final Map<Integer,Integer> ids=new ConcurrentHashMap<>();
 private final Set<UUID> queued=ConcurrentHashMap.newKeySet();
 private final PacketListenerAbstract handler;
 private final class Actor {
   final int id,entity=NEXT.getAndDecrement();
   final UUID uuid=UUID.randomUUID();
   final String name="vn"+uuid.toString().replace("-","").substring(0,12);
   final Set<UUID> seen=new HashSet<>();
   final String title;
   final Location pos;
   TextDisplay label;
   List<TextureProperty> skin=List.of();
   Actor(int id,Route r){
     this.id=id;title=r.title();var cfg=owner.getConfig().getConfigurationSection("routes."+id);
     var w=cfg.contains("world")?Bukkit.getWorld(cfg.getString("world")):Bukkit.getWorlds().getFirst();
     pos=cfg.getLocation("position",new Location(w,cfg.getDouble("x"),cfg.getDouble("y"),cfg.getDouble("z"),(float)cfg.getDouble("yaw"),0));
     if(pos.getWorld()==null||(!cfg.contains("position")&&!cfg.contains("x")))throw new IllegalArgumentException("Posizione NPC "+id);
     String player=cfg.getString("skin","");
     if(player.matches("[a-zA-Z0-9_]{1,16}"))Bukkit.createProfile(player).update().thenAccept(profile->{
       var properties=profile.getProperties().stream().filter(v->v.getName().equals("textures")).map(v->new TextureProperty(v.getName(),v.getValue(),v.getSignature())).toList();
       if(owner.isEnabled()&&!properties.isEmpty())Bukkit.getScheduler().runTask(owner,()->{skin=properties;clear();});
     }).exceptionally(ex->{owner.getLogger().warning("Skin non disponibile per NPC "+id);return null;});
   }
   void show(Player p){
     var pm=PacketEvents.getAPI().getPlayerManager();
     var empty=Component.empty();
     var info=new ScoreBoardTeamInfo(empty,empty,empty,NameTagVisibility.NEVER,CollisionRule.NEVER,NamedTextColor.WHITE,OptionData.NONE);
     pm.sendPacket(p,new WrapperPlayServerTeams(name,TeamMode.CREATE,info,List.of(name)));
     var profile=new UserProfile(uuid,name,new ArrayList<>(skin));
     var data=new WrapperPlayServerPlayerInfoUpdate.PlayerInfo(profile,false,0,GameMode.SURVIVAL,null,null);
     pm.sendPacket(p,new WrapperPlayServerPlayerInfoUpdate(EnumSet.of(WrapperPlayServerPlayerInfoUpdate.Action.ADD_PLAYER,WrapperPlayServerPlayerInfoUpdate.Action.UPDATE_LISTED),data));
     pm.sendPacket(p,new WrapperPlayServerSpawnEntity(entity,Optional.of(uuid),EntityTypes.PLAYER,new Vector3d(pos.getX(),pos.getY(),pos.getZ()),0,pos.getYaw(),pos.getYaw(),0,Optional.empty()));
     pm.sendPacket(p,new WrapperPlayServerEntityMetadata(entity,List.of(new EntityData<Byte>(17,EntityDataTypes.BYTE,(byte)127))));
   }
   void hide(Player p){
     var pm=PacketEvents.getAPI().getPlayerManager();
     pm.sendPacket(p,new WrapperPlayServerDestroyEntities(entity));
     pm.sendPacket(p,new WrapperPlayServerPlayerInfoRemove(uuid));
     pm.sendPacket(p,new WrapperPlayServerTeams(name,TeamMode.REMOVE,(ScoreBoardTeamInfo)null,List.of()));
   }
   void clear(){
     for(UUID u:seen){Player p=Bukkit.getPlayer(u);if(p!=null)hide(p);}seen.clear();
     if(label!=null){label.remove();label=null;}
   }
   void tick(){
     if(!pos.getWorld().isChunkLoaded(pos.getBlockX()>>4,pos.getBlockZ()>>4)){clear();return;}
     if(label==null||!label.isValid())label=pos.getWorld().spawn(pos.clone().add(0,2.1,0),TextDisplay.class,d->{
       d.setPersistent(false);d.setBillboard(Display.Billboard.CENTER);d.setShadowed(true);d.setBackgroundColor(org.bukkit.Color.fromARGB(0));d.setViewRange(0.5f);
       d.text(MiniMessage.miniMessage().deserialize(title));
     });
     for(Player p:Bukkit.getOnlinePlayers()){
       UUID u=p.getUniqueId();
       if(p.getWorld()!=pos.getWorld()||p.getLocation().distanceSquared(pos)>1024){if(seen.remove(u))hide(p);continue;}
       if(seen.add(u))show(p);
       var look=pos.clone();
       if(p.getLocation().distanceSquared(pos)<64)look.setDirection(p.getEyeLocation().toVector().subtract(pos.toVector()).subtract(new org.bukkit.util.Vector(0,1.62,0)));
       var pm=PacketEvents.getAPI().getPlayerManager();
       pm.sendPacket(p,new WrapperPlayServerEntityHeadLook(entity,look.getYaw()));
       pm.sendPacket(p,new WrapperPlayServerEntityRotation(entity,look.getYaw(),look.getPitch(),true));
     }
   }
 }
 Actors(Main plugin,Map<Integer,Route> routes){
   owner=plugin;
   routes.forEach((id,r)->{Actor a=new Actor(id,r);actors.put(id,a);ids.put(a.entity,id);});
   handler=new PacketListenerAbstract(){
     public void onPacketReceive(PacketReceiveEvent e){
       if(e.getPacketType()!=PacketType.Play.Client.INTERACT_ENTITY)return;
       var hit=new WrapperPlayClientInteractEntity(e);Integer id=ids.get(hit.getEntityId());if(id==null)return;
       e.setCancelled(true);
       if(hit.getAction()==WrapperPlayClientInteractEntity.InteractAction.ATTACK||!(e.getPlayer() instanceof Player p))return;
       UUID u=e.getUser().getUUID();if(u==null||!queued.add(u)||!plugin.isEnabled())return;
       Bukkit.getScheduler().runTask(plugin,()->{
         queued.remove(u);Actor a=actors.get(id);
         if(p.isOnline()&&a.seen.contains(u)&&a.pos.getWorld()==p.getWorld()&&a.pos.distanceSquared(p.getLocation())<=25)plugin.activate(p,id);
       });
     }
   };
   PacketEvents.getAPI().getEventManager().registerListener(handler);
   Bukkit.getPluginManager().registerEvents(this,plugin);
   Bukkit.getScheduler().runTaskTimer(plugin,()->actors.values().forEach(Actor::tick),20,10);
 }
 @EventHandler public void quit(PlayerQuitEvent e){actors.values().forEach(a->a.seen.remove(e.getPlayer().getUniqueId()));}
 @EventHandler public void respawn(PlayerRespawnEvent e){for(Actor a:actors.values())if(a.seen.remove(e.getPlayer().getUniqueId()))a.hide(e.getPlayer());}
 @EventHandler public void world(PlayerChangedWorldEvent e){for(Actor a:actors.values())if(a.seen.remove(e.getPlayer().getUniqueId()))a.hide(e.getPlayer());}
 public Location location(int id){return actors.get(id).pos;}
 public void close(){PacketEvents.getAPI().getEventManager().unregisterListener(handler);actors.values().forEach(Actor::clear);}
}
