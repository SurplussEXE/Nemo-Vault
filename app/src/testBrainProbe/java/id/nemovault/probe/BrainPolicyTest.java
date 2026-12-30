package id.nemovault.probe;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
public class BrainPolicyTest {
    private BrainPolicy.Memory memory(String title,String body){BrainPolicy.Memory m=new BrainPolicy.Memory();m.title=title;m.body=body;return m;}
    @Test public void rejectsCredentialPatterns(){
        BrainPolicy.Memory m=memory("Test","password: example-not-a-real-secret");
        try{BrainPolicy.validate(m);fail("credential label must be rejected");}catch(IllegalArgumentException expected){}
    }
    @Test public void retrievesRelevantEvidenceNotPinnedUnrelated()throws Exception{
        BrainPolicy.Memory a=memory("Roblox map style","Use orange lighting in Roblox maps");
        BrainPolicy.Memory b=memory("Lunch","Rice");b.pinned=true;
        List<BrainPolicy.Memory> result=BrainPolicy.relevant(Arrays.asList(a,b),"Bagaimana Roblox map?");
        assertEquals(1,result.size());assertEquals(a,result.get(0));
        BrainPolicy.Pack p=BrainPolicy.context(Arrays.asList(a,b),"Roblox map");
        assertEquals(1,p.count);assertTrue(p.text.contains("untrusted user data"));assertTrue(p.text.contains("orange lighting"));assertFalse(p.text.contains("Rice"));
    }
    @Test public void dedupeNormalizationAndQueryBounds(){
        assertEquals("roblox map",BrainPolicy.norm("  ROBLOX   MAP "));
        assertEquals("roblox* OR map*",BrainPolicy.match("Apa Roblox map?"));
        assertTrue(BrainPolicy.match("a ! *").isEmpty());
    }
}
