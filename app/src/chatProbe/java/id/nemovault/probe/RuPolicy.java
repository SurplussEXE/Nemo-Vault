package id.nemovault.probe;

import org.json.*;
import java.net.URI;
import java.util.*;

final class RuPolicy {
    static final int MAX_CALLS=8;
    static URI endpoint(String text)throws Exception{
        URI u=new URI(text.trim());
        if(!"https".equalsIgnoreCase(u.getScheme())||u.getHost()==null||u.getUserInfo()!=null||u.getRawQuery()!=null||u.getRawFragment()!=null||u.getRawPath()==null||u.getRawPath().length()<2||u.toString().length()>2048)
            throw new IllegalArgumentException("Use the HTTPS MCP endpoint from RuStudio, not the web homepage. No URL credentials.");
        return u;
    }
    static String token(String s){
        s=s.trim();if(s.length()<8||s.length()>2048||!s.matches("[A-Za-z0-9._~+/=\\-]+"))throw new IllegalArgumentException("Invalid RuStudio bearer token.");return s;
    }
    static boolean known(String tool){return "ru_inspect_scene".equals(tool)||"ru_create_part".equals(tool);}
    static JSONArray specs(boolean write)throws Exception{
        JSONObject empty=new JSONObject().put("type","object").put("properties",new JSONObject()).put("additionalProperties",false);
        JSONArray out=new JSONArray().put(new JSONObject().put("type","function").put("name","ru_inspect_scene").put("description","Inspect the approved RuStudio Workspace hierarchy. Read only.").put("inputSchema",empty));
        if(write){
            JSONObject vector=new JSONObject().put("type","array").put("items",new JSONObject().put("type","number")).put("minItems",3).put("maxItems",3);
            JSONObject props=new JSONObject().put("name",new JSONObject().put("type","string")).put("position",vector).put("size",vector).put("color",vector);
            out.put(new JSONObject().put("type","function").put("name","ru_create_part").put("description","Propose a new anchored Part in the approved Workspace. User approval required for every write. Color RGB 0 to 1. No scripts or other classes.").put("inputSchema",new JSONObject().put("type","object").put("properties",props).put("required",new JSONArray(Arrays.asList("name","position","size","color"))).put("additionalProperties",false)));
        }
        return out;
    }
    static JSONObject createArgs(JSONObject a)throws Exception{
        if(a==null||a.length()!=4)throw new IllegalArgumentException("Invalid Part arguments.");
        Object raw=a.opt("name");if(!(raw instanceof String)||!((String)raw).matches("[A-Za-z][A-Za-z0-9_]{0,39}"))throw new IllegalArgumentException("Part name must be alphanumeric/underscore.");
        JSONArray pos=vector(a,"position",-10000,10000),size=vector(a,"size",0.1,256),color=vector(a,"color",0,1);
        return new JSONObject().put("parent","Workspace").put("class","Part").put("name",raw).put("properties",new JSONObject().put("Anchored",true).put("Position",pos).put("Size",size).put("Color",color));
    }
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
