package mc.venyx.cosmetics;

import java.util.*;
import org.bukkit.*;
import org.bukkit.entity.Player;
import static java.lang.Math.*;

final class Art {
 private final Location base;
 private final List<Player> viewers;
 private Art(Player owner){
   base=owner.getLocation();
   viewers=owner.getWorld().getPlayers().stream()
     .filter(v->v.getLocation().distanceSquared(base)<=32*32&&(v==owner||v.canSee(owner))).toList();
 }
 private void point(Particle type,double x,double y,double z){
   for(Player v:viewers)v.spawnParticle(type,base.getX()+x,base.getY()+y,base.getZ()+z,1,0,0,0,0);
 }
 private void dust(int rgb,double x,double y,double z){
   var color=new Particle.DustOptions(Color.fromRGB(rgb),0.95f);
   for(Player v:viewers)v.spawnParticle(Particle.DUST,base.getX()+x,base.getY()+y,base.getZ()+z,1,0,0,0,0,color);
 }
 static void play(Player p,String id,double t){new Art(p).paint(id,t,p.getEyeHeight());}
 private void paint(String id,double t,double eye){
   double yaw=toRadians(base.getYaw()),cx=cos(yaw),sz=sin(yaw);
   switch(id){
     case "flame","sakura","frost","soul","emerald","spark","rainbow" -> {
       Particle type=switch(id){
         case "sakura" -> Particle.CHERRY_LEAVES;
         case "frost" -> Particle.SNOWFLAKE;
         case "soul" -> Particle.SOUL_FIRE_FLAME;
         case "emerald" -> Particle.HAPPY_VILLAGER;
         case "spark" -> Particle.ELECTRIC_SPARK;
         default -> Particle.FLAME;
       };
       for(int i=-1;i<=1;i++){
         double x=sz*.32+cx*i*.17,z=-cx*.32+sz*i*.17,y=id.equals("sakura")?.95:.12;
         if(id.equals("rainbow"))dust(java.awt.Color.HSBtoRGB((float)((t*.32+i*.12)%1),.85f,1)&0xffffff,x,y,z);
         else point(type,x,y,z);
       }
     }
     case "halo" -> {
       for(int i=0;i<10;i++){double a=t+i*PI/5;dust(0xFFD66C,.4*cos(a),eye+.54,.4*sin(a));}
     }
     case "helix" -> {
       for(int i=0;i<9;i++){double a=t*3+i*.72;dust(i%2==0?0x59BCE9:0xDE9CFF,.63*cos(a),.18+i*.22,.63*sin(a));}
     }
     case "hearts" -> {
       for(int i:new int[]{-1,1})point(Particle.HEART,i*.62*cos(t),eye+.28,i*.62*sin(t));
     }
     case "music" -> {
       for(int i=0;i<3;i++){
         double a=t*2+2*PI*i/3;
         for(Player v:viewers)v.spawnParticle(Particle.NOTE,base.getX()+.61*cos(a),base.getY()+eye+.15+.23*sin(a),base.getZ()+.61*sin(a),0,(t*.4+i/3.0)%1,0,0,1);
       }
     }
     case "wings" -> {
       for(int sign:new int[]{-1,1})for(int i=0;i<8;i++){
         double s=i/7.0,w=sign*(.18+s*.83),b=.36+s*(.25+.15*cos(t*4));
         dust(i%2==0?0x8EEBFF:0xFFFFFF,cx*w+sz*b,eye-.69+s*1.12-.2*sin(PI*s),sz*w-cx*b);
       }
     }
     case "gadget","bloom","nova","pulse" -> {
       for(int i=0;i<32;i++){
         double a=i*PI/16;
         if(id.equals("nova")){
           double h=1-2*(i+.5)/32,r=sqrt(1-h*h);
           point(Particle.FIREWORK,1.3*r*cos(i*2.4),1.35+h,1.3*r*sin(i*2.4));
         }else if(id.equals("pulse")){
           point(Particle.SNOWFLAKE,1.55*cos(a),.28+.18*sin(4*a),1.55*sin(a));
           dust(0x59BCE9,.92*cos(a),.26,.92*sin(a));
         }else if(id.equals("bloom")){
           double r=.96+.54*cos(5*a);
           dust(0xFF88B4,r*cos(a),.55,r*sin(a));
           if(i%3==0)point(Particle.CHERRY_LEAVES,r*cos(a),1.38,r*sin(a));
         }else point(Particle.END_ROD,cos(a),1,sin(a));
       }
     }
   }
 }
}
