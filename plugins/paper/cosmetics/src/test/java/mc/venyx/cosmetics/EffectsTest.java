package mc.venyx.cosmetics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class EffectsTest {
 @Test void competitive(){long m=Effects.bit("hat")|Effects.bit("flame");assertTrue(Effects.visible(m,"hat",true,false));assertFalse(Effects.visible(m,"hat",true,true));assertFalse(Effects.visible(m,"flame",false,false));assertFalse(Effects.visible(m,"kill",true,false));}
}
