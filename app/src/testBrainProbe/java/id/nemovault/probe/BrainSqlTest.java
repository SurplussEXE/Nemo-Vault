package id.nemovault.probe;
import org.junit.Test;
import java.sql.*;
import static org.junit.Assert.*;
public class BrainSqlTest {
    private void insert(Connection c,String owner,String id,String title,String body)throws Exception{
        try(PreparedStatement p=c.prepareStatement("INSERT INTO memories(owner,id,title,body,category,tags,source,project,confidence,pinned,locked,created,updated,title_norm,body_norm) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)")){
            p.setString(1,owner);p.setString(2,id);p.setString(3,title);p.setString(4,body);p.setString(5,"Fact");p.setString(6,"");p.setString(7,"Manual");p.setString(8,"");p.setInt(9,100);p.setInt(10,0);p.setInt(11,0);p.setLong(12,1);p.setLong(13,1);p.setString(14,BrainPolicy.norm(title));p.setString(15,BrainPolicy.norm(body));p.executeUpdate();
        }
    }
    private int query(Connection c,String sql,String... args)throws Exception{
        try(PreparedStatement p=c.prepareStatement(sql)){for(int i=0;i<args.length;i++)p.setString(i+1,args[i]);try(ResultSet r=p.executeQuery()){int n=0;while(r.next())n++;return n;}}
    }
    @Test public void accountIsolationSearchEditAndForget()throws Exception{
        try(Connection c=DriverManager.getConnection("jdbc:sqlite::memory:")){
            try(Statement s=c.createStatement()){for(String sql:new String[]{BrainSql.CREATE,BrainSql.FTS,BrainSql.FTS_INSERT,BrainSql.FTS_DELETE,BrainSql.FTS_UPDATE})s.execute(sql);}
            insert(c,"ownerA","same","Roblox","Orange Roblox");insert(c,"ownerB","same","Roblox","Blue Roblox");
            assertEquals(1,query(c,BrainSql.SEARCH,"roblox*","ownerA","","","100"));
            assertEquals(0,query(c,BrainSql.SEARCH,"blue*","ownerA","","","100"));
            assertEquals(1,query(c,BrainSql.LIST,"ownerB","","","100"));
            try(PreparedStatement p=c.prepareStatement("UPDATE memories SET locked=1,updated=2 WHERE "+BrainSql.FLAG_WHERE)){p.setString(1,"ownerA");p.setString(2,"same");p.setString(3,"1");assertEquals(1,p.executeUpdate());}
            try(PreparedStatement p=c.prepareStatement("DELETE FROM memories WHERE "+BrainSql.DELETE_WHERE)){p.setString(1,"ownerA");p.setString(2,"same");p.setString(3,"2");assertEquals(0,p.executeUpdate());}
            try(Statement s=c.createStatement()){s.executeUpdate("UPDATE memories SET locked=0,body='Green Roblox',body_norm='green roblox',updated=3 WHERE owner='ownerA' AND id='same'");}
            assertEquals(0,query(c,BrainSql.SEARCH,"orange*","ownerA","","","100"));assertEquals(1,query(c,BrainSql.SEARCH,"green*","ownerA","","","100"));
            try(PreparedStatement p=c.prepareStatement("DELETE FROM memories WHERE "+BrainSql.DELETE_WHERE)){p.setString(1,"ownerA");p.setString(2,"same");p.setString(3,"3");assertEquals(1,p.executeUpdate());}
            assertEquals(0,query(c,BrainSql.SEARCH,"roblox*","ownerA","","","100"));assertEquals(1,query(c,BrainSql.SEARCH,"roblox*","ownerB","","","100"));
        }
    }
}
