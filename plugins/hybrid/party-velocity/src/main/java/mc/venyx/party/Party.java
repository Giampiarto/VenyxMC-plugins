package mc.venyx.party;
import com.google.inject.Inject;
import com.velocitypowered.api.plugin.annotation.DataDirectory;
import com.velocitypowered.api.proxy.*;
import com.velocitypowered.api.command.SimpleCommand;
import com.velocitypowered.api.proxy.messages.MinecraftChannelIdentifier;
import com.velocitypowered.api.event.*;
import com.velocitypowered.api.event.proxy.ProxyInitializeEvent;
import com.velocitypowered.api.event.connection.*;
import com.velocitypowered.api.event.player.ServerPostConnectEvent;
import mc.venyx.proxy.Settings;
import mc.venyx.wire.Wire;
import java.util.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.TextColor;
import java.util.concurrent.*;
import java.nio.file.Path;
import org.slf4j.Logger;

public final class Party implements SimpleCommand {
 private static final MinecraftChannelIdentifier CHANNEL=MinecraftChannelIdentifier.from(Wire.CHANNEL);
 private final ProxyServer proxy;
 private final Path dir;
 private final Logger log;
 private final Groups groups=new Groups();
 private final Map<UUID,Long> cooldown=new HashMap<>();
 private final Set<String> moving=ConcurrentHashMap.newKeySet();
 private final Map<UUID,String> last=new HashMap<>();
 private final Map<String,String> status=new ConcurrentHashMap<>();
 private void probe(){
   for(String id:cfg.targets())proxy.getServer(id).ifPresentOrElse(server->
     server.ping().orTimeout(3,TimeUnit.SECONDS).whenComplete((ping,err)->{
       String count=err==null?ping.getPlayers().map(n->n.getOnline()+"/"+n.getMax()).orElse("?"):"-";
       status.put(id,count);
     }),()->status.put(id,"-"));
 }
 private Settings cfg;private Wire wire;
 @Inject public Party(ProxyServer p,@DataDirectory Path d,Logger l){proxy=p;dir=d;log=l;}
 @Subscribe public void init(ProxyInitializeEvent e)throws Exception{
   cfg=new Settings(dir,Party.class);
   var key=System.getenv("VENYX_PARTY_KEY");
   if(key!=null)wire=new Wire(key);else log.warn("Bridge Paper disattivato: manca VENYX_PARTY_KEY");
   proxy.getChannelRegistrar().register(CHANNEL);
   if(wire!=null)proxy.getScheduler().buildTask(this,this::probe).repeat(10,TimeUnit.SECONDS).schedule();
   var cm=proxy.getCommandManager();cm.register(cm.metaBuilder("party").aliases("vparty").plugin(this).build(),this);
 }
 public List<UUID> members(UUID u){return groups.members(u);}
 private String name(UUID id){return proxy.getPlayer(id).map(Player::getUsername).orElse("?");}
 private int size(Player p){
   int n=cfg.limit("default-size",64);
   for(String v:cfg.get("sizes").split(",")){int i=Integer.parseInt(v.trim());if(i>n&&i<=64&&cfg.allowed(p,"size."+i))n=i;}
   return n;
 }
 private void sync(UUID id,boolean notify){
   proxy.getPlayer(id).ifPresent(p->{
     var list=members(id);
     if(wire!=null)p.getCurrentServer().ifPresent(c->c.sendPluginMessage(CHANNEL,wire.sign("sync",id,String.join(",",list.stream().map(UUID::toString).toList())+";"+last.getOrDefault(id,"")+";"+String.join(",",status.entrySet().stream().map(x->x.getKey()+"="+x.getValue()).toList()))));
     if(notify)cfg.send(p,list.isEmpty()?"left":"list",String.join(", ",list.stream().map(this::name).toList()));
   });
 }
 @Subscribe public synchronized void connect(ServerPostConnectEvent e){
   UUID id=e.getPlayer().getUniqueId();
   if(e.getPreviousServer()!=null){
     String previous=e.getPreviousServer().getServerInfo().getName();
     if(cfg.targets().contains(previous))last.put(id,previous);
   }
   sync(id,false);
 }
 @Subscribe public synchronized void quit(DisconnectEvent e){
   UUID u=e.getPlayer().getUniqueId();var old=members(u);groups.disconnect(u);cooldown.remove(u);last.remove(u);
   for(UUID v:old)if(!v.equals(u))sync(v,true);
 }
 @Subscribe public synchronized void message(PluginMessageEvent e){
   if(!CHANNEL.equals(e.getIdentifier()))return;
   e.setResult(PluginMessageEvent.ForwardResult.handled());
   if(wire==null||!(e.getSource() instanceof ServerConnection c)||!(e.getTarget() instanceof Player p)||p.getCurrentServer().orElse(null)!=c)return;
   UUID u=p.getUniqueId();
   var dest=wire.read(e.getData(),"go",u);
   if(dest!=null&&ready(p))go(p,dest);
   else if(wire.read(e.getData(),"refresh",u)!=null)sync(u,false);
 }
 private boolean ready(Player p){
   long now=System.currentTimeMillis();Long prev=cooldown.get(p.getUniqueId());
   if(prev!=null&&now-prev<cfg.limit("cooldown-ms",60000))return false;
   cooldown.put(p.getUniqueId(),now);return true;
 }
 private void fail(Player p){cfg.send(p,"error","");}
 private boolean english(Player p){return "en".equals(cfg.lang(p));}
 private String tr(Player p,String it,String en){return english(p)?en:it;}
 private Component text(String s,int color){return Component.text(s,TextColor.color(color));}
 private Component prefix(){return text("Party ",0x59BCE9).append(text("› ",0xF3D16C));}
 private void tip(Player p,String it,String en){p.sendMessage(prefix().append(text(tr(p,it,en),0xEEEEEE)));}
 private boolean allowed(Player p,String op){
   return op.equals("help")||cfg.allowed(p,op.equals("decline")?"accept":op)
     &&(!op.equals("invite")||groups.leader(p.getUniqueId())||cfg.allowed(p,"create"));
 }
 private boolean possible(Player p,String op){
   UUID u=p.getUniqueId();
   return Actions.available(op,!members(u).isEmpty(),groups.leader(u),groups.inviter(u).isPresent())&&allowed(p,op);
 }
 private String command(Player p,String op){return "/party "+Actions.label(op,english(p));}
 private Component button(Player p,String label,String cmd,boolean run,int color){
   return text("["+label+"]",color).clickEvent(run?ClickEvent.runCommand(cmd):ClickEvent.suggestCommand(cmd))
     .hoverEvent(HoverEvent.showText(Component.text(cmd)));
 }
 private void help(Player p){
   UUID u=p.getUniqueId();var ids=members(u);
   Component head=prefix().append(text(ids.isEmpty()?tr(p,"Nessun gruppo","No party"):
     tr(p,"Capo · ","Leader · ")+name(ids.getFirst())+"  •  "+ids.size()+" "+tr(p,"nel gruppo","in party"),0xFFFFFF));
   p.sendMessage(head);
   if(groups.inviter(u).isPresent())tip(p,"Invito da "+name(groups.inviter(u).orElse(u)),"Invite from "+name(groups.inviter(u).orElse(u)));
   var it=List.of("Crea un gruppo","Invita un giocatore","Accetta l’invito","Rifiuta l’invito","Vedi i membri","Scrivi al gruppo","Cambia modalità","Passa il comando","Rimuovi un membro","Esci dal gruppo","Sciogli il gruppo");
   var en=List.of("Create a party","Invite a player","Accept invitation","Decline invitation","Show members","Message the party","Switch server","Transfer leadership","Remove a member","Leave party","Disband party");
   for(int i=0;i<it.size();i++){
     String op=Actions.EN.get(i);if(!possible(p,op))continue;
     String cmd=command(p,op);
     boolean args=Set.of("invite","promote","kick","go","chat").contains(op);
     p.sendMessage(button(p,cmd,cmd+(args?" ":""),op.equals("list"),i>=9?0xE36B5D:0x59BCE9)
       .append(text("  "+(english(p)?en:it).get(i),0xCCCCCC)));
   }
   tip(p,"Clicca un comando e premi TAB per completarlo.","Click a command and press TAB to complete it.");
 }
 @Override public synchronized List<String> suggest(Invocation inv){
   if(!(inv.source() instanceof Player p)||cfg==null)return List.of();
   var a=inv.arguments();UUID u=p.getUniqueId();List<String> choices=new ArrayList<>();
   if(a.length<2){
     String partial=a.length==0?"":a[0];
     for(String op:Actions.EN)if(possible(p,op)){
       choices.add(Actions.label(op,english(p)));
       if(!partial.isEmpty())choices.add(Actions.label(op,!english(p)));
     }
     return Actions.filter(choices,partial);
   }
   String op=Actions.op(a[0]);
   if(a.length!=2||!possible(p,op))return List.of();
   switch(op){
     case "go" -> choices.addAll(cfg.targets());
     case "accept" -> groups.inviter(u).flatMap(proxy::getPlayer).ifPresent(x->choices.add(x.getUsername()));
     case "kick","promote" -> members(u).stream().filter(x->!x.equals(u)).map(proxy::getPlayer).flatMap(Optional::stream).forEach(x->choices.add(x.getUsername()));
     case "invite" -> {
       for(Player t:proxy.getAllPlayers())if(!t.getUniqueId().equals(u)&&members(t.getUniqueId()).isEmpty()
         &&(!t.hasPermission("venyx.party.hidden")||p.hasPermission("venyx.party.seehidden")))choices.add(t.getUsername());
     }
   }
   return Actions.filter(choices,a[1]);
 }
 @Override public synchronized void execute(Invocation inv){
   if(!(inv.source() instanceof Player p))return;
   var args=inv.arguments();UUID u=p.getUniqueId();
   String op=args.length==0?"help":Actions.op(args[0]);
   if(op.equals("help")||!Actions.EN.contains(op)){help(p);return;}
   if(!allowed(p,op)){tip(p,"Non hai il permesso per questo comando.","You lack permission for this command.");return;}
   var before=members(u);
   if(!possible(p,op)){
     if(op.equals("accept")||op.equals("decline"))tip(p,"Non hai inviti attivi.","No active invitations.");
     else if(op.equals("create"))tip(p,"Sei già in un gruppo.","Already in a party.");
     else if(before.isEmpty())tip(p,"Invita qualcuno con /party invita Nome.","Invite someone with /party invite Name.");
     else tip(p,"Solo il capo può farlo.","Only the leader can do that.");
     return;
   }
   if(op.equals("decline")&&args.length==2){
     if(!name(groups.inviter(u).orElse(u)).equalsIgnoreCase(args[1])){tip(p,"Invito non più valido.","Invite no longer valid.");return;}
     args=new String[]{op};
   }
   if(op.equals("accept")&&args.length==1)args=new String[]{op,name(groups.inviter(u).orElse(u))};
   boolean named=Set.of("accept","kick","promote","invite").contains(op);
   if(op.equals("chat")?args.length<2:args.length!=(named||op.equals("go")?2:1)){
     String suffix=named?tr(p," Nome"," Name"):op.equals("go")?tr(p," modalità"," server"):op.equals("chat")?tr(p," messaggio"," message"):"";
     p.sendMessage(prefix().append(button(p,command(p,op)+suffix,command(p,op)+(suffix.isEmpty()?"":" "),false,0xF3D16C)));return;
   }
   if(op.equals("list")){sync(u,true);return;}
   if(!ready(p)){tip(p,"Aspetta un momento e riprova.","Wait a moment and retry.");return;}
   if(op.equals("decline")){groups.decline(u);tip(p,"Invito rifiutato.","Invitation declined.");return;}
   if(op.equals("chat")){
     String msg=String.join(" ",Arrays.copyOfRange(args,1,args.length));
     if(msg.isBlank()||msg.length()>256){tip(p,"Scrivi da 1 a 256 caratteri.","Use 1 to 256 characters.");return;}
     for(UUID v:before)proxy.getPlayer(v).ifPresent(t->cfg.send(t,"chat",p.getUsername()+" » "+msg));return;
   }
   if(op.equals("go")){go(p,args[1].toLowerCase(Locale.ROOT));return;}
   var target=named?proxy.getPlayer(args[1]).orElse(null):null;
   UUID other=target==null?null:target.getUniqueId();
   if(named&&target==null){tip(p,"Giocatore non online.","Player is offline.");return;}
   if(u.equals(other)){tip(p,"Scegli un altro giocatore.","Choose a different player.");return;}
   int max=size(op.equals("accept")?target:p);
   if(op.equals("invite")){
     if(!members(other).isEmpty()){tip(p,"È già in un gruppo.","Already in a party.");return;}
     if(groups.inviter(other).isPresent()){tip(p,"Ha già un invito in attesa.","Already has a pending invite.");return;}
     if(before.size()>=max||max<2){tip(p,"Gruppo pieno.","Party full.");return;}
   }
   if(!groups.change(op,u,other,max,cfg.limit("invite-seconds",600)*1000L)){
     if(op.equals("accept"))tip(p,"Invito scaduto, capo errato o gruppo pieno.","Invite expired, wrong leader or full party.");
     else if(named)tip(p,"Giocatore fuori dal gruppo.","Not a member of this party.");
     else fail(p);
     return;
   }
   if(op.equals("invite")){
     int ttl=cfg.limit("invite-seconds",600);
     tip(p,"Invito inviato a "+name(other)+" per "+ttl+" s.","Invited "+name(other)+" for "+ttl+" s.");
     target.sendMessage(prefix().append(text(p.getUsername()+tr(target," ti invita nel gruppo"," invited you")+" ("+ttl+"s) ",0xFFFFFF))
       .append(button(target,tr(target,"Accetta","Accept"),command(target,"accept")+" "+p.getUsername(),true,0x82EFAD))
       .append(text(" ",0xFFFFFF)).append(button(target,tr(target,"Rifiuta","Decline"),command(target,"decline")+" "+p.getUsername(),true,0xE36B5D)));
     sync(u,false);return;
   }
   var changed=new HashSet<>(before);changed.addAll(members(u));changed.forEach(v->sync(v,true));
 }
 private void go(Player p,String dest){
   UUID u=p.getUniqueId();var snapshot=members(u);
   if(!cfg.targets().contains(dest)){
     String modes=String.join(", ",new TreeSet<>(cfg.targets()));
     tip(p,"Modalità disponibili · "+modes,"Servers · "+modes);return;
   }
   var server=proxy.getServer(dest).orElse(null);
   if(!cfg.allowed(p,"go")||!cfg.targets().contains(dest)||server==null||(!snapshot.isEmpty()&&!groups.leader(u))||!moving.add(dest)){fail(p);return;}
   server.ping().orTimeout(3,TimeUnit.SECONDS).thenCompose(ping->{
     synchronized(this){
       var ids=snapshot.isEmpty()?List.of(u):snapshot;
       var online=ids.stream().map(proxy::getPlayer).flatMap(Optional::stream).toList();
       var pending=online.stream().filter(t->t.getCurrentServer().map(c->!c.getServer().equals(server)).orElse(true)).toList();
       if(!snapshot.equals(members(u))||online.size()!=ids.size()||ping.getPlayers().filter(n->n.getMax()-Math.max(n.getOnline(),server.getPlayersConnected().size())>=pending.size()).isEmpty())throw new IllegalStateException();
       var calls=pending.stream().map(t->t.createConnectionRequest(server).connect().orTimeout(10,TimeUnit.SECONDS)
         .handle((r,err)->err==null&&r.isSuccessful()?"":t.getUsername())).toList();
       return CompletableFuture.allOf(calls.toArray(CompletableFuture[]::new)).thenRun(()->{
         var failed=calls.stream().map(CompletableFuture::join).filter(x->!x.isEmpty()).toList();
         if(!failed.isEmpty())cfg.send(p,"partial",String.join(", ",failed));
       });
     }
   }).whenComplete((ok,error)->{moving.remove(dest);if(error!=null)tip(p,"Server offline, posti insufficienti o gruppo cambiato.","Server offline, not enough slots or party changed.");});
 }
}
