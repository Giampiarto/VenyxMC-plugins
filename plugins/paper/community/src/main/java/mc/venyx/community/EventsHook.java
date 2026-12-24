package mc.venyx.community;
final class EventsHook {
    static boolean matches(String kind){
        var plugin=org.bukkit.Bukkit.getPluginManager().getPlugin("VenyxEvents");
        return plugin instanceof mc.venyx.events.Main m&&kind.equals(m.currentEvent());
    }
}
