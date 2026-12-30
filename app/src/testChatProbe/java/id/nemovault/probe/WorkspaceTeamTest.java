package id.nemovault.probe;
import org.junit.Test;
import static org.junit.Assert.*;
import org.json.*;
import java.util.*;

public class WorkspaceTeamTest {
    @Test public void scopeAndBudget()throws Exception{
        assertTrue(WorkspacePolicy.allowed("ru_create_part",WorkspacePolicy.DEFAULT,true));
        assertFalse(WorkspacePolicy.allowed("ru_create_part",WorkspacePolicy.DEFAULT,false));
        assertFalse(WorkspacePolicy.allowed("ru_read_script",WorkspacePolicy.DEFAULT,true));
        assertFalse(WorkspacePolicy.allowed("ru_set_script_source",WorkspacePolicy.DEFAULT,true));
        assertEquals(5,WorkspacePolicy.budget(true));assertEquals(12,WorkspacePolicy.budget(false));
        Set<String> server=new HashSet<>(Arrays.asList("get_properties","create_instance","set_source"));
        assertEquals(4,WorkspacePolicy.specs(true,server,WorkspacePolicy.DEFAULT).length());
    }
    @Test public void chainHaltsOnUncertain()throws Exception{
        JSONObject result=new JSONObject().put("state","COMPLETED").put("ruAudit",new JSONArray().put(new JSONObject().put("state","UNCONFIRMED")));
        assertFalse(WorkspacePolicy.canAdvance(result));assertTrue(WorkspacePolicy.canAdvance(new JSONObject().put("state","COMPLETED")));assertFalse(WorkspacePolicy.canAdvance(new JSONObject().put("state","CANCELLED")));
        assertEquals("Designer",WorkspacePolicy.TEAM[0]);assertEquals("Tester",WorkspacePolicy.TEAM[3]);assertTrue(WorkspacePolicy.phaseTask("Make shop",1).contains("Make shop"));
    }
    @Test public void checksActualSceneEvidence()throws Exception{
        JSONObject tree=new JSONObject().put("items",new JSONArray().put(new JSONObject().put("path","Workspace.NemoTest").put("class","Part"))).put("next_offset",JSONObject.NULL);
        assertEquals("PASS",WorkspacePolicy.sceneOutcome(tree,"Workspace.NemoTest","Part"));
        assertEquals("FAIL",WorkspacePolicy.sceneOutcome(tree,"Workspace.NemoTest","Model"));
        tree.put("next_offset",100);assertEquals("UNSCORED",WorkspacePolicy.sceneOutcome(tree,"Workspace.Missing","Part"));
        try{WorkspacePolicy.scenePath("game.ServerScriptService");fail();}catch(IllegalArgumentException expected){}
    }
    @Test public void linksActualMetadata(){
        BrainPolicy.Memory a=new BrainPolicy.Memory(),b=new BrainPolicy.Memory();a.tags="roblox, shop";b.tags="shop, ui";assertTrue(WorkspacePolicy.related(a,b));b.tags="other";assertFalse(WorkspacePolicy.related(a,b));a.project="Map";b.project="map";assertTrue(WorkspacePolicy.related(a,b));
    }
}
