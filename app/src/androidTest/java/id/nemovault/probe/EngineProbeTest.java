package id.nemovault.probe;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.assertTrue;
@RunWith(AndroidJUnit4.class)
public class EngineProbeTest {
    @Test public void realPackagedEngineHandshake() throws Exception {
        String result=EngineProbe.runForTest(InstrumentationRegistry.getInstrumentation().getTargetContext());
        assertTrue(result,result.startsWith("PASS: official App Server"));
    }
}
