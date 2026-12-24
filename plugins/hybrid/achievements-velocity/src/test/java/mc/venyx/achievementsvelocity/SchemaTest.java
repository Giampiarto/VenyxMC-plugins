package mc.venyx.achievementsvelocity;
import mc.venyx.storage.Store;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.sql.*;
import java.util.UUID;
class SchemaTest {
 @Test void readAfterUpdate()throws Exception{
   try(var c=DriverManager.getConnection("jdbc:h2:mem:test;MODE=MariaDB")){
     Store.migrate(c);Store.migrate(c);var id=UUID.randomUUID();
     Store.write(c,id,".Player","completed",10,"add");Store.write(c,id,".Player","completed",2,"add");
     assertEquals(12L,Store.read(c,id).get("completed"));assertTrue(Store.read(c,UUID.randomUUID()).isEmpty());
   }
 }
}
