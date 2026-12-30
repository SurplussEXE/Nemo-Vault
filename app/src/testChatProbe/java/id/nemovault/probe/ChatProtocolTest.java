package id.nemovault.probe;
import org.json.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class ChatProtocolTest {
    @Test public void gateRequiresConfirmedIsolation() throws Exception {
        JSONObject good = new JSONObject("{\"isolatedDynamicTools\":true,\"approvalPolicy\":\"never\",\"sandbox\":{\"type\":\"readOnly\",\"networkAccess\":false},\"thread\":{\"id\":\"t\"}}");
        assertEquals("t",ChatProtocol.verifiedThread(good));
        good.remove("isolatedDynamicTools");
        try{ChatProtocol.verifiedThread(good);fail("missing isolation must block");}catch(java.io.IOException expected){}
        JSONObject p=ChatProtocol.startParams("actual-model","/private");
        assertTrue(p.getBoolean("isolatedDynamicTools"));assertTrue(p.getBoolean("ephemeral"));
        assertEquals(0,p.getJSONArray("dynamicTools").length());assertEquals(0,p.getJSONArray("environments").length());
    }
    @Test public void deltaAndCompletedItemDoNotDuplicate() throws Exception {
        ChatProtocol.Stream s=new ChatProtocol.Stream("t");
        s.onEvent(new JSONObject("{\"method\":\"turn/started\",\"params\":{\"threadId\":\"t\",\"turn\":{\"id\":\"u\"}}}"));
        s.onEvent(new JSONObject("{\"method\":\"item/agentMessage/delta\",\"params\":{\"threadId\":\"t\",\"turnId\":\"u\",\"itemId\":\"a\",\"delta\":\"Hel\"}}"));
        s.onEvent(new JSONObject("{\"method\":\"item/agentMessage/delta\",\"params\":{\"threadId\":\"t\",\"turnId\":\"u\",\"itemId\":\"a\",\"delta\":\"lo\"}}"));
        s.onEvent(new JSONObject("{\"method\":\"item/completed\",\"params\":{\"threadId\":\"t\",\"turnId\":\"u\",\"item\":{\"type\":\"agentMessage\",\"id\":\"a\",\"text\":\"Hello\"}}}"));
        s.onEvent(new JSONObject("{\"method\":\"turn/completed\",\"params\":{\"threadId\":\"t\",\"turn\":{\"id\":\"u\",\"status\":\"completed\",\"items\":[]}}}"));
        assertEquals("Hello",s.text());assertTrue(s.done());assertEquals("completed",s.status);
    }
    @Test public void ignoresForeignThreadAndRejectsToolEvent() throws Exception {
        ChatProtocol.Stream s=new ChatProtocol.Stream("t");
        s.onEvent(new JSONObject("{\"method\":\"item/agentMessage/delta\",\"params\":{\"threadId\":\"other\",\"turnId\":\"u\",\"itemId\":\"x\",\"delta\":\"private\"}}"));
        assertEquals("",s.text());
        try{s.onEvent(new JSONObject("{\"method\":\"item/started\",\"params\":{\"threadId\":\"t\",\"turnId\":\"u\",\"item\":{\"type\":\"commandExecution\",\"id\":\"a\"}}}"));fail("tool must block");}
        catch(java.io.IOException expected){}
    }
}
