package id.nemovault.probe;
import org.junit.Test;
import static org.junit.Assert.*;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;

public class RuPolicyTest {
    private JSONArray vec(double x,double y,double z)throws Exception{return new JSONArray().put(x).put(y).put(z);}
    private JSONObject args()throws Exception{return new JSONObject().put("name","NemoTest").put("position",vec(0,5,0)).put("size",vec(4,2,4)).put("color",vec(1,.5,0));}
    @Test public void constrainedPart()throws Exception{
        JSONObject a=RuPolicy.createArgs(args());assertEquals("Workspace",a.getString("parent"));assertEquals("Part",a.getString("class"));assertTrue(a.getJSONObject("properties").getBoolean("Anchored"));
        for(JSONObject bad:new JSONObject[]{args().put("parent","ServerScriptService"),args().put("size",vec(0,1,1)),args().put("name","X.Y"),args().put("color",vec(1,2,0))}){
            try{RuPolicy.createArgs(bad);fail();}catch(IllegalArgumentException expected){}
        }
    }
    @Test public void endpointsMustBeHttpsAndNoEmbeddedCredentials()throws Exception{
        assertEquals("example.com",RuPolicy.endpoint("https://example.com/__mcp/a").getHost());
        for(String s:new String[]{"http://example.com/mcp","https://user:pass@example.com/mcp","https://example.com/mcp?token=secret","https://example.com"}){
            try{RuPolicy.endpoint(s);fail(s);}catch(IllegalArgumentException expected){}
        }
    }
    @Test public void targetIdentityAndWriteGate()throws Exception{
        JSONObject info=new JSONObject().put("title","Baseplate").put("platform","android").put("pid",22).put("mode","edit").put("loading",false);
        JSONObject tree=new JSONObject().put("items",new JSONArray().put(new JSONObject().put("class","Workspace").put("path","Workspace").put("id","id:1")));
        JSONObject a=RuPolicy.target(info,tree),b=RuPolicy.target(info,tree);assertTrue(RuPolicy.same(a,b));assertTrue(RuPolicy.writable(a));
        b.put("workspaceId","id:2");assertFalse(RuPolicy.same(a,b));b.put("teamCreate","connected");assertFalse(RuPolicy.writable(b));a.put("mode","play");assertFalse(RuPolicy.writable(a));
    }
    @Test public void sseMatchesCorrectRpc()throws Exception{
        String s="event: message\ndata: {\"jsonrpc\":\"2.0\",\"id\":2,\"result\":{}}\n\nevent: message\ndata: {\"jsonrpc\":\"2.0\",\"id\":3,\"result\":{\"ok\":true}}\n\n";
        JSONObject r=RuClient.sse(new ByteArrayInputStream(s.getBytes(StandardCharsets.UTF_8)),3);assertTrue(r.getJSONObject("result").getBoolean("ok"));
    }
    @Test public void registeredToolsAreNarrow()throws Exception{
        assertEquals(1,RuPolicy.specs(false).length());assertEquals(2,RuPolicy.specs(true).length());assertFalse(RuPolicy.known("shell"));
        assertTrue(RuPolicy.result(true,"done").getJSONArray("contentItems").getJSONObject(0).getString("type").equals("inputText"));
    }
}
