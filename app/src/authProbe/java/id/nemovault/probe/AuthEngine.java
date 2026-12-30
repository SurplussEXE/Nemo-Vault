package id.nemovault.probe;

import android.content.Context;
import android.os.SystemClock;
import android.util.Base64;
import org.json.JSONObject;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.security.cert.Certificate;
import java.util.Enumeration;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** Narrow App Server bridge: no thread, command, patch, arbitrary RPC or raw logging API. */
final class AuthEngine implements AutoCloseable {
    private final Process child;
    private final BufferedWriter out;
    private final BlockingQueue<Object> incoming = new ArrayBlockingQueue<>(64);
    private final Thread reader;
    private static final Object EOF = new Object();
    private int nextId = 0;
    private JSONObject earlyCompletion;
    interface NotificationHandler { void onNotification(JSONObject event) throws Exception; }
    private NotificationHandler handler;
    interface DynamicHandler { JSONObject handle(JSONObject request) throws Exception; }
    private DynamicHandler dynamicHandler;
    void setDynamicHandler(DynamicHandler h){dynamicHandler=h;}
    private boolean handleDynamic(JSONObject msg)throws Exception{
        if(dynamicHandler==null||!"item/tool/call".equals(msg.optString("method")))return false;
        JSONObject result=dynamicHandler.handle(msg.getJSONObject("params"));
        send(new JSONObject().put("id",msg.get("id")).put("result",result));return true;
    }
    void setNotificationHandler(NotificationHandler handler) { this.handler = handler; }

    AuthEngine(Context context) throws Exception {
        File binary = new File(context.getApplicationInfo().nativeLibraryDir, "libcodex_probe.so");
        if (!binary.isFile() || !binary.canExecute()) throw new IOException("engine missing");
        File home = new File(context.getNoBackupFilesDir(), "codex-auth");
        File tmp = new File(context.getCacheDir(), "codex-auth-tmp");
        if ((!home.isDirectory() && !home.mkdirs()) || (!tmp.isDirectory() && !tmp.mkdirs()))
            throw new IOException("private profile unavailable");
        // Engine owns auth.json and refresh tokens. This client never reads them.
        File config = new File(home, "config.toml");
        try (FileOutputStream f = new FileOutputStream(config)) {
            f.write(("cli_auth_credentials_store = \"file\"\n").getBytes(StandardCharsets.UTF_8));
        }
        File ca = new File(home, "android-system-ca.pem");
        writeSystemRoots(ca);
        ProcessBuilder pb = new ProcessBuilder(binary.getAbsolutePath(), "--listen", "stdio://");
        pb.directory(home);
        pb.environment().clear();
        pb.environment().put("HOME", home.getAbsolutePath());
        pb.environment().put("CODEX_HOME", home.getAbsolutePath());
        pb.environment().put("TMPDIR", tmp.getAbsolutePath());
        pb.environment().put("PATH", "/system/bin");
        pb.environment().put("LD_LIBRARY_PATH", context.getApplicationInfo().nativeLibraryDir);
        pb.environment().put("LANG", "C.UTF-8");
        pb.environment().put("RUST_LOG", "off");
        pb.environment().put("SSL_CERT_FILE", ca.getAbsolutePath());
        pb.environment().put("CODEX_CA_CERTIFICATE", ca.getAbsolutePath());
        // Never retain raw stderr or stdout from an authenticated engine.
        pb.redirectError(new File("/dev/null"));
        child = pb.start();
        out = new BufferedWriter(new OutputStreamWriter(child.getOutputStream(), StandardCharsets.UTF_8));
        reader = new Thread(() -> {
            try (BufferedReader in = new BufferedReader(new InputStreamReader(child.getInputStream(), StandardCharsets.UTF_8))) {
                while (!Thread.currentThread().isInterrupted()) {
                    String line = boundedLine(in);
                    if (line == null) break;
                    if (!incoming.offer(new JSONObject(line), 5, TimeUnit.SECONDS)) break;
                }
            } catch (Exception ignored) {
                // Do not expose protocol data or exception messages.
            } finally {
                incoming.offer(EOF);
            }
        }, "codex-auth-rpc");
        reader.setDaemon(true);
        reader.start();
    }

    private static void writeSystemRoots(File file) throws Exception {
        KeyStore ks = KeyStore.getInstance("AndroidCAStore");
        ks.load(null);
        int count = 0;
        try (Writer w = new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.US_ASCII)) {
            Enumeration<String> aliases = ks.aliases();
            while (aliases.hasMoreElements()) {
                String alias = aliases.nextElement();
                if (!alias.startsWith("system:")) continue;
                Certificate cert = ks.getCertificate(alias);
                if (cert == null) continue;
                w.write("-----BEGIN CERTIFICATE-----\n");
                w.write(Base64.encodeToString(cert.getEncoded(), Base64.DEFAULT));
                w.write("-----END CERTIFICATE-----\n");
                count++;
            }
        }
        if (count == 0) throw new IOException("no Android system trust roots");
    }

    private static String boundedLine(BufferedReader in) throws IOException {
        StringBuilder b = new StringBuilder();
        int c;
        while ((c = in.read()) != -1) {
            if (c == '\n') return b.toString();
            if (b.length() >= 2 * 1024 * 1024) throw new IOException("protocol limit");
            b.append((char)c);
        }
        return b.length() == 0 ? null : b.toString();
    }

    void initialize() throws Exception { initialize(false); }

    void initialize(boolean chat) throws Exception {
        JSONObject client = new JSONObject().put("name", "nemo_vault").put("title", "Nemo Vault").put("version", chat ? "0.3.0" : "0.2.0");
        JSONObject params = new JSONObject().put("clientInfo", client);
        if (chat) params.put("capabilities", new JSONObject().put("experimentalApi", true));
        request("initialize", params, 45);
        send(new JSONObject().put("method", "initialized"));
    }

    JSONObject account(boolean refresh) throws Exception {
        return request("account/read", new JSONObject().put("refreshToken", refresh), 60);
    }

    JSONObject startLogin() throws Exception {
        earlyCompletion = null;
        return request("account/login/start", new JSONObject().put("type", "chatgptDeviceCode"), 60);
    }

    boolean awaitLogin(String id, AtomicBoolean cancel) throws Exception {
        long deadline = SystemClock.elapsedRealtime() + 15 * 60_000L;
        while (SystemClock.elapsedRealtime() < deadline) {
            if (cancel.get()) {
                request("account/login/cancel", new JSONObject().put("loginId", id), 15);
                return false;
            }
            JSONObject msg = earlyCompletion;
            earlyCompletion = null;
            if (msg == null) msg = receive(500);
            if (msg == null) continue;
            if (msg.has("method") && msg.has("id")) {
                send(new JSONObject().put("id", msg.get("id")).put("error", new JSONObject().put("code",-32601).put("message","Not supported by auth-only client")));
                continue;
            }
            if (!"account/login/completed".equals(msg.optString("method"))) continue;
            JSONObject params = msg.optJSONObject("params");
            if (params != null && id.equals(params.optString("loginId"))) return params.optBoolean("success", false);
        }
        request("account/login/cancel", new JSONObject().put("loginId", id), 15);
        return false;
    }

    void logout() throws Exception { request("account/logout", null, 60); }
    JSONObject limits() throws Exception { return request("account/rateLimits/read", null, 60); }

    JSONObject request(String method, JSONObject params, int seconds) throws Exception {
        int id = ++nextId;
        JSONObject message = new JSONObject().put("id", id).put("method", method);
        if (params != null) message.put("params", params);
        send(message);
        long deadline = SystemClock.elapsedRealtime() + seconds * 1000L;
        while (SystemClock.elapsedRealtime() < deadline) {
            JSONObject msg = receive(500);
            if (msg == null) continue;
            // Never accept server-initiated tool or approval requests in the auth-only build.
            if (msg.has("method")) {
                if (msg.has("id")) {
                    if(handleDynamic(msg))continue;
                    send(new JSONObject().put("id", msg.get("id")).put("error",
                        new JSONObject().put("code", -32601).put("message", "Not supported by text-only client")));
                    if (handler != null) throw new IOException("Unexpected server request in text-only chat");
                } else if ("account/login/completed".equals(msg.optString("method"))) {
                    earlyCompletion = msg;
                } else if (handler != null) {
                    handler.onNotification(msg);
                }
                continue;
            }
            if (msg.optInt("id", -1) != id) continue;
            if (msg.has("error")) throw new RpcRejected(method);
            return msg.getJSONObject("result");
        }
        throw new TimeoutException("request timeout");
    }

    void pumpNotification() throws Exception {
        JSONObject msg = receive(500);
        if (msg == null || !msg.has("method")) return;
        if (msg.has("id")) {
            if(handleDynamic(msg))return;
            send(new JSONObject().put("id", msg.get("id")).put("error", new JSONObject().put("code",-32601).put("message","Unsupported server request")));
            throw new IOException("Unexpected server request in text-only chat");
        }
        if (handler != null) handler.onNotification(msg);
    }

    private JSONObject receive(long millis) throws Exception {
        Object value = incoming.poll(millis, TimeUnit.MILLISECONDS);
        if (value == EOF || (value == null && !reader.isAlive())) throw new EOFException("engine stopped");
        return (JSONObject)value;
    }

    private void send(JSONObject message) throws IOException {
        out.write(message.toString()); out.newLine(); out.flush();
    }

    @Override public void close() {
        child.destroy();
        try {
            if (!child.waitFor(1500, TimeUnit.MILLISECONDS)) child.destroyForcibly();
        } catch (InterruptedException e) {
            child.destroyForcibly();
            Thread.currentThread().interrupt();
        } finally {
            reader.interrupt();
            try { out.close(); } catch (IOException ignored) {}
            incoming.clear();
            earlyCompletion = null;
        }
    }

    static final class RpcRejected extends IOException {
        final String operation;
        RpcRejected(String operation) { super("App Server rejected request"); this.operation = operation; }
    }
}
