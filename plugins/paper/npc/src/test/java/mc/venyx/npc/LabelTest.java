package mc.venyx.npc;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class LabelTest {
 @Test void gradient(){
   for(String n:new String[]{"0 online","0/200","0"})assertEquals("<gradient:#95ff65:#00e6ff>0 online</gradient>",Label.format(Label.DEFAULT,n,"?","-"));
   assertEquals("12 online",Label.format("{online} online","12/100","?","-"));
   assertEquals("?",Label.format(Label.DEFAULT,"%bw1058_group_count_Solo%","?","-"));
   assertEquals("offline",Label.format(Label.DEFAULT,"-","?","offline"));
 }
}
