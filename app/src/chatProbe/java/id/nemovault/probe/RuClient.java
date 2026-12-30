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
            c.setInstanceFollowRedirects(false);c.setConnectTimeout(10000);c.setReadTimeout(12000);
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
        JSONObject init=rpc("initialize",new JSONObject().put("protocolVersion",version).put("capabilities",new JSONObject()).put("clientInfo",new JSONObject().put("name","Nemo Vault").put("version","0.7.0")),false);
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
    JSONObject call(String name,JSONObject args)throws Exception{
        if(!Arrays.asList("session_info","get_tree","create_instance").contains(name)||!tools.contains(name))throw new IOException("Tool not available.");
        JSONObject result=rpc("tools/call",new JSONObject().put("name",name).put("arguments",args),false);
        if(result.optBoolean("isError",false))throw new IOException("RuStudio rejected tool.");
        JSONObject structured=result.optJSONObject("structuredContent");if(structured!=null)return structured;
        JSONArray content=result.getJSONArray("content");if(content.length()!=1)throw new IOException("Unsupported RuStudio result");
        JSONObject item=content.getJSONObject(0);if(!"text".equals(item.optString("type")))throw new IOException("Unsupported content");
        return new JSONObject(item.getString("text"));
    }
    String safeLabel(JSONObject target)throws Exception{String label=RuPolicy.label(target);if(label.contains(token)||BrainPolicy.hasSecret(label)||label.length()>500)throw new IOException("Target label rejected");return label;}
    String scene()throws Exception{
        verified();JSONObject r=call("get_tree",new JSONObject().put("path","Workspace").put("depth",2).put("limit",80));
        JSONArray list=new JSONArray(),items=r.getJSONArray("items");
        for(int i=0;i<Math.min(items.length(),80);i++){
            JSONObject o=items.getJSONObject(i);list.put(new JSONObject().put("path",o.optString("path")).put("class",o.optString("class")).put("children",o.optInt("children")));
        }
        String text=new JSONObject().put("items",list).put("total",r.optInt("total")).toString();
        if(text.length()>16000||BrainPolicy.hasSecret(text)||text.contains(token))throw new IOException("Scene result exceeded safety limit.");
        return text;
    }
    String create(JSONObject args)throws Exception{
        JSONObject now=verified();if(!RuPolicy.writable(now)||!tools.contains("create_instance"))throw new IOException("Write requires a local edit-only place.");
        JSONObject r=call("create_instance",args);String path=r.optString("path"),id=r.optString("id");
        if(path.isEmpty()||id.isEmpty()||BrainPolicy.hasSecret(path)||path.contains(token)||id.contains(token))throw new IOException("Write response unverified; inspect RuStudio before retrying.");
        return new JSONObject().put("path",path).put("id",id).toString();
    }
}
