package id.nemovault.probe;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import java.util.*;

final class BrainStore extends SQLiteOpenHelper {
    BrainStore(Context c){super(c,"brain-vault.db",null,1);}
    @Override public void onCreate(SQLiteDatabase db){db.execSQL(BrainSql.CREATE);db.execSQL(BrainSql.FTS);db.execSQL(BrainSql.FTS_INSERT);db.execSQL(BrainSql.FTS_DELETE);db.execSQL(BrainSql.FTS_UPDATE);}
    @Override public void onUpgrade(SQLiteDatabase db,int oldVersion,int newVersion){throw new IllegalStateException("Brain migration required");}
    private static void owner(String o){if(o==null||!o.matches("[0-9a-f]{64}"))throw new IllegalArgumentException("Account and workspace identity required.");}
    List<BrainPolicy.Memory> list(String o,String query,String category,int limit){
        owner(o);limit=Math.min(100,Math.max(1,limit));String match=BrainPolicy.match(query);
        if(!query.trim().isEmpty()&&match.isEmpty())return new ArrayList<>();
        String[] args=match.isEmpty()?new String[]{o,category,category,Integer.toString(limit)}:new String[]{match,o,category,category,Integer.toString(limit)};
        List<BrainPolicy.Memory> result=new ArrayList<>();
        try(Cursor c=getReadableDatabase().rawQuery(match.isEmpty()?BrainSql.LIST:BrainSql.SEARCH,args)){while(c.moveToNext())result.add(read(c));}
        return result;
    }
    BrainPolicy.Memory get(String o,String id){owner(o);try(Cursor c=getReadableDatabase().rawQuery(BrainSql.GET,new String[]{o,id})){if(!c.moveToFirst())throw new IllegalArgumentException("Memory no longer exists.");return read(c);}}
    void save(String o,BrainPolicy.Memory draft){
        owner(o);BrainPolicy.validate(draft);
        SQLiteDatabase db=getWritableDatabase();db.beginTransaction();
        try{
            boolean create=draft.id.isEmpty();long now=System.currentTimeMillis();String title=BrainPolicy.norm(draft.title),body=BrainPolicy.norm(draft.body);
            try(Cursor c=db.rawQuery(BrainSql.CONFLICT,new String[]{o,title,draft.id})){
                if(c.moveToFirst())throw new IllegalArgumentException(body.equals(c.getString(1))?"Already saved: duplicate memory.":"A memory has this title. Review or edit the existing entry; no overwrite performed.");
            }
            ContentValues v=new ContentValues();v.put("title",draft.title);v.put("body",draft.body);v.put("category",draft.category);v.put("tags",draft.tags);v.put("source",draft.source);v.put("project",draft.project);v.put("confidence",draft.confidence);v.put("title_norm",title);v.put("body_norm",body);
            if(create){
                v.put("owner",o);v.put("id",UUID.randomUUID().toString());v.put("pinned",0);v.put("locked",0);v.put("created",now);v.put("updated",now);db.insertOrThrow("memories",null,v);
            }else{
                v.put("updated",Math.max(now,draft.updated+1));
                if(db.update("memories",v,BrainSql.EDIT_WHERE,new String[]{o,draft.id,Long.toString(draft.updated)})!=1)throw new IllegalArgumentException("Memory locked or changed. Refresh and try again.");
            }
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    int importSnapshot(String o,List<BrainPolicy.Memory> rows){
        owner(o);SQLiteDatabase db=getWritableDatabase();db.beginTransaction();int added=0;
        try{
            for(BrainPolicy.Memory m:rows){
                BrainPolicy.validate(m);String title=BrainPolicy.norm(m.title),body=BrainPolicy.norm(m.body);
                try(Cursor c=db.rawQuery(BrainSql.CONFLICT,new String[]{o,title,""})){if(c.moveToFirst())continue;}
                ContentValues v=new ContentValues();v.put("owner",o);v.put("id",UUID.randomUUID().toString());v.put("title",m.title);v.put("body",m.body);v.put("category",m.category);v.put("tags",m.tags);v.put("source",m.source);v.put("project",m.project);v.put("confidence",m.confidence);v.put("title_norm",title);v.put("body_norm",body);v.put("pinned",m.pinned?1:0);v.put("locked",m.locked?1:0);v.put("created",m.created);v.put("updated",m.updated);
                db.insertOrThrow("memories",null,v);added++;
            }
            db.setTransactionSuccessful();return added;
        }finally{db.endTransaction();}
    }
    void flags(String o,BrainPolicy.Memory m,Boolean pin,Boolean lock){
        owner(o);ContentValues v=new ContentValues();if(pin!=null)v.put("pinned",pin?1:0);if(lock!=null)v.put("locked",lock?1:0);
        v.put("updated",Math.max(System.currentTimeMillis(),m.updated+1));
        if(getWritableDatabase().update("memories",v,BrainSql.FLAG_WHERE,new String[]{o,m.id,Long.toString(m.updated)})!=1)throw new IllegalArgumentException("Memory changed. Refresh and try again.");
    }
    void forget(String o,BrainPolicy.Memory m){
        owner(o);if(getWritableDatabase().delete("memories",BrainSql.DELETE_WHERE,new String[]{o,m.id,Long.toString(m.updated)})!=1)throw new IllegalArgumentException("Memory locked or changed; not deleted.");
    }
    private static BrainPolicy.Memory read(Cursor c){
        BrainPolicy.Memory m=new BrainPolicy.Memory();
        m.id=s(c,"id");m.title=s(c,"title");m.body=s(c,"body");m.category=s(c,"category");m.tags=s(c,"tags");m.source=s(c,"source");m.project=s(c,"project");
        m.confidence=c.getInt(c.getColumnIndexOrThrow("confidence"));m.pinned=c.getInt(c.getColumnIndexOrThrow("pinned"))!=0;m.locked=c.getInt(c.getColumnIndexOrThrow("locked"))!=0;m.created=c.getLong(c.getColumnIndexOrThrow("created"));m.updated=c.getLong(c.getColumnIndexOrThrow("updated"));return m;
    }
    private static String s(Cursor c,String name){return c.getString(c.getColumnIndexOrThrow(name));}
}
