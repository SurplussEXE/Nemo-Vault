package id.nemovault.probe;

import org.json.*;
import java.util.*;

/** Explicit, account-bound, unencrypted portable memory snapshot. No credentials or engine state. */
final class BrainTransfer {
    static final int MAX_ROWS=100,MAX_BYTES=524288;
    static String encode(String owner,List<BrainPolicy.Memory> rows)throws Exception{
        if(!owner.matches("[0-9a-f]{64}")||rows.size()>MAX_ROWS)throw new IllegalArgumentException("Invalid backup scope or count.");
        JSONArray a=new JSONArray();
        for(BrainPolicy.Memory input:rows){
            BrainPolicy.Memory m=input.copy();BrainPolicy.validate(m);
            a.put(new JSONObject().put("title",m.title).put("body",m.body).put("category",m.category).put("source",m.source).put("tags",m.tags).put("project",m.project).put("confidence",m.confidence).put("pinned",m.pinned).put("locked",m.locked).put("created",m.created).put("updated",m.updated));
        }
        String text=new JSONObject().put("format","nemo-brain").put("version",1).put("scope",owner).put("memories",a).toString();if(text.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>MAX_BYTES)throw new IllegalArgumentException("Backup exceeds size limit.");return text;
    }
    static List<BrainPolicy.Memory> decode(String owner,String text)throws Exception{
        if(text.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>MAX_BYTES)throw new IllegalArgumentException("Backup exceeds size limit.");
        JSONObject root=new JSONObject(text);
        if(root.length()!=4||!"nemo-brain".equals(root.optString("format"))||root.optInt("version")!=1||!owner.matches("[0-9a-f]{64}")||!owner.equals(root.optString("scope")))throw new IllegalArgumentException("Backup format or account/workspace mismatch.");
        JSONArray a=root.getJSONArray("memories");if(a.length()>MAX_ROWS)throw new IllegalArgumentException("Maximum 100 memories per backup.");
        List<BrainPolicy.Memory> list=new ArrayList<>();Set<String> names=new HashSet<>();
        for(int i=0;i<a.length();i++){
            JSONObject r=a.getJSONObject(i);if(r.length()!=11)throw new IllegalArgumentException("Unknown memory fields.");
            BrainPolicy.Memory m=new BrainPolicy.Memory();m.title=r.getString("title");m.body=r.getString("body");m.category=r.getString("category");m.source=r.getString("source");m.tags=r.getString("tags");m.project=r.getString("project");m.confidence=r.getInt("confidence");m.pinned=r.getBoolean("pinned");m.locked=r.getBoolean("locked");m.created=r.getLong("created");m.updated=r.getLong("updated");BrainPolicy.validate(m);
            if(m.created<0||m.updated<m.created||m.updated>System.currentTimeMillis()+86400000L||!names.add(BrainPolicy.norm(m.title)))throw new IllegalArgumentException("Invalid timestamps or duplicate memory title.");
            list.add(m);
        }
        return list;
    }
}
