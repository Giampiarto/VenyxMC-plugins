package mc.venyx.proxy;
import java.nio.file.*;
import java.util.*;
import com.velocitypowered.api.proxy.Player;
import org.yaml.snakeyaml.*;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import net.kyori.adventure.text.*;
import net.kyori.adventure.text.minimessage.MiniMessage;

public final class Settings {
 private final Map<String,Object> data;
 public Settings(Path dir,Class<?> owner) throws Exception {
   Files.createDirectories(dir);
   Path f=dir.resolve("config.yml");
   if(Files.notExists(f))try(var in=owner.getResourceAsStream("/config.yml")){Files.copy(in,f);}
   try(var in=Files.newInputStream(f)){data=new Yaml(new SafeConstructor(new LoaderOptions())).load(in);}
 }
 public String get(String key){return Objects.requireNonNull(data.get(key),key).toString();}
 public int limit(String key,int max){int n=Integer.parseInt(get(key));if(n<1||n>max)throw new IllegalArgumentException(key);return n;}
 public Set<String> targets(){return Set.copyOf(Arrays.asList(get("servers").split(", *")));}
 public boolean allowed(Player p,String action){return p.hasPermission(get("permission")+"."+action);}
 public String lang(Player p){return "auto".equals(get("language"))?("en".equals(p.getEffectiveLocale()==null?"":p.getEffectiveLocale().getLanguage())?"en":"it"):get("language");}
 public void send(Player p,String key,String detail){
   p.sendMessage(MiniMessage.miniMessage().deserialize(get("prefix")+get(lang(p)+"-"+key)).append(Component.text(detail)));
 }
}
