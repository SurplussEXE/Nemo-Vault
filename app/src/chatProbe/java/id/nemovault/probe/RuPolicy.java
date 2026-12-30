package id.nemovault.probe;

import org.json.*;
import java.net.URI;
import java.util.*;

final class RuPolicy {
    static final int MAX_CALLS=12, MAX_SOURCE=6000;
    static URI endpoint(String text)throws Exception{
        URI u=new URI(text.trim());
        if(!"https".equalsIgnoreCase(u.getScheme())||u.getHost()==null||u.getUserInfo()!=null||u.getRawQuery()!=null||u.getRawFragment()!=null||u.getRawPath()==null||u.getRawPath().length()<2||u.toString().length()>2048)
            throw new IllegalArgumentException("Use the HTTPS MCP endpoint from RuStudio, not the web homepage. No URL credentials.");
        return u;
    }
    static String token(String s){
        s=s.trim();if(s.length()<8||s.length()>2048||!s.matches("[A-Za-z0-9._~+/=\\-]+"))throw new IllegalArgumentException("Invalid RuStudio bearer token.");return s;
    }
    static boolean known(String tool){return Arrays.asList("ru_inspect_scene","ru_inspect_object","ru_read_script","ru_create_part","ru_create_model","ru_set_part","ru_set_script_source").contains(tool);}
    static JSONObject spec(String name,String desc,JSONObject props,String... required)throws Exception{
        return new JSONObject().put("type","function").put("name",name).put("description",desc).put("inputSchema",new JSONObject().put("type","object").put("properties",props).put("required",new JSONArray(Arrays.asList(required))).put("additionalProperties",false));
    }
    static JSONArray specs(boolean write)throws Exception{return specs(write,null);}
    static JSONArray specs(boolean write,Set<String> available)throws Exception{
        JSONObject str=new JSONObject().put("type","string");
        JSONObject v=new JSONObject().put("type","array").put("items",new JSONObject().put("type","number")).put("minItems",3).put("maxItems",3);
        JSONArray out=new JSONArray().put(spec("ru_inspect_scene","Inspect approved RuStudio Workspace. Returns paths and stable object IDs.",new JSONObject()));
        boolean props=available==null||available.contains("get_properties");
        if(props){
            out.put(spec("ru_inspect_object","Read bounded properties of a known Workspace Part/Model by object ID.",new JSONObject().put("id",str),"id"));
            out.put(spec("ru_read_script","Read an existing script by exact instance ID, not execute it. Discover IDs using scene inspection or explicit user-provided ID.",new JSONObject().put("id",str),"id"));
        }
        if(write){
            if(available==null||available.contains("create_instance")){
                out.put(spec("ru_create_model","Propose a new Model under Workspace; individual approval required.",new JSONObject().put("name",str),"name"));
                out.put(spec("ru_create_part","Propose a new anchored Part. Parent is Workspace or an existing Model ID from inspection. RGB 0 to 1. Individual approval required.",new JSONObject().put("name",str).put("parent",str).put("position",v).put("size",v).put("color",v),"name","position","size","color"));
            }
            if(props&&(available==null||available.contains("set_properties")))out.put(spec("ru_set_part","Propose position, size and color of existing Part ID within Workspace. Old/current values reviewed; anchored only.",new JSONObject().put("id",str).put("position",v).put("size",v).put("color",v),"id","position","size","color"));
            if(props&&(available==null||available.contains("set_source")))out.put(spec("ru_set_script_source","Propose replacing an existing Script, LocalScript or ModuleScript source. Read its old source first. User reviews full old/new text. Never runs the script.",new JSONObject().put("id",str).put("source",str),"id","source"));
        }
        return out;
    }
    static String id(JSONObject a)throws Exception{
        Object raw=a.opt("id");if(!(raw instanceof String)||!((String)raw).matches("#[A-Za-z0-9_-]{1,80}"))throw new IllegalArgumentException("Exact object ID required.");return (String)raw;
    }
    static String name(JSONObject a)throws Exception{
        Object raw=a.opt("name");if(!(raw instanceof String)||!((String)raw).matches("[A-Za-z][A-Za-z0-9_]{0,39}"))throw new IllegalArgumentException("Name must be alphanumeric/underscore.");return (String)raw;
    }
    static JSONObject partProps(JSONObject a)throws Exception{
        return new JSONObject().put("Anchored",true).put("Position",vector(a,"position",-10000,10000)).put("Size",vector(a,"size",0.1,256)).put("Color",vector(a,"color",0,1));
    }
    static JSONObject createArgs(JSONObject a)throws Exception{
        if(a==null||!(a.length()==4||a.length()==5&&a.has("parent")))throw new IllegalArgumentException("Invalid Part arguments.");
        String parent=a.optString("parent","Workspace");
        if(!"Workspace".equals(parent)&&!parent.matches("#[A-Za-z0-9_-]{1,80}"))throw new IllegalArgumentException("Parent must be Workspace or Model ID.");
        return new JSONObject().put("parent",parent).put("class","Part").put("name",name(a)).put("properties",partProps(a));
    }
    static JSONObject modelArgs(JSONObject a)throws Exception{
        if(a==null||a.length()!=1)throw new IllegalArgumentException("Invalid Model arguments.");
        return new JSONObject().put("parent","Workspace").put("class","Model").put("name",name(a));
    }
    static JSONObject setPartArgs(JSONObject a)throws Exception{
        if(a==null||a.length()!=4)throw new IllegalArgumentException("Invalid Part arguments.");
        return new JSONObject().put("path",id(a)).put("properties",partProps(a));
    }
    static JSONObject sourceArgs(JSONObject a)throws Exception{
        if(a==null||a.length()!=2||!(a.opt("source") instanceof String))throw new IllegalArgumentException("Invalid source arguments.");
        String source=a.getString("source");if(source.isEmpty()||source.length()>MAX_SOURCE||source.indexOf('\0')>=0||BrainPolicy.hasSecret(source))throw new IllegalArgumentException("Source empty, oversized or contains a possible secret.");
        return new JSONObject().put("path",id(a)).put("source",source);
    }
    static boolean workspacePath(String path){return path.startsWith("Workspace.")||path.startsWith("Workspace[");}
    static boolean scriptClass(String cls){return Arrays.asList("Script","LocalScript","ModuleScript").contains(cls);}
    static boolean scriptPath(String path){for(String root:new String[]{"Workspace","ServerScriptService","ServerStorage","ReplicatedStorage","StarterPlayer","StarterGui","StarterPack"})if(path.startsWith(root+".")||path.startsWith(root+"["))return true;return false;}
    private static JSONArray vector(JSONObject a,String key,double min,double max)throws Exception{
        JSONArray v=a.optJSONArray(key);if(v==null||v.length()!=3)throw new IllegalArgumentException("Invalid "+key);
        JSONArray values=new JSONArray();for(int i=0;i<3;i++){Object n=v.get(i);if(!(n instanceof Number))throw new IllegalArgumentException("Numeric vector required.");double x=((Number)n).doubleValue();if(!Double.isFinite(x)||x<min||x>max)throw new IllegalArgumentException("Vector range rejected.");values.put(x);}return values;
    }
    static JSONObject target(JSONObject info,JSONObject top)throws Exception{
        JSONArray items=top.optJSONArray("items");String workspace="";
        if(items!=null)for(int i=0;i<items.length();i++){JSONObject o=items.optJSONObject(i);if(o!=null&&"Workspace".equals(o.optString("class"))&&"Workspace".equals(o.optString("path")))workspace=o.optString("id");}
        String title=info.optString("title"),platform=info.optString("platform"),mode=info.optString("mode");
        if(workspace.isEmpty()||title.isEmpty()||platform.isEmpty()||mode.isEmpty()||info.optBoolean("loading",true))throw new IllegalArgumentException("RuStudio target identity unavailable.");
        JSONObject cloud=info.optJSONObject("roblox_place");
        return new JSONObject().put("platform",platform).put("pid",info.optLong("pid",-1)).put("title",title).put("workspaceId",workspace)
            .put("file",info.optString("file","")).put("project",info.optString("project","")).put("placeId",cloud==null?"":cloud.optString("place_id",""))
            .put("teamCreate",info.optString("team_create","")).put("mode",mode).put("datamodel",info.optString("datamodel",""));
    }
    static boolean same(JSONObject a,JSONObject b){
        for(String key:new String[]{"platform","pid","title","workspaceId","file","project","placeId","teamCreate","mode","datamodel"})if(!a.optString(key).equals(b.optString(key)))return false;return true;
    }
    static boolean writable(JSONObject a){
        String place=a.optString("placeId"),team=a.optString("teamCreate");
        return "edit".equalsIgnoreCase(a.optString("mode"))&&(place.isEmpty()||"null".equals(place))&&(team.isEmpty()||"null".equals(team));
    }
    static String label(JSONObject a){return a.optString("title")+" · "+a.optString("platform")+" · "+a.optString("mode")+"\nWorkspace ID: "+a.optString("workspaceId");}
    static JSONObject result(boolean ok,String text)throws Exception{return new JSONObject().put("success",ok).put("contentItems",new JSONArray().put(new JSONObject().put("type","inputText").put("text",text)));}
}
