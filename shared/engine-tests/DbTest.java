package mc.venyx.engine;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.time.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;

class DbTest {
    @TempDir Path temp;
    @Test void resets(){
        var d=LocalDate.of(2026,1,1);
        assertEquals("week.2025-12-29",Db.period("week",d));
        assertEquals("month.2026-01-01",Db.period("month",d.plusDays(14)));
        assertNotEquals(Db.period("day",d),Db.period("day",d.plusDays(1)));
    }
    @Test void restartAndRollback()throws Exception{
        var f=temp.resolve("test.sqlite");
        try(Db db=new Db(f)){
            db.atomic(()->db.add("user","key",4));
            assertThrows(IllegalStateException.class,()->db.atomic(()->{
                db.add("user","key",12);throw new IllegalStateException();
            }));
        }
        try(Db db=new Db(f)){assertEquals(4,db.get("user","key"));}
    }
    @Test void twoServers()throws Exception{
        var f=temp.resolve("db.sqlite");
        try(Db a=new Db(f);Db b=new Db(f);var threads=Executors.newFixedThreadPool(2)){
            var one=threads.submit(()->{for(int i=0;i<80;i++)a.atomic(()->a.add("user","key",1));return true;});
            var two=threads.submit(()->{for(int i=0;i<80;i++)b.atomic(()->b.add("user","key",1));return true;});
            assertTrue(one.get(15,TimeUnit.SECONDS));assertTrue(two.get(15,TimeUnit.SECONDS));
            assertEquals(160,b.get("user","key"));
            assertTrue(a.award("user","A",10));assertFalse(b.award("user","A",10));
            assertTrue(b.first("target",30000));assertFalse(a.first("target",30000));
        }
    }
}
