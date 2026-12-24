package mc.venyx.achievementspaper;
import java.sql.*;
import java.util.*;
import mc.venyx.storage.Store;
final class Goals {
 static boolean update(Connection c,UUID id,String name,String goal,long amount,int target,boolean absolute)throws SQLException{
   if(target<=0||amount<1)throw new IllegalArgumentException();
   String k="goal."+goal,done="done."+goal;
   Store.write(c,id,name,k,amount,absolute?"max":"add");
   var m=Store.read(c,id);
   if(m.containsKey(done)||m.get(k)<target)return false;
   Store.write(c,id,name,done,1,"set");
   Store.write(c,id,name,"completed",1,"add");return true;
 }
}
