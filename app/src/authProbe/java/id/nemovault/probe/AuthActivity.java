package id.nemovault.probe;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;
import android.widget.*;
import org.json.JSONObject;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** Personal device-code authentication test. No user prompt or tool execution is exposed. */
public final class AuthActivity extends Activity {
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final AtomicBoolean cancel = new AtomicBoolean();
    private TextView status, code, usage;
    private Button login, browser, refresh, logout, limits, stop, chat;
    private boolean busy = false, signedIn = false, known = false;
    private volatile boolean destroyed = false;
    private volatile AuthEngine active;
    private static final String VERIFY = "https://auth.openai.com/codex/device";

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        getWindow().setStatusBarColor(NemoUi.BG);
        getWindow().setNavigationBarColor(NemoUi.BG);
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(NemoUi.BG);
        scroll.setFillViewport(true);
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        int pad = (int)(24 * getResources().getDisplayMetrics().density);
        panel.setPadding(pad,pad,pad,pad);
        scroll.addView(panel);
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.nemo_brand);
        logo.setContentDescription("Nemo Vault");
        panel.addView(logo,new LinearLayout.LayoutParams(pad*3,pad*3));
        text(panel,"Nemo Vault",32,0xffffffff).setText(NemoUi.brand("Nemo Vault"));
        text(panel,"A brain that grows with you.",18,NemoUi.ACCENT);
        text(panel,"ChatGPT sign-in · personal runtime test",19,0xffffffff);
        text(panel,"We follow OpenAI’s ChatGPT usage policies.\nFree to use. Powered by Codex.\nNemo Vault charges no fees. Codex access, usage limits and any applicable subscription or AI usage charges are managed by OpenAI.",14,0xffdddddd);
        text(panel,"Independent project; not endorsed by OpenAI. Official device-code authorization only. Your password stays in the browser; local credentials are managed by Codex in this app's private, non-backup storage. Chat and agent workspace use explicit tool permissions.",14,0xffbbbbbb);
        text(panel,"Android "+android.os.Build.VERSION.RELEASE+" · "+java.util.Arrays.toString(android.os.Build.SUPPORTED_ABIS),13,0xffbbbbbb);
        status = text(panel,"Checking engine…",17,0xffffffff);
        login = button(panel,"Continue with ChatGPT",()->start("login"));NemoUi.primary(login);
        code = text(panel,"",24,NemoUi.ACCENT);
        code.setVisibility(View.GONE);
        text(panel,"Only enter a code you personally requested in Nemo Vault. Do not send it to anyone. Enable device-code login in ChatGPT Security settings if required by your account or workspace.",13,0xffbbbbbb);
        browser = button(panel,"Open official sign-in page",()->{
            try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(VERIFY))); }
            catch(android.content.ActivityNotFoundException e){ status.setText("No browser available. Open "+VERIFY+" manually."); }
        });
        stop = button(panel,"Cancel sign-in",()->{
            cancel.set(true);
            clearCode();
            status.setText("Cancelling sign-in…");
            stop.setEnabled(false);
        });
        refresh = button(panel,"Refresh account status",()->start("refresh"));
        limits = button(panel,"Check actual usage limits",()->start("limits"));
        logout = button(panel,"Sign out",()->new android.app.AlertDialog.Builder(this)
            .setTitle("Sign out of Nemo Vault?")
            .setMessage("Codex will remove its saved authorization for this app.")
            .setNegativeButton("Cancel",null).setPositiveButton("Sign out",(d,w)->start("logout")).show());
        if ((getPackageName().endsWith(".chat") || getPackageName().endsWith(".brain") || getPackageName().endsWith(".train") || getPackageName().endsWith(".agents") || getPackageName().endsWith(".studio") || getPackageName().endsWith(".work") || getPackageName().endsWith(".team"))) {
            chat = button(panel,"Open Codex Chat",()->{
                if (!busy && signedIn) startActivity(new Intent().setClassName(getPackageName(),"id.nemovault.probe.ChatActivity"));
            });
        }
        usage = text(panel,"",14,0xffdddddd);
        setContentView(scroll);
        controls();
        start("status");
    }

    private void start(String action) {
        if (busy || destroyed) return;
        busy = true;
        cancel.set(false);
        clearCode();
        usage.setText("");
        status.setText("Connecting to packaged Codex…");
        controls();
        if ("login".equals(action)) { stop.setVisibility(View.VISIBLE); stop.setEnabled(true); }
        worker.execute(()->{
            String stage = "engine startup";
            try (AuthEngine engine = new AuthEngine(getApplicationContext())) {
                active = engine;
                if (destroyed) return;
                stage = "initialize";
                engine.initialize();
                stage = "account/read";
                JSONObject before = engine.account(false);
                boolean already = isChatGPT(before);
                if ("login".equals(action) && !already && before.isNull("account") && !cancel.get()) {
                    stage = "device-code request";
                    JSONObject ticket = engine.startLogin();
                    String id = ticket.getString("loginId");
                    String verification = ticket.getString("verificationUrl");
                    String userCode = ticket.getString("userCode");
                    if (!"chatgptDeviceCode".equals(ticket.getString("type")) ||
                        !VERIFY.equals(verification) || !userCode.matches("[A-Za-z0-9-]{4,32}")) {
                        cancel.set(true);
                        throw new java.io.IOException("unexpected login response");
                    }
                    ui(()->{
                        if (!cancel.get()) {
                            status.setText("Waiting for your authorization in the browser. Code expires in 15 minutes.");
                            code.setText(userCode);
                            code.setVisibility(View.VISIBLE);
                            browser.setVisibility(View.VISIBLE);
                            browser.setEnabled(true);
                        }
                    });
                    stage = "device-code authorization";
                    boolean ok = engine.awaitLogin(id,cancel);
                    ui(this::clearCode);
                    stage = "account/read after sign-in";
                    JSONObject actual = engine.account(false);
                    showAccount(actual, ok ? "Authorization completed." : cancel.get() ? "Sign-in cancelled." : "Sign-in not completed or expired.");
                } else if ("logout".equals(action)) {
                    stage = "account/logout";
                    engine.logout();
                    stage = "account/read after logout";
                    showAccount(engine.account(false), "Sign-out requested.");
                } else if ("limits".equals(action)) {
                    if (!already) { showAccount(before,"Sign in first."); }
                    else {
                        stage = "account/rateLimits/read";
                        JSONObject result = engine.limits();
                        JSONObject snapshot = result.optJSONObject("rateLimits");
                        String values = formatLimits(snapshot);
                        showAccount(before,"Usage checked.");
                        ui(()->usage.setText(values));
                    }
                } else {
                    showAccount("refresh".equals(action) ? engine.account(true) : before,
                        cancel.get() ? "Sign-in cancelled." : "");
                }
            } catch(Exception failure) {
                final String where = stage;
                final String detail = failure instanceof AuthEngine.RpcRejected
                    ? "App Server rejected the request. Check device-code permissions, account restrictions and connectivity."
                    : failure instanceof TimeoutException
                    ? "Request timed out. Retry after checking your connection."
                    : "Engine or protocol unavailable. Retry; no credentials or raw logs are displayed.";
                ui(()->{
                    known=false; signedIn=false; clearCode();
                    status.setText("BLOCKED · "+where+"\n"+detail);
                });
            } finally {
                active=null;
                ui(()->{busy=false;clearCode();controls();});
            }
        });
    }

    private static boolean isChatGPT(JSONObject result) {
        JSONObject account = result.optJSONObject("account");
        return account != null && "chatgpt".equals(account.optString("type"));
    }

    private void showAccount(JSONObject result, String prefix) {
        JSONObject account = result.optJSONObject("account");
        boolean chat = isChatGPT(result);
        boolean recognized = chat || (result.has("account") && result.isNull("account") && result.optBoolean("requiresOpenaiAuth",false));
        String plan = chat ? account.optString("planType","not reported") : "";
        if (!plan.matches("[A-Za-z0-9_-]{1,40}")) plan="not reported";
        final String message = (prefix.isEmpty() ? "" : prefix+"\n") + (chat
            ? "SIGNED IN · ChatGPT\nPlan: "+plan+"\nConfirmed by account/read. Command sandbox remains unverified."
            : recognized ? "SIGNED OUT · Ready for ChatGPT login." : "Account state unsupported or unknown. No tasks may run.");
        ui(()->{known=recognized;signedIn=chat;status.setText(message);});
    }

    private static String formatLimits(JSONObject snapshot) {
        if (snapshot == null) return "Usage snapshot unavailable.";
        StringBuilder b = new StringBuilder("Reported usage (not a token estimate):");
        for (String key : new String[]{"primary","secondary"}) {
            JSONObject window = snapshot.optJSONObject(key);
            if (window == null || !(window.opt("usedPercent") instanceof Number)) continue;
            int percent=window.optInt("usedPercent",-1);
            if (percent<0 || percent>100) continue;
            b.append("\n").append(key).append(": ").append(percent).append("% used");
            if(window.optLong("windowDurationMins",0)>0) b.append(" / ").append(window.optLong("windowDurationMins")).append(" min");
        }
        return b.toString().equals("Reported usage (not a token estimate):") ? "Usage windows not reported." : b.toString();
    }

    private void controls() {
        if (chat != null) chat.setEnabled(!busy && signedIn);
        login.setEnabled(!busy && known && !signedIn);
        refresh.setEnabled(!busy);
        logout.setEnabled(!busy && (signedIn || !known));
        limits.setEnabled(!busy && signedIn);
        browser.setVisibility(View.GONE);
        stop.setVisibility(View.GONE);
    }

    private void clearCode() {
        code.setText("");
        code.setVisibility(View.GONE);
        browser.setVisibility(View.GONE);
    }

    private void ui(Runnable r) {
        runOnUiThread(()->{if (!destroyed && !isFinishing() && !isDestroyed()) r.run();});
    }

    private TextView text(LinearLayout panel,String value,int size,int color) {
        TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setTextColor(color);
        t.setPadding(0,10,0,10);panel.addView(t);return t;
    }

    private Button button(LinearLayout panel,String title,Runnable action) {
        Button b=NemoUi.button(this,title,action);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=NemoUi.dp(this,8);panel.addView(b,lp);return b;
    }

    @Override protected void onDestroy() {
        destroyed=true;
        cancel.set(true);
        worker.shutdownNow();
        // Interrupting the worker unwinds try-with-resources and terminates the child process.
        super.onDestroy();
    }
}
