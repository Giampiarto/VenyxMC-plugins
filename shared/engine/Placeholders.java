package mc.venyx.engine;
import org.bukkit.OfflinePlayer;
final class Placeholders extends me.clip.placeholderapi.expansion.PlaceholderExpansion {
    final Base owner;
    Placeholders(Base owner){this.owner=owner;}
    public String getIdentifier(){return "venyx"+owner.id;}
    public String getAuthor(){return "Venyx";}
    public String getVersion(){return "1.0.0";}
    public boolean persist(){return true;}
    public String onRequest(OfflinePlayer p,String key){
        return p==null?"":owner.values.getOrDefault(p.getUniqueId()+":"+key,"");
    }
}
