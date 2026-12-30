package id.nemovault.probe;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;
import org.json.*;

public class WorkspacePolicyTest{
    @Test public void scopedBackupRoundtrip()throws Exception{
        String owner="a".repeat(64);BrainPolicy.Memory m=new BrainPolicy.Memory();m.title="Test";m.body="turquoise";m.pinned=true;m.locked=true;m.created=1;m.updated=2;
        String json=BrainTransfer.encode(owner,Arrays.asList(m));
        List<BrainPolicy.Memory> rows=BrainTransfer.decode(owner,json);assertEquals(1,rows.size());assertTrue(rows.get(0).pinned);assertTrue(rows.get(0).locked);assertEquals("turquoise",rows.get(0).body);
        try{BrainTransfer.decode("b".repeat(64),json);fail();}catch(IllegalArgumentException expected){}
    }
    @Test public void modelParentAndScriptConstraints()throws Exception{
        JSONObject model=RuPolicy.modelArgs(new JSONObject().put("name","TestModel"));assertEquals("Model",model.getString("class"));
        JSONObject args=new JSONObject().put("name","TestPart").put("parent","#abcdef").put("position",new JSONArray(Arrays.asList(0,5,0))).put("size",new JSONArray(Arrays.asList(2,2,2))).put("color",new JSONArray(Arrays.asList(1,0,0)));
        assertEquals("#abcdef",RuPolicy.createArgs(args).getString("parent"));
        JSONObject source=RuPolicy.sourceArgs(new JSONObject().put("id","#abcdef").put("source","return 42"));assertEquals("return 42",source.getString("source"));
        try{RuPolicy.sourceArgs(new JSONObject().put("id","ServerScriptService.A").put("source","return 42"));fail();}catch(IllegalArgumentException expected){}
        assertFalse(RuPolicy.scriptPath("Lighting.Script"));assertTrue(RuPolicy.scriptPath("ServerScriptService.Script"));
    }
    @Test public void serverCapabilitiesRestrictTools()throws Exception{
        assertEquals(1,RuPolicy.specs(false,new HashSet<>()).length());
        assertEquals(3,RuPolicy.specs(true,new HashSet<>(Arrays.asList("create_instance"))).length());
    }
}
