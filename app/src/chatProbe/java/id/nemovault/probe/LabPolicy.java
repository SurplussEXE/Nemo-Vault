package id.nemovault.probe;

import org.json.JSONObject;
import java.io.*;
import java.nio.*;
import java.nio.charset.*;
import java.util.*;
import java.util.zip.*;

/** Bounded text practice and inert, explicitly reviewed skill imports. */
final class LabPolicy {
    static final int MAX_SKILL=12000, MAX_ATTEMPTS=3, MAX_OUTPUT=16000;
    static String checked(String s,int max,String name){
        s=s.trim();
        if(s.isEmpty()||s.length()>max||s.indexOf('\0')>=0)throw new IllegalArgumentException("Invalid "+name+" (limit "+max+" characters).");
        if(BrainPolicy.hasSecret(s))throw new IllegalArgumentException("Possible secret detected. Remove it first.");
        return s;
    }
    static JSONObject exercise(String task,String mode,String expected,String feedback)throws Exception{
        if(!"Exact".equals(mode)&&!"Contains".equals(mode))throw new IllegalArgumentException("Unknown check.");
        return new JSONObject().put("task",checked(task,4000,"task")).put("mode",mode)
            .put("expected",checked(expected,1000,"criterion")).put("feedback",feedback.trim().isEmpty()?"":checked(feedback,1600,"feedback"));
    }
    static boolean passes(String mode,String expected,String actual){
        if("Exact".equals(mode))return expected.trim().equals(actual.trim());
        if("Contains".equals(mode))return !expected.isEmpty()&&actual.contains(expected);
        return false;
    }
    static String prompt(JSONObject exercise){
        String task=exercise.optString("task"), feedback=exercise.optString("feedback");
        return "Text-only practice task. Follow the user's task; no tools or execution are available.\n\n"+task+
            (feedback.isEmpty()?"":"\n\nUser-reviewed feedback from prior practice:\n"+feedback);
    }
    static byte[] readBounded(InputStream in,int max)throws IOException{
        ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buf=new byte[4096];int n;
        while((n=in.read(buf))!=-1){if(n>max-out.size())throw new IOException("File exceeds import limit");out.write(buf,0,n);}
        return out.toByteArray();
    }
    static String decode(byte[] bytes)throws Exception{
        return checked(StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString(),MAX_SKILL,"skill");
    }
    static String importText(InputStream in)throws Exception{
        byte[] data=readBounded(in,262144);
        if(data.length<4||data[0]!='P'||data[1]!='K'||data[2]!=3||data[3]!=4)return decode(data);
        String skill=null;int total=0,count=0;Set<String> paths=new HashSet<>();
        try(ZipInputStream zip=new ZipInputStream(new ByteArrayInputStream(data))){
            ZipEntry e;
            while((e=zip.getNextEntry())!=null){
                String name=e.getName();
                if(++count>32||name.length()>200||name.startsWith("/")||name.contains("\\")||name.contains(":")||name.indexOf('\0')>=0)throw new IOException("Unsafe archive member");
                String clean=name.endsWith("/")?name.substring(0,name.length()-1):name;
                for(String part:clean.split("/",-1))if(part.isEmpty()||part.equals(".")||part.equals(".."))throw new IOException("Unsafe archive path");
                if(!paths.add(clean))throw new IOException("Duplicate archive member");
                byte[] member=readBounded(zip,131072-total);total+=member.length;
                if(!e.isDirectory()&&(clean.equals("SKILL.md")||clean.endsWith("/SKILL.md"))){
                    if(skill!=null)throw new IOException("Only one SKILL.md per archive is supported");skill=decode(member);
                }
                zip.closeEntry();
            }
        }
        if(skill==null)throw new IOException("ZIP must contain one SKILL.md");
        return skill;
    }
}
