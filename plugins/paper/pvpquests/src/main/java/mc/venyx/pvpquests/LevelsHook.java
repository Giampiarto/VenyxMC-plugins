package mc.venyx.pvpquests;
final class LevelsHook {
    static String value(Base plugin,String u){
        if(org.bukkit.Bukkit.getPluginManager().getPlugin("VenyxLevels") instanceof mc.venyx.levelspaper.Main levels)
            levels.profile(java.util.UUID.fromString(u)).thenAccept(m->plugin.main(()->plugin.values.put(u+":level","|Livello rete • "+levels.level(m.getOrDefault("xp",0L)))));
        return plugin.values.getOrDefault(u+":level","");
    }
}
