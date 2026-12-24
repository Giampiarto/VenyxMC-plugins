package mc.venyx.friends;
import java.sql.*;
import java.util.*;
import java.nio.charset.StandardCharsets;

// A single bounded worker serializes all operations for this proxy.
final class Store {
 record Profile(String id,String name,int prefs){
   boolean active(int bit){return (prefs & bit)!=0;}
 }
 static final Map<String,Integer> FLAGS=Map.of("requests",1,"status",2,"join",4,"notify",8);
 final Connection c;
 Store(Connection c){this.c=c;}
 void migrate() throws Exception {
   try(var in=getClass().getResourceAsStream("/V1.sql");var st=c.createStatement()){
     for(String q:new String(in.readAllBytes(),StandardCharsets.UTF_8).split(";"))if(!q.isBlank())st.execute(q);
   }
 }
 PreparedStatement prepare(String sql,Object... args)throws SQLException{
   var q=c.prepareStatement(sql); q.setQueryTimeout(4);
   for(int i=0;i<args.length;i++)q.setObject(i+1,args[i]);
   return q;
 }
 int update(String sql,Object... args)throws SQLException{
   try(var q=prepare(sql,args)){return q.executeUpdate();}
 }
 void seen(String id,String name)throws SQLException{
   if(profile(id)==null)update("INSERT INTO vf_profiles(id,nickname) VALUES(?,?)",id,name);
   else update("UPDATE vf_profiles SET nickname=? WHERE id=?",name,id);
 }
 Profile profile(String id)throws SQLException{
   try(var q=prepare("SELECT nickname,prefs FROM vf_profiles WHERE id=?",id);var r=q.executeQuery()){
     return r.next()?new Profile(id,r.getString(1),r.getInt(2)):null;
   }
 }
 String resolve(String name)throws SQLException{
   try(var q=prepare("SELECT id FROM vf_profiles WHERE LOWER(nickname)=LOWER(?) LIMIT 2",name);var r=q.executeQuery()){
     if(!r.next())return null;String id=r.getString(1);return r.next()?null:id;
   }
 }
 List<Profile> list(String id,String kind)throws SQLException{
   var out=new ArrayList<Profile>();
   try(var q=prepare("SELECT p.id,p.nickname,p.prefs FROM vf_edges e JOIN vf_profiles p ON p.id=e.src WHERE e.dst=? AND e.kind=? AND e.expiry>? ORDER BY p.nickname LIMIT 501",id,kind,System.currentTimeMillis());var r=q.executeQuery()){
     while(r.next())out.add(new Profile(r.getString(1),r.getString(2),r.getInt(3)));
   }return out;
 }
 String edge(String a,String b)throws SQLException{
   try(var q=prepare("SELECT kind FROM vf_edges WHERE src=? AND dst=? AND expiry>?",a,b,System.currentTimeMillis());var r=q.executeQuery()){
     return r.next()?r.getString(1):"";
   }
 }
 boolean toggle(String id,String key)throws SQLException{
   int bit=FLAGS.get(key);int prefs=profile(id).prefs()^bit;
   update("UPDATE vf_profiles SET prefs=? WHERE id=?",prefs,id);return (prefs&bit)!=0;
 }
 void put(String a,String b,String kind,long expiry)throws SQLException{
   update("DELETE FROM vf_edges WHERE src=? AND dst=?",a,b);
   update("INSERT INTO vf_edges VALUES(?,?,?,?)",a,b,kind,expiry);
 }
 boolean change(String op,String a,String b,int max,long ttl)throws SQLException{
   if(b==null||a.equals(b)||profile(b)==null)return false;
   String ab=edge(a,b),ba=edge(b,a);
   if(op.equals("unblock"))return update("DELETE FROM vf_edges WHERE src=? AND dst=? AND kind='B'",a,b)>0;
   if(op.equals("block")){
     update("DELETE FROM vf_edges WHERE src=? AND dst=? AND kind<>'B'",b,a);
     put(a,b,"B",Long.MAX_VALUE);return true;
   }
   if(ab.equals("B")||ba.equals("B"))return false;
   switch(op){
     case "deny":return update("DELETE FROM vf_edges WHERE src=? AND dst=? AND kind='R'",b,a)>0;
     case "remove":
       if(!ab.equals("F"))return false;
       update("DELETE FROM vf_edges WHERE (src=? AND dst=?) OR (src=? AND dst=?)",a,b,b,a);return true;
     case "add":
       if(!ab.isEmpty()||!ba.isEmpty()||!profile(b).active(1)||list(b,"R").size()>=max)return false;
       if(list(a,"F").size()>=max||list(b,"F").size()>=max)return false;
       put(a,b,"R",System.currentTimeMillis()+ttl);return true;
     case "accept":
       if(!ba.equals("R")||list(a,"F").size()>=max||list(b,"F").size()>=max)return false;
       put(a,b,"F",Long.MAX_VALUE);put(b,a,"F",Long.MAX_VALUE);return true;
     case "join":return ab.equals("F")&&profile(b).active(2)&&profile(b).active(4);
     default:return false;
   }
 }
}
