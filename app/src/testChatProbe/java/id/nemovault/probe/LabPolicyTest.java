package id.nemovault.probe;
import org.junit.Test;
import static org.junit.Assert.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.zip.*;
import java.sql.*;

public class LabPolicyTest {
    @Test public void realCriterionIsCaseSensitive()throws Exception{
        assertFalse(LabPolicy.passes("Exact","NEMO","nemo"));
        assertTrue(LabPolicy.passes("Exact","NEMO"," NEMO\n"));
        assertTrue(LabPolicy.passes("Contains","NEMO","Hello NEMO."));
        assertFalse(LabPolicy.passes("Contains","","anything"));
        assertFalse(LabPolicy.prompt(LabPolicy.exercise("Return a word","Exact","secretexpected","try uppercase")).contains("secretexpected"));
        assertEquals(3,LabPolicy.MAX_ATTEMPTS);
    }
    private byte[] zip(String path,String body)throws Exception{
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        try(ZipOutputStream z=new ZipOutputStream(out)){z.putNextEntry(new ZipEntry(path));z.write(body.getBytes(StandardCharsets.UTF_8));z.closeEntry();}
        return out.toByteArray();
    }
    @Test public void importsTextAndZip()throws Exception{
        assertEquals("Hello",LabPolicy.importText(new ByteArrayInputStream("Hello".getBytes(StandardCharsets.UTF_8))));
        assertEquals("Guide",LabPolicy.importText(new ByteArrayInputStream(zip("skill/SKILL.md","Guide"))));
    }
    @Test public void rejectsUnsafeArchive()throws Exception{
        for(String path:new String[]{"../SKILL.md","/SKILL.md","a/../SKILL.md","a\\SKILL.md","not.md"}){
            try{LabPolicy.importText(new ByteArrayInputStream(zip(path,"Guide")));fail(path);}catch(IOException expected){}
        }
    }
    @Test public void rejectsOversizeAndCredentials()throws Exception{
        try{LabPolicy.importText(new ByteArrayInputStream(new byte[262145]));fail();}catch(IOException expected){}
        try{LabPolicy.checked("password: example123",100,"skill");fail();}catch(IllegalArgumentException expected){}
    }
    @Test public void scopedSqlDoesNotRevealOtherOwner()throws Exception{
        try(Connection c=DriverManager.getConnection("jdbc:sqlite::memory:");Statement s=c.createStatement()){
            s.execute(LabStore.CREATE);
            s.execute("INSERT INTO records VALUES('a','skill','id','g','one',1),('b','skill','id','g','two',2),('a','attempt','id','g','attempt',3)");
            try(PreparedStatement p=c.prepareStatement(LabStore.LIST)){p.setString(1,"a");p.setString(2,"skill");try(ResultSet r=p.executeQuery()){assertTrue(r.next());assertEquals("one",r.getString(1));assertFalse(r.next());}}
            try(PreparedStatement p=c.prepareStatement(LabStore.COUNT)){p.setString(1,"a");p.setString(2,"attempt");p.setString(3,"g");try(ResultSet r=p.executeQuery()){assertTrue(r.next());assertEquals(1,r.getInt(1));}}
        }
    }
}
