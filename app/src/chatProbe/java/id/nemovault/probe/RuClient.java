package id.nemovault.probe;

import org.json.*;
import javax.net.ssl.HttpsURLConnection;
import java.io.*;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Independent HTTPS Streamable HTTP client for owner-authorized RuStudio relay.
 * Credentials remain in process memory and never enter the Codex prompt. */
final class RuClient {
    private final URI uri;private final String token;
    private String session="",version="2025-11-25";private int next;
    final Set<String> tools=new HashSet<>();
    private JSONObject target;
    RuClient(String url,String token)throws Exception{uri=RuPolicy.endpoint(url);this.token=RuPolicy.token(token);}
    private JSONObject rpc(String method,JSONObject params,boolean notification)throws Exception{
        int id=++next;JSONObject msg=new JSONObject().put("jsonrpc","2.0").put("method",method).put("params",params);
        if(!notification)msg.put("id",id);
        HttpsURLConnection c=(HttpsURLConnection)uri.toURL().openConnection();
        try{
            c.setInstanceFollowRedirects(false);c.setConnectTimeout(10000);c.setReadTimeout(30000);
            c.setRequestMethod("POST");c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");c.setRequestProperty("Accept","application/json, text/event-stream");
            c.setRequestProperty("Authorization","Bearer "+token);c.setRequestProperty("MCP-Protocol-Version",version);if(!session.isEmpty())c.setRequestProperty("Mcp-Session-Id",session);
            byte[] data=msg.toString().getBytes(StandardCharsets.UTF_8);c.setFixedLengthStreamingMode(data.length);try(OutputStream out=c.getOutputStream()){out.write(data);}
            int code=c.getResponseCode();if(code==401||code==403)throw new IOException("MCP authentication rejected. Copy the current token in RuStudio.");
            if(code<200||code>=300)throw new IOException("MCP HTTP "+code);
            String sid=c.getHeaderField("Mcp-Session-Id");if(sid!=null){if(!sid.matches("[\\x21-\\x7e]{1,512}"))throw new IOException("Invalid session");session=sid;}
            if(notification)return new JSONObject();
            String type=c.getContentType();if(type==null)throw new IOException("Missing response type");
            try(InputStream in=c.getInputStream()){
                JSONObject reply;
                if(type.toLowerCase(Locale.ROOT).contains("text/event-stream"))reply=sse(in,id);
                else if(type.toLowerCase(Locale.ROOT).contains("application/json"))reply=new JSONObject(new String(LabPolicy.readBounded(in,524288),StandardCharsets.UTF_8));
                else throw new IOException("Unsupported MCP response type");
                if(reply.optInt("id",-1)!=id||!"2.0".equals(reply.optString("jsonrpc"))||reply.has("error"))throw new IOException("MCP request rejected");
                return reply.getJSONObject("result");
            }
        }finally{c.disconnect();}
    }
    static JSONObject sse(InputStream in,int id)throws Exception{
        // Read bounded ASCII/UTF-8 lines without waiting for the stream to close.
        ByteArrayOutputStream line=new ByteArrayOutputStream();StringBuilder event=new StringBuilder();
        long deadline=System.nanoTime()+25_000_000_000L;int n=0,ch;
        while((ch=in.read())!=-1){
            if(++n>524288||System.nanoTime()>deadline)throw new IOException("MCP stream limit");
            if(ch!='\n'){if(ch!='\r')line.write(ch);continue;}
            String l=new String(line.toByteArray(),StandardCharsets.UTF_8);line.reset();
            if(l.startsWith("data:")){if(event.length()>0)event.append('\n');event.append(l.substring(5).trim());}
            if(l.isEmpty()&&event.length()>0){JSONObject r=new JSONObject(event.toString());event.setLength(0);if(r.optInt("id",-1)==id)return r;}
        }
        throw new IOException("MCP stream ended without result");
    }
    JSONObject connect()throws Exception{
        JSONObject init=rpc("initialize",new JSONObject().put("protocolVersion",version).put("capabilities",new JSONObject()).put("clientInfo",new JSONObject().put("name","Nemo Vault").put("version","0.9.0")),false);
        version=init.getString("protocolVersion");if(!Arrays.asList("2025-11-25","2025-06-18","2025-03-26").contains(version))throw new IOException("Unsupported MCP version");
        rpc("notifications/initialized",new JSONObject(),true);
        String cursor="";for(int page=0;page<4;page++){
            JSONObject p=new JSONObject();if(!cursor.isEmpty())p.put("cursor",cursor);
            JSONObject r=rpc("tools/list",p,false);JSONArray a=r.getJSONArray("tools");
            for(int i=0;i<a.length();i++){JSONObject t=a.optJSONObject(i);if(t!=null)tools.add(t.optString("name"));}
            cursor=r.optString("nextCursor","");if(cursor.isEmpty()||"null".equals(cursor))break;
        }
        if(!tools.contains("session_info")||!tools.contains("get_tree"))throw new IOException("RuStudio required tools not available.");
        target=currentTarget();return new JSONObject(target.toString());
    }
    JSONObject currentTarget()throws Exception{return RuPolicy.target(call("session_info",new JSONObject()),call("get_tree",new JSONObject().put("path","game").put("depth",1).put("limit",100)));}
    JSONObject verified()throws Exception{
        JSONObject now=currentTarget();if(target==null||!RuPolicy.same(target,now))throw new IOException("RuStudio project changed. Disconnect and pair again.");return now;
    }
    private Object invoke(String name,JSONObject args)throws Exception{
        if(!Arrays.asList("session_info","get_tree","create_instance","get_properties","set_properties","set_source").contains(name)||!tools.contains(name))throw new IOException("Tool not available.");
        JSONObject result=rpc("tools/call",new JSONObject().put("name",name).put("arguments",args),false);
        if(result.optBoolean("isError",false))throw new IOException("RuStudio rejected tool.");
        JSONObject structured=result.optJSONObject("structuredContent");if(structured!=null)return structured;
        JSONArray content=result.getJSONArray("content");if(content.length()!=1)throw new IOException("Unsupported RuStudio result");
        JSONObject item=content.getJSONObject(0);if(!"text".equals(item.optString("type")))throw new IOException("Unsupported content");
        return item.getString("text");
    }
    JSONObject call(String name,JSONObject args)throws Exception{Object result=invoke(name,args);return result instanceof JSONObject?(JSONObject)result:new JSONObject((String)result);}
    private String safe(String text,int max)throws Exception{if(text.length()>max||BrainPolicy.hasSecret(text)||text.contains(token))throw new IOException("Result exceeds safety limit or may contain a secret.");return text;}
    String safeLabel(JSONObject target)throws Exception{String label=RuPolicy.label(target);if(label.contains(token)||BrainPolicy.hasSecret(label)||label.length()>500)throw new IOException("Target label rejected");return label;}
    String scene()throws Exception{
        verified();JSONObject r=call("get_tree",new JSONObject().put("path","game").put("depth",3).put("limit",100));
        JSONArray list=new JSONArray(),items=r.getJSONArray("items");
        for(int i=0;i<Math.min(items.length(),100);i++){
            JSONObject o=items.getJSONObject(i);list.put(new JSONObject().put("path",o.optString("path")).put("id",o.optString("id")).put("class",o.optString("class")).put("children",o.optInt("children")));
        }
        String text=new JSONObject().put("items",list).put("total",r.optInt("total")).toString();
        if(text.length()>16000||BrainPolicy.hasSecret(text)||text.contains(token))throw new IOException("Scene result exceeded safety limit.");
        return text;
    }
    JSONObject checkScene(String path,String cls)throws Exception{
        verified();path=WorkspacePolicy.scenePath(path);cls=WorkspacePolicy.sceneClass(cls);
        String name=path.substring(path.lastIndexOf('.')+1);
        JSONObject tree=call("get_tree",new JSONObject().put("path","Workspace").put("name",name).put("depth",8).put("limit",100));
        String outcome=WorkspacePolicy.sceneOutcome(tree,path,cls);
        JSONArray matches=new JSONArray(),items=tree.getJSONArray("items");
        for(int i=0;i<items.length();i++){JSONObject item=items.optJSONObject(i);if(item!=null&&path.equals(item.optString("path")))matches.put(new JSONObject().put("path",path).put("class",item.optString("class")).put("id",item.optString("id")));}
        JSONObject evidence=new JSONObject().put("state",outcome).put("path",path).put("expectedClass",cls).put("matches",matches).put("searchTotal",tree.optInt("total")).put("completePage",tree.has("next_offset")&&tree.isNull("next_offset"));
        safe(evidence.toString(),4000);return evidence;
    }
    private JSONObject object(String id,String... fields)throws Exception{
        JSONObject r=call("get_properties",new JSONObject().put("path",id).put("properties",new JSONArray(Arrays.asList(fields))));
        if(!id.equals(r.optString("id")))throw new IOException("Object identity changed.");
        return new JSONObject().put("id",id).put("path",r.getString("path")).put("class",r.getString("class")).put("properties",r.getJSONObject("properties"));
    }
    String inspectObject(JSONObject a,boolean script)throws Exception{
        if(a==null||a.length()!=1)throw new IllegalArgumentException("Exact object ID required.");
        verified();String id=RuPolicy.id(a);
        JSONObject r=script?object(id,"Source"):object(id,"Anchored","Position","Size","Color");
        if(script){if(!RuPolicy.scriptClass(r.getString("class"))||!RuPolicy.scriptPath(r.getString("path"))||!(r.getJSONObject("properties").opt("Source") instanceof String))throw new IOException("Script unavailable.");}
        else if(!RuPolicy.workspacePath(r.getString("path"))||!Arrays.asList("Part","Model").contains(r.getString("class")))throw new IOException("Only Workspace Parts or Models supported.");
        return safe(r.toString(),script?10000:4000);
    }
    static final class Plan{
        final String method;final JSONObject args,before;
        Plan(String m,JSONObject a,JSONObject b){method=m;args=a;before=b;}
        String preview()throws Exception{
            if("set_source".equals(method))return "Script: "+before.getString("path")+" · "+before.getString("id")+"\n\nCURRENT SOURCE:\n"+before.getJSONObject("properties").getString("Source")+"\n\nPROPOSED SOURCE:\n"+args.getString("source");
            return (before==null?"Create new object.":"Current object:\n"+before.toString())+"\n\nProposed MCP call: "+method+"\n"+args.toString();}
    }
    Plan prepare(String tool,JSONObject a)throws Exception{
        if(!RuPolicy.writable(verified()))throw new IOException("Only local edit places allow changes.");
        JSONObject args,before=null;String method;
        switch(tool){
            case "ru_create_model":args=RuPolicy.modelArgs(a);method="create_instance";break;
            case "ru_create_part":
                args=RuPolicy.createArgs(a);method="create_instance";
                if(!"Workspace".equals(args.getString("parent"))){
                    before=object(args.getString("parent"));
                    if(!"Model".equals(before.getString("class"))||!RuPolicy.workspacePath(before.getString("path")))throw new IOException("Parent is not a Workspace Model.");
                }break;
            case "ru_set_part":
                args=RuPolicy.setPartArgs(a);method="set_properties";before=object(args.getString("path"),"Anchored","Position","Size","Color");
                if(!"Part".equals(before.getString("class"))||!RuPolicy.workspacePath(before.getString("path")))throw new IOException("Not a Workspace Part.");break;
            case "ru_set_script_source":
                args=RuPolicy.sourceArgs(a);method="set_source";before=object(args.getString("path"),"Source");
                if(!RuPolicy.scriptClass(before.getString("class"))||!RuPolicy.scriptPath(before.getString("path"))||
                    !(before.getJSONObject("properties").opt("Source") instanceof String)||before.getJSONObject("properties").getString("Source").length()>RuPolicy.MAX_SOURCE)
                    throw new IOException("Existing script source unavailable or too large.");break;
            default:throw new IllegalArgumentException("Tool not allowed.");
        }
        if(!tools.contains(method))throw new IOException("Server tool unavailable.");
        Plan plan=new Plan(method,args,before);safe(plan.preview(),20000);return plan;
    }
    String apply(Plan plan)throws Exception{
        if(!RuPolicy.writable(verified()))throw new IOException("Target changed.");
        if(plan.before!=null){
            String id=plan.before.getString("id");JSONObject fresh;
            if("set_source".equals(plan.method))fresh=object(id,"Source");
            else if("set_properties".equals(plan.method))fresh=object(id,"Anchored","Position","Size","Color");
            else fresh=object(id);
            if(!fresh.toString().equals(plan.before.toString()))throw new IOException("Object changed since review.");
        }
        Object returned=invoke(plan.method,plan.args);
        if("create_instance".equals(plan.method)){
            JSONObject r=returned instanceof JSONObject?(JSONObject)returned:new JSONObject((String)returned);
            String id=r.optString("id"),path=r.optString("path");if(id.isEmpty()||!RuPolicy.workspacePath(path))throw new IOException("Creation result unverified.");
            return safe(new JSONObject().put("id",id).put("path",path).toString(),4000);
        }
        if("set_source".equals(plan.method)){
            JSONObject actual=object(plan.args.getString("path"),"Source");
            if(!plan.args.getString("source").equals(actual.getJSONObject("properties").optString("Source")))throw new IOException("Script readback differs.");
            return safe(new JSONObject().put("path",actual.getString("path")).put("id",actual.getString("id")).put("verifiedSource",true).toString(),4000);
        }
        JSONObject actual=object(plan.args.getString("path"),"Anchored","Position","Size","Color");
        return safe(new JSONObject().put("serverAcknowledged",true).put("actual",actual).toString(),4000);
    }
}
