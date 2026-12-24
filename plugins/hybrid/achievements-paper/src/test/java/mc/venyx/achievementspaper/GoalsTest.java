package mc.venyx.achievementspaper;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.sql.*;
import java.util.*;
import mc.venyx.storage.Store;
class GoalsTest {
 @Test void once()throws Exception{
   try(var c=DriverManager.getConnection("jdbc:h2:mem:test;MODE=MariaDB")){
     Store.migrate(c);UUID u=UUID.randomUUID();
     assertFalse(Goals.update(c,u,"A","kill",1,2,false));assertTrue(Goals.update(c,u,"A","kill",1,2,false));
     assertFalse(Goals.update(c,u,"A","kill",2,2,false));assertTrue(Goals.update(c,u,"A","level",10,10,true));
     assertFalse(Goals.update(c,u,"A","level",8,10,true));assertEquals(2L,Store.read(c,u).get("completed"));
   }
 }
}
