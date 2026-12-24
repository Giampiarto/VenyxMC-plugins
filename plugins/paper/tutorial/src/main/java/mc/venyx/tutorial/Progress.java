package mc.venyx.tutorial;
import mc.venyx.storage.Store;
import java.sql.*;
import java.util.UUID;
final class Progress {
 static void save(Connection c,UUID u,String name,String mode,int next,int size,boolean skip)throws SQLException{
   if(next<0||next>size||size<1)throw new IllegalArgumentException();
   Store.write(c,u,name,"step."+mode,skip?size:next,"set");
   if(!skip&&next==size)Store.write(c,u,name,"won."+mode,1,"max");
 }
}
