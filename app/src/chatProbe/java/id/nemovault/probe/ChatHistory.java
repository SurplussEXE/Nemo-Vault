package id.nemovault.probe;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import java.util.ArrayList;
import java.util.List;

/** Account/workspace-bound local transcript preview; no engine thread resume is implied. */
final class ChatHistory extends SQLiteOpenHelper {
    ChatHistory(Context context){super(context,"chat-beta.db",null,1);}
    @Override public void onCreate(SQLiteDatabase db){
        db.execSQL("CREATE TABLE chats(owner TEXT NOT NULL,id TEXT NOT NULL,body TEXT NOT NULL,updated INTEGER NOT NULL,PRIMARY KEY(owner,id))");
    }
    @Override public void onUpgrade(SQLiteDatabase db,int old,int next){throw new IllegalStateException("No migration available");}
    void save(String owner,String id,String body){
        if(owner==null||owner.isEmpty()||body.length()>300000)return;
        ContentValues v=new ContentValues();v.put("owner",owner);v.put("id",id);v.put("body",body);v.put("updated",System.currentTimeMillis());
        getWritableDatabase().insertWithOnConflict("chats",null,v,SQLiteDatabase.CONFLICT_REPLACE);
    }
    List<Record> list(String owner){
        List<Record> rows=new ArrayList<>();
        if(owner==null||owner.isEmpty())return rows;
        try(Cursor c=getReadableDatabase().query("chats",new String[]{"id","body","updated"},"owner=?",new String[]{owner},null,null,"updated DESC","20")){
            while(c.moveToNext())rows.add(new Record(c.getString(0),c.getString(1),c.getLong(2)));
        }
        return rows;
    }
    void delete(String owner,String id){
        if(owner!=null&&!owner.isEmpty())getWritableDatabase().delete("chats","owner=? AND id=?",new String[]{owner,id});
    }
    static final class Record {
        final String id,body;final long updated;
        Record(String i,String b,long u){id=i;body=b;updated=u;}
    }
}
