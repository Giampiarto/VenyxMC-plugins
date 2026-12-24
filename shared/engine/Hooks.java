package mc.venyx.engine;
import org.bukkit.*;
import org.bukkit.entity.Player;
final class Hooks {
    static boolean vault(Player p,int amount){
        var service=Bukkit.getServicesManager().getRegistration(net.milkbowl.vault.economy.Economy.class);
        return service!=null&&service.getProvider().depositPlayer(p,amount).transactionSuccess();
    }
    static void progress(Player p,String action){
        var plugin=Bukkit.getPluginManager().getPlugin("VenyxAchievements");
        if(plugin instanceof mc.venyx.achievementspaper.Main a&&a.isEnabled())a.record(p,action,1);
    }
    static void effect(Player p){
        var plugin=Bukkit.getPluginManager().getPlugin("VenyxCosmetics");
        if(plugin instanceof mc.venyx.cosmetics.Main a&&a.isEnabled())a.victory(p);
    }
}
