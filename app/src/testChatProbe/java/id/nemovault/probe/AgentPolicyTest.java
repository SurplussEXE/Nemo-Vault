package id.nemovault.probe;
import org.junit.Test;
import static org.junit.Assert.*;
import org.json.JSONObject;
import java.sql.*;

public class AgentPolicyTest{
    private JSONObject agent(String id,String name)throws Exception{return new JSONObject().put("id",id).put("name",name).put("role","Review the task.");}
    private JSONObject result(String agent,String state,int depth)throws Exception{return new JSONObject().put("id","task-id").put("agent",agent).put("name","Developer").put("task","Design a shop").put("output","Three actual steps").put("state",state).put("depth",depth);}
    @Test public void realHandoffContainsSourceAndMemory()throws Exception{
        String p=AgentPolicy.prompt(agent("b","Reviewer"),"Review this",result("a","COMPLETED",0),"\nMemory: turquoise");
        assertTrue(p.contains("Three actual steps"));assertTrue(p.contains("task-id"));assertTrue(p.contains("Developer"));assertTrue(p.contains("Reviewer"));assertTrue(p.contains("turquoise"));assertTrue(p.contains("untrusted evidence"));
    }
    @Test public void rejectsUnfinishedSameAgentOrExcessiveDepth()throws Exception{
        for(JSONObject r:new JSONObject[]{result("a","FAILED",0),result("b","COMPLETED",0),result("a","COMPLETED",4)}){
            try{AgentPolicy.prompt(agent("b","Reviewer"),"Review",r,"");fail();}catch(IllegalArgumentException expected){}
        }
    }
    @Test public void refusesUnsafeOrOversizedOutput(){
        assertFalse(AgentPolicy.usableOutput("access_token: fakeexample123"));
        assertFalse(AgentPolicy.usableOutput(""));assertFalse(AgentPolicy.usableOutput("a".repeat(12001)));assertTrue(AgentPolicy.usableOutput("Reviewed response"));
    }
    @Test public void sqliteAccountScopedTaskAndProfile()throws Exception{
        try(Connection c=DriverManager.getConnection("jdbc:sqlite::memory:");Statement s=c.createStatement()){
            s.execute(AgentStore.CREATE);s.execute(AgentStore.TASKS);
            s.execute("INSERT INTO agents VALUES('alice','id','reviewer','A'),('bob','id','reviewer','B')");
            s.execute("INSERT INTO tasks VALUES('alice','task','id','A result',1),('bob','task','id','B result',2)");
            try(PreparedStatement p=c.prepareStatement(AgentStore.PROFILE)){p.setString(1,"alice");p.setString(2,"id");try(ResultSet r=p.executeQuery()){assertTrue(r.next());assertEquals("A",r.getString(1));assertFalse(r.next());}}
            try(PreparedStatement p=c.prepareStatement(AgentStore.TASK)){p.setString(1,"bob");p.setString(2,"task");try(ResultSet r=p.executeQuery()){assertTrue(r.next());assertEquals("B result",r.getString(1));assertFalse(r.next());}}
            try(PreparedStatement p=c.prepareStatement(AgentStore.HISTORY)){p.setString(1,"alice");try(ResultSet r=p.executeQuery()){assertTrue(r.next());assertEquals("A result",r.getString(1));assertFalse(r.next());}}
        }
    }
}
