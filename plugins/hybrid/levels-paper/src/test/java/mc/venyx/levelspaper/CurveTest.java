package mc.venyx.levelspaper;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class CurveTest {
 @Test void thresholds(){assertEquals(1,Curve.level(99,100,100,20));assertEquals(2,Curve.level(100,100,100,20));assertEquals(3,Curve.level(220,100,100,20));assertEquals(100,Curve.level(Long.MAX_VALUE,100,100,20));}
 @Test void afk(){assertFalse(Curve.active(100,0));assertFalse(Curve.active(0,20));assertTrue(Curve.active(20,8));}
}
