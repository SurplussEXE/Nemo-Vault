package id.nemovault.probe;

import android.content.Context;
import android.os.Build;
import org.json.JSONObject;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.*;

/** Read-only compatibility gate. No auth, prompts, shell, raw protocol logs or user data. */
public final class EngineProbe {
    public static String run(Context context) throws Exception { return run(context, false); }
    // Only the instrumentation test may request stderr from the clean, offline profile.
    static String runForTest(Context context) throws Exception { return run(context, true); }
    private static String run(Context context, boolean testDiagnostics) throws Exception {
        File binary = new File(context.getApplicationInfo().nativeLibraryDir, "libcodex_probe.so");
        if (!binary.isFile() || !binary.canExecute()) throw new IOException("Packaged engine missing or not executable");
        File home = java.nio.file.Files.createTempDirectory(context.getCacheDir().toPath(), "runtime-probe-").toFile();
        Process process = null;
        ExecutorService reader = Executors.newSingleThreadExecutor();
        try {
            ProcessBuilder pb = new ProcessBuilder(binary.getAbsolutePath(), "--listen", "stdio://");
            pb.directory(home);
            pb.environment().clear();
            pb.environment().put("HOME", home.getAbsolutePath());
            pb.environment().put("CODEX_HOME", home.getAbsolutePath());
            pb.environment().put("TMPDIR", home.getAbsolutePath());
            pb.environment().put("PATH", "/system/bin");
            pb.environment().put("LD_LIBRARY_PATH", context.getApplicationInfo().nativeLibraryDir);
            pb.environment().put("LANG", "C.UTF-8");
            // Do not log raw engine output. Redirect stderr into a bounded-lifetime private file.
            pb.redirectError(new File(home, "stderr.txt"));
            process = pb.start();
            final Process child = process;
            Future<String> probe = reader.submit(() -> {
                try (BufferedReader in = new BufferedReader(new InputStreamReader(child.getInputStream(), StandardCharsets.UTF_8));
                     BufferedWriter out = new BufferedWriter(new OutputStreamWriter(child.getOutputStream(), StandardCharsets.UTF_8))) {
                    send(out, new JSONObject().put("id",1).put("method","initialize").put("params",
                        new JSONObject().put("clientInfo",new JSONObject().put("name","nemo_vault_probe")
                            .put("title","Nemo Vault Runtime Probe").put("version","0.1.0"))));
                    JSONObject init = response(in,1);
                    send(out,new JSONObject().put("method","initialized"));
                    send(out,new JSONObject().put("id",2).put("method","account/read")
                            .put("params",new JSONObject().put("refreshToken",false)));
                    JSONObject account = response(in,2);
                    if (!account.has("account") || !account.isNull("account") || !account.optBoolean("requiresOpenaiAuth",false))
                        throw new IOException("Unexpected authentication state in clean profile");
                    String platform = init.optString("platformOs", "not reported");
                    return "PASS: official App Server initialize + clean account/read"
                            + "\nAndroid API " + Build.VERSION.SDK_INT + " · " + Build.SUPPORTED_ABIS[0]
                            + "\nEngine reports: " + platform
                            + "\nLogin, chat and command sandbox remain NOT VERIFIED.";
                }
            });
            try { return probe.get(45, TimeUnit.SECONDS); }
            catch (TimeoutException e) { probe.cancel(true); throw new IOException("App Server timed out"); }
            catch (ExecutionException e) {
                String exit = process.waitFor(500, TimeUnit.MILLISECONDS)
                        ? Integer.toString(process.exitValue()) : "still running";
                String detail = "App Server handshake failed; exit=" + exit
                        + "; cause=" + e.getCause().getClass().getSimpleName();
                if (testDiagnostics) detail += "; clean-profile stderr: " + diagnosticStderr(home, binary);
                throw new IOException(detail, e.getCause());
            }
        } finally {
            if (process != null) {
                process.destroy();
                if (!process.waitFor(2, TimeUnit.SECONDS)) { process.destroyForcibly(); process.waitFor(2, TimeUnit.SECONDS); }
            }
            reader.shutdownNow();
            remove(home);
        }
    }
    private static String diagnosticStderr(File home, File binary) throws IOException {
        // Instrumentation uses a fresh profile and no INTERNET permission. No stdout or auth data logged.
        try (InputStream input = new FileInputStream(new File(home, "stderr.txt"))) {
            byte[] bytes = new byte[2048];
            int count = input.read(bytes);
            if (count <= 0) return "(empty)";
            String value = new String(bytes, 0, count, StandardCharsets.UTF_8)
                    .replace(home.getAbsolutePath(), "[profile]")
                    .replace(binary.getAbsolutePath(), "[engine]")
                    .replaceAll("[\\p{Cntrl}&&[^\\r\\n\\t]]", "?");
            return value;
        }
    }
    private static void send(BufferedWriter out, JSONObject message) throws IOException {
        out.write(message.toString()); out.newLine(); out.flush();
    }
    private static JSONObject response(BufferedReader in, int id) throws Exception {
        for (int i=0;i<128;i++) {
            String line=in.readLine();
            if(line==null) throw new EOFException("App Server exited before response");
            if(line.length()>1024*1024) throw new IOException("Response too large");
            JSONObject msg=new JSONObject(line);
            if(msg.optInt("id",-1)==id) {
                if(msg.has("error")) throw new IOException("App Server rejected request");
                return msg.getJSONObject("result");
            }
        }
        throw new IOException("Response not found");
    }
    private static void remove(File f) { File[] children=f.listFiles(); if(children!=null) for(File c:children) remove(c); f.delete(); }
    private EngineProbe() {}
}
