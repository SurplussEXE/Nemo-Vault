package id.nemovault.probe;

import org.json.*;
import java.util.*;

final class WorkspacePolicy{
    static final int INSPECT=1,READ_SCRIPT=2,CREATE=4,EDIT_PART=8,EDIT_SCRIPT=16;
    static final int DEFAULT=INSPECT|CREATE;
    static final String[] TEAM={"Designer","Developer","Reviewer","Tester"};
    static boolean allowed(String tool,int scope,boolean write){
        switch(tool){
            case "ru_inspect_scene":case "ru_inspect_object":return (scope&INSPECT)!=0;
            case "ru_read_script":return (scope&READ_SCRIPT)!=0;
            case "ru_create_model":case "ru_create_part":return write&&(scope&CREATE)!=0;
            case "ru_set_part":return write&&(scope&EDIT_PART)!=0;
            case "ru_set_script_source":return write&&(scope&EDIT_SCRIPT)!=0;
            default:return false;
        }
    }
    static JSONArray specs(boolean write,Set<String> available,int scope)throws Exception{
        JSONArray all=RuPolicy.specs(write,available),result=new JSONArray();
        for(int i=0;i<all.length();i++){JSONObject spec=all.getJSONObject(i);if(allowed(spec.getString("name"),scope,write))result.put(spec);}
        return result;
    }
    static String names(JSONArray specs){List<String> n=new ArrayList<>();for(int i=0;i<specs.length();i++){JSONObject o=specs.optJSONObject(i);if(o!=null)n.add(o.optString("name"));}return String.join(", ",n);}
    static int budget(boolean eco){return eco?5:RuPolicy.MAX_CALLS;}
    static String phaseTask(String goal,int phase){
        if(phase<0||phase>=TEAM.length)throw new IllegalArgumentException("Unknown phase.");
        String instruction;
        switch(phase){
            case 0:instruction="Create an actionable design and construction plan. Read-only inspection if authorized.";break;
            case 1:instruction="Implement the approved plan to the extent permitted by available tools. Request approval for individual writes. If blocked, state what remains.";break;
            case 2:instruction="Review the actual Developer results and recorded tool outcomes. Critique design, correctness and safety. Read-only; no changes.";break;
            default:instruction="Inspect the result if tools are enabled. Report observed checks, failures and unverified items. No execution or writes.";break;
        }
        return "Original team objective:\n"+goal+"\n\nYour phase: "+TEAM[phase]+". "+instruction;
    }
    static boolean canAdvance(JSONObject result){
        if(!"COMPLETED".equals(result.optString("state")))return false;
        JSONArray audit=result.optJSONArray("ruAudit");if(audit!=null)for(int i=0;i<audit.length();i++){JSONObject a=audit.optJSONObject(i);if(a!=null&&Arrays.asList("UNCONFIRMED","AUTHORIZED_WRITE_UNCONFIRMED").contains(a.optString("state")))return false;}
        return true;
    }
    static String scenePath(String s)throws Exception{
        s=s.trim();if(s.length()>160||!s.matches("Workspace(?:\\.[A-Za-z][A-Za-z0-9_]{0,39}){1,6}"))throw new IllegalArgumentException("Enter an exact Workspace path using simple object names, e.g. Workspace.NemoTest.");return s;
    }
    static String sceneClass(String s){if(!Arrays.asList("Part","Model").contains(s))throw new IllegalArgumentException("Select Part or Model.");return s;}
    static String sceneOutcome(JSONObject tree,String path,String cls)throws Exception{
        JSONArray items=tree.getJSONArray("items");
        for(int i=0;i<items.length();i++){JSONObject a=items.optJSONObject(i);if(a!=null&&path.equals(a.optString("path"))&&cls.equals(a.optString("class")))return "PASS";}
        if(!tree.has("next_offset")||!tree.isNull("next_offset"))return "UNSCORED";
        return "FAIL";
    }
    static boolean related(BrainPolicy.Memory a,BrainPolicy.Memory b){
        if(!a.project.isEmpty()&&BrainPolicy.norm(a.project).equals(BrainPolicy.norm(b.project)))return true;
        Set<String> tags=new HashSet<>(Arrays.asList(BrainPolicy.norm(a.tags).split("\\s*,\\s*")));tags.remove("");
        for(String t:BrainPolicy.norm(b.tags).split("\\s*,\\s*"))if(!t.isEmpty()&&tags.contains(t))return true;
        return false;
    }
}
