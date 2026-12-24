package mc.venyx.friends;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
import java.sql.*;
class StoreTest {
 Connection c;Store s;
 @BeforeEach void open()throws Exception{
   c=DriverManager.getConnection("jdbc:h2:mem:test;MODE=MariaDB");s=new Store(c);s.migrate();s.migrate();
   s.seen("a","A");s.seen("b",".Bedrock");s.seen("c","C");
 }
 @AfterEach void close()throws Exception{c.close();}
 boolean op(String cmd,String a,String b)throws Exception{return s.change(cmd,a,b,1,60000);}
 @Test void lifecycle()throws Exception{
   assertEquals("b",s.resolve(".bedrock"));assertNull(s.resolve("' OR 1=1 --"));
   assertFalse(op("add","a","a"));assertTrue(op("add","a","b"));assertFalse(op("add","a","b"));
   assertTrue(op("accept","b","a"));assertFalse(op("accept","b","a"));assertEquals("b",s.list("a","F").getFirst().id());
   assertFalse(op("add","c","b"));assertFalse(op("join","a","b"));s.toggle("b","join");assertTrue(op("join","a","b"));
   s.toggle("b","status");assertFalse(op("join","a","b"));assertTrue(op("remove","a","b"));assertTrue(s.list("b","F").isEmpty());
 }
 @Test void blocks()throws Exception{
   op("add","a","b");op("block","b","a");assertFalse(op("accept","b","a"));assertFalse(op("add","a","b"));
   op("block","a","b");op("unblock","b","a");assertFalse(op("add","a","b"));op("unblock","a","b");
   s.toggle("a","requests");assertFalse(op("add","b","a"));s.change("add","a","b",5,-1);assertFalse(op("accept","b","a"));
 }
}
