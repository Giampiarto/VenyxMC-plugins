package mc.venyx.collections;
final class SkillsHook {
    static void bonus(org.bukkit.entity.Player p,String type){
        if(org.bukkit.Bukkit.getPluginManager().getPlugin("VenyxSkills") instanceof mc.venyx.skills.Main m)m.awardExperience(p,type,3);
    }
}
