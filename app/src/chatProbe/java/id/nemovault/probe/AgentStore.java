package id.nemovault.probe;

import android.content.*;
import android.database.Cursor;
import android.database.sqlite.*;
import org.json.JSONObject;
import java.util.*;

final class AgentStore extends SQLiteOpenHelper{
    static final String CREATE="CREATE TABLE agents(owner TEXT NOT NULL,id TEXT NOT NULL,name_key TEXT NOT NULL,body TEXT NOT NULL,PRIMARY KEY(owner,id),UNIQUE(owner,name_key))";
    static final String TASKS="CREATE TABLE tasks(owner TEXT NOT NULL,id TEXT NOT NULL,agent TEXT NOT NULL,body TEXT NOT NULL,updated INTEGER NOT NULL,PRIMARY KEY(owner,id))";
    static final String AGENTS="SELECT body FROM agents WHERE owner=? ORDER BY name_key";
    static final String HISTORY="SELECT body FROM tasks WHERE owner=? ORDER BY updated DESC LIMIT 100";
    static final String PROFILE="SELECT body FROM agents WHERE owner=? AND id=?";
    static final String TASK="SELECT body FROM tasks WHERE owner=? AND id=?";
    AgentStore(Context c){super(c,"nemo-agents.db",null,1);}
    public void onCreate(SQLiteDatabase db){db.execSQL(CREATE);db.execSQL(TASKS);}
    public void onUpgrade(SQLiteDatabase db,int a,int b){throw new IllegalStateException("Agent migration required");}
    private static void scope(String owner){if(owner==null||!owner.matches("[0-9a-f]{64}"))throw new IllegalArgumentException("Verified account and workspace required.");}
    private List<JSONObject> list(String o,String sql)throws Exception{
        scope(o);List<JSONObject> result=new ArrayList<>();try(Cursor c=getReadableDatabase().rawQuery(sql,new String[]{o})){while(c.moveToNext())result.add(new JSONObject(c.getString(0)));}return result;
    }
    List<JSONObject> agents(String o)throws Exception{return list(o,AGENTS);}
    List<JSONObject> history(String o)throws Exception{return list(o,HISTORY);}
    private JSONObject get(String o,String id,String sql)throws Exception{
        scope(o);try(Cursor c=getReadableDatabase().rawQuery(sql,new String[]{o,id})){if(c.moveToFirst())return new JSONObject(c.getString(0));}
        throw new IllegalArgumentException("Record unavailable in this workspace.");
    }
    JSONObject profile(String o,String id)throws Exception{return get(o,id,PROFILE);}
    JSONObject task(String o,String id)throws Exception{return get(o,id,TASK);}
    void add(String o,String name,String role)throws Exception{
        scope(o);name=LabPolicy.checked(name,50,"agent name");role=LabPolicy.checked(role,1200,"role");
        SQLiteDatabase db=getWritableDatabase();db.beginTransaction();
        try{
            try(Cursor c=db.rawQuery("SELECT count(*) FROM agents WHERE owner=?",new String[]{o})){c.moveToFirst();if(c.getInt(0)>=AgentPolicy.MAX_AGENTS)throw new IllegalArgumentException("Maximum 12 agent profiles per workspace.");}
            String id=UUID.randomUUID().toString();JSONObject row=new JSONObject().put("id",id).put("name",name).put("role",role);
            ContentValues v=new ContentValues();v.put("owner",o);v.put("id",id);v.put("name_key",BrainPolicy.norm(name));v.put("body",row.toString());
            if(db.insertWithOnConflict("agents",null,v,SQLiteDatabase.CONFLICT_IGNORE)==-1)throw new IllegalArgumentException("An agent with this name already exists.");
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    void starter(String o)throws Exception{
        if(!agents(o).isEmpty())throw new IllegalArgumentException("Starter agents are only added to an empty workspace.");
        SQLiteDatabase db=getWritableDatabase();db.beginTransaction();
        try{
            addInside(db,o,"Developer","Design practical software solutions and explain proposed code. Do not claim execution.");
            addInside(db,o,"Designer","Propose user experience and visual design with clear rationale.");
            addInside(db,o,"Reviewer","Critically review received work for correctness, risks and improvements.");
            addInside(db,o,"Tester","Design test cases and evaluate supplied evidence; report unverified tests honestly.");
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    private void addInside(SQLiteDatabase db,String o,String name,String role)throws Exception{
        String id=UUID.randomUUID().toString();ContentValues v=new ContentValues();v.put("owner",o);v.put("id",id);v.put("name_key",BrainPolicy.norm(name));v.put("body",new JSONObject().put("id",id).put("name",name).put("role",role).toString());db.insertOrThrow("agents",null,v);
    }
    JSONObject begin(String o,String agentId,String task,String sourceId,String model,int memoryCount)throws Exception{
        JSONObject a=profile(o,agentId);task=LabPolicy.checked(task,4000,"task");JSONObject source=sourceId.isEmpty()?null:task(o,sourceId);
        AgentPolicy.prompt(a,task,source,""); // verifies source and depth again at dispatch
        int depth=source==null?0:source.getInt("depth")+1;
        JSONObject row=new JSONObject().put("id",UUID.randomUUID().toString()).put("agent",agentId).put("name",a.getString("name")).put("task",task)
            .put("source",sourceId).put("sourceName",source==null?"":source.getString("name")).put("depth",depth).put("model",model)
            .put("memoryCount",memoryCount).put("time",System.currentTimeMillis()).put("state","STARTED");
        ContentValues v=new ContentValues();v.put("owner",o);v.put("id",row.getString("id"));v.put("agent",agentId);v.put("body",row.toString());v.put("updated",System.currentTimeMillis());
        getWritableDatabase().insertOrThrow("tasks",null,v);return row;
    }
    void finish(String o,JSONObject row)throws Exception{
        scope(o);ContentValues v=new ContentValues();v.put("body",row.toString());v.put("updated",System.currentTimeMillis());
        if(getWritableDatabase().update("tasks",v,"owner=? AND id=?",new String[]{o,row.getString("id")})!=1)throw new IllegalArgumentException("Task unavailable.");
    }
}
