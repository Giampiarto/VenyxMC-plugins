package mc.venyx.tutorial;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.sql.*;
import java.util.*;
import mc.venyx.storage.Store;
class ProgressTest {
 @Test void skipAndRepeat()throws Exception{
   try(var c=DriverManager.getConnection("jdbc:h2:mem:test;MODE=MariaDB")){
     Store.migrate(c);UUID u=UUID.randomUUID();
     Progress.save(c,u,"A","bw",3,3,true);assertFalse(Store.read(c,u).containsKey("won.bw"));
     for(int i=0;i<2;i++){Progress.save(c,u,"A","bw",0,3,false);Progress.save(c,u,"A","bw",3,3,false);}
     assertEquals(1L,Store.read(c,u).get("won.bw"));assertFalse(Store.read(c,u).containsKey("won.smp"));
   }
 }
}
