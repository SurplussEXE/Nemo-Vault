package id.nemovault.probe;

import android.content.*;
import android.database.Cursor;
import android.database.sqlite.*;
import org.json.JSONObject;
import java.util.*;

final class LabStore extends SQLiteOpenHelper {
    static final String CREATE="CREATE TABLE records(owner TEXT NOT NULL, kind TEXT NOT NULL, id TEXT NOT NULL, group_id TEXT NOT NULL, body TEXT NOT NULL, updated INTEGER NOT NULL, PRIMARY KEY(owner,kind,id))";
    static final String LIST="SELECT body FROM records WHERE owner=? AND kind=? ORDER BY updated DESC LIMIT 100";
    static final String GET="SELECT body FROM records WHERE owner=? AND kind=? AND id=?";
    static final String COUNT="SELECT count(*) FROM records WHERE owner=? AND kind=? AND group_id=?";
    LabStore(Context c){super(c,"nemo-lab.db",null,1);}
    public void onCreate(SQLiteDatabase db){db.execSQL(CREATE);}
    public void onUpgrade(SQLiteDatabase db,int a,int b){throw new IllegalStateException("Lab migration required");}
    private static void scope(String o,String kind){
        if(o==null||!o.matches("[0-9a-f]{64}")||!("attempt".equals(kind)||"skill".equals(kind)))throw new IllegalArgumentException("Verified account required.");
    }
    List<JSONObject> list(String o,String kind)throws Exception{
        scope(o,kind);List<JSONObject> out=new ArrayList<>();
        try(Cursor c=getReadableDatabase().rawQuery(LIST,new String[]{o,kind})){while(c.moveToNext())out.add(new JSONObject(c.getString(0)));}
        return out;
    }
    JSONObject get(String o,String kind,String id)throws Exception{
        scope(o,kind);try(Cursor c=getReadableDatabase().rawQuery(GET,new String[]{o,kind,id})){if(!c.moveToFirst())throw new IllegalArgumentException("Record unavailable.");return new JSONObject(c.getString(0));}
    }
    private int count(SQLiteDatabase db,String o,String kind,String group){
        try(Cursor c=db.rawQuery(COUNT,new String[]{o,kind,group})){c.moveToFirst();return c.getInt(0);}
    }
    private ContentValues values(String o,String kind,JSONObject row)throws Exception{
        ContentValues v=new ContentValues();v.put("owner",o);v.put("kind",kind);v.put("id",row.getString("id"));v.put("group_id",row.getString("group"));v.put("body",row.toString());v.put("updated",System.currentTimeMillis());return v;
    }
    JSONObject begin(String o,JSONObject exercise,String group,String model)throws Exception{
        scope(o,"attempt");SQLiteDatabase db=getWritableDatabase();db.beginTransaction();
        try{
            int n=count(db,o,"attempt",group)+1;if(n>LabPolicy.MAX_ATTEMPTS)throw new IllegalArgumentException("Exercise budget used: maximum 3 attempts.");
            JSONObject row=new JSONObject(exercise.toString()).put("id",UUID.randomUUID().toString()).put("group",group).put("number",n).put("model",model).put("time",System.currentTimeMillis()).put("state","STARTED");
            db.insertOrThrow("records",null,values(o,"attempt",row));db.setTransactionSuccessful();return row;
        }finally{db.endTransaction();}
    }
    void finish(String o,JSONObject row)throws Exception{update(o,"attempt",row);}
    JSONObject saveSkill(String o,String name,String body,String group)throws Exception{
        scope(o,"skill");name=LabPolicy.checked(name,100,"name");body=LabPolicy.checked(body,LabPolicy.MAX_SKILL,"skill");
        SQLiteDatabase db=getWritableDatabase();db.beginTransaction();
        try{
            int n=count(db,o,"skill",group)+1;
            JSONObject row=new JSONObject().put("id",UUID.randomUUID().toString()).put("group",group).put("version",n).put("name",name).put("body",body).put("enabled",true).put("time",System.currentTimeMillis());
            db.insertOrThrow("records",null,values(o,"skill",row));db.setTransactionSuccessful();return row;
        }finally{db.endTransaction();}
    }
    void update(String o,String kind,JSONObject row)throws Exception{
        scope(o,kind);if(getWritableDatabase().update("records",values(o,kind,row),"owner=? AND kind=? AND id=?",new String[]{o,kind,row.getString("id")})!=1)throw new IllegalArgumentException("Record unavailable.");
    }
    void deleteSkill(String o,String id){scope(o,"skill");getWritableDatabase().delete("records","owner=? AND kind=? AND id=?",new String[]{o,"skill",id});}
}
