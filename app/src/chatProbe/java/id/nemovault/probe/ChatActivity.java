package id.nemovault.probe;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.View;
import android.view.WindowManager;
import android.widget.*;
import org.json.*;
import java.io.File;
import java.io.IOException;
import java.io.EOFException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** A personal, text-only Codex chat. No local actions or tools are enabled. */
public final class ChatActivity extends Activity {
    private static final int ORANGE=0xffff711d, WHITE=0xffeeeeee;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final AtomicBoolean stopRequested=new AtomicBoolean();
    private volatile boolean destroyed;
    private boolean busy,ready,threadStarted;
    private AuthEngine engine; // accessed on worker only
    private String threadId,liveIdentity,ownerKey;
    private String conversationId=UUID.randomUUID().toString();
    private final StringBuilder transcript=new StringBuilder();
    private int turns;
    private ChatHistory history;
    private BrainStore brainStore;
    private LabStore labStore;
    private Button trainButton,skillButton;
    private String pendingSkillId="";
    private String pendingSkillOwner="";
    private static final int IMPORT_SKILL=701;
    private BrainPanel brainPanel;
    private Button brainButton,saveLesson;
    private CheckBox useMemory;
    private String lastCompletedAnswer="";
    private boolean sendingTurn;
    private LinearLayout root;
    private TextView status,conversation,mode;
    private Spinner models,efforts;
    private EditText input;
    private ScrollView scroll;
    private Button send,stop,newChat,historyButton;
    private final List<Model> available=new ArrayList<>();
    private List<String> currentEfforts=new ArrayList<>();

    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        getWindow().setStatusBarColor(0xff101010);getWindow().setNavigationBarColor(0xff101010);
        root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(16),dp(12),dp(16),dp(12));root.setBackgroundColor(0xff101010);
        TextView title=label("Nemo Vault / Chat",24,WHITE);root.addView(title);
        mode=label("Text-only · Local tools disabled",13,ORANGE);root.addView(mode);
        status=label("Checking account and model catalog…",14,WHITE);root.addView(status);
        LinearLayout modelRow=new LinearLayout(this);modelRow.setOrientation(LinearLayout.HORIZONTAL);
        models=new Spinner(this);efforts=new Spinner(this);
        modelRow.addView(models,new LinearLayout.LayoutParams(0,dp(48),1.65f));modelRow.addView(efforts,new LinearLayout.LayoutParams(0,dp(48),1.35f));root.addView(modelRow);
        models.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){
            public void onItemSelected(AdapterView<?> parent,View view,int index,long id){updateEfforts(index);}
            public void onNothingSelected(AdapterView<?> p){}
        });
        LinearLayout actions=new LinearLayout(this);
        newChat=button("New chat",()->startNew());historyButton=button("History",()->openHistory());Button back=button("Account",()->finish());
        actions.addView(newChat,new LinearLayout.LayoutParams(0,dp(48),1));actions.addView(historyButton,new LinearLayout.LayoutParams(0,dp(48),1));actions.addView(back,new LinearLayout.LayoutParams(0,dp(48),1));root.addView(actions);
        if(getPackageName().endsWith(".brain")||getPackageName().endsWith(".train")){
            LinearLayout brainRow=new LinearLayout(this);
            brainButton=button("Brain Vault",()->{brainPanel=newBrainPanel();brainPanel.show();});
            saveLesson=button("Review last reply",()->{
                BrainPolicy.Memory draft=new BrainPolicy.Memory();
                draft.category="Lesson";draft.source=lastCompletedAnswer.length()>BrainPolicy.MAX_BODY?"Reviewed Codex reply (first 1600 characters)":"Reviewed Codex reply";draft.confidence=50;
                draft.body=lastCompletedAnswer.substring(0,Math.min(lastCompletedAnswer.length(),BrainPolicy.MAX_BODY));
                brainPanel=newBrainPanel();brainPanel.edit(draft);
            });
            brainRow.addView(brainButton,new LinearLayout.LayoutParams(0,dp(46),1));brainRow.addView(saveLesson,new LinearLayout.LayoutParams(0,dp(46),1));root.addView(brainRow);
            useMemory=new CheckBox(this);useMemory.setText("Retrieve Brain memory (review before send)");useMemory.setTextColor(WHITE);useMemory.setTextSize(13);useMemory.setChecked(false);root.addView(useMemory);
        }
        if(getPackageName().endsWith(".train")){
            LinearLayout labRow=new LinearLayout(this);
            trainButton=button("Training Lab",()->openLab());skillButton=button("Skill Library",()->openSkills());
            labRow.addView(trainButton,new LinearLayout.LayoutParams(0,dp(46),1));labRow.addView(skillButton,new LinearLayout.LayoutParams(0,dp(46),1));root.addView(labRow);
            labStore=new LabStore(getApplicationContext());
        }
        scroll=new ScrollView(this);scroll.setFillViewport(true);
        conversation=label("Send a message to the official Codex engine.",16,WHITE);conversation.setTextIsSelectable(true);scroll.addView(conversation);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        input=new EditText(this);input.setTextColor(WHITE);input.setHintTextColor(0xff999999);input.setHint("Message Codex");input.setMinLines(2);input.setMaxLines(5);
        input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(8000)});
        root.addView(input,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout row=new LinearLayout(this);send=button("Send",()->submit());stop=button("Stop",()->{stopRequested.set(true);stop.setEnabled(false);status.setText("Stopping…");});
        row.addView(send,new LinearLayout.LayoutParams(0,dp(50),1));row.addView(stop,new LinearLayout.LayoutParams(0,dp(50),1));root.addView(row);
        setContentView(root);history=new ChatHistory(getApplicationContext());if(brainButton!=null)brainStore=new BrainStore(getApplicationContext());connect();
    }

    private int dp(int n){return (int)(getResources().getDisplayMetrics().density*n+.5f);}
    private TextView label(String s,int size,int color){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setPadding(0,dp(5),0,dp(5));return t;}
    private Button button(String s,Runnable r){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setOnClickListener(v->r.run());return b;}
    private void ui(Runnable r){runOnUiThread(()->{if(!destroyed&&!isFinishing()&&!isDestroyed())r.run();});}
    private void controls(){
        send.setEnabled(ready&&!busy&&turns<20&&transcript.length()<200000);
        stop.setEnabled(busy&&ready&&sendingTurn);
        if(brainButton!=null){boolean enabled=ready&&!busy&&ownerKey!=null;brainButton.setEnabled(enabled);saveLesson.setEnabled(enabled&&!lastCompletedAnswer.isEmpty());useMemory.setEnabled(enabled);}
        if(trainButton!=null){boolean enabled=ready&&!busy&&ownerKey!=null;trainButton.setEnabled(enabled);skillButton.setEnabled(enabled);}
        newChat.setEnabled(!busy);historyButton.setEnabled(!busy&&ready&&ownerKey!=null);
        models.setEnabled(ready&&!busy&&!threadStarted);efforts.setEnabled(ready&&!busy);input.setEnabled(ready&&!busy);
    }

    private void connect(){
        busy=true;ready=false;controls();
        worker.execute(()->{
            String stage="engine startup";
            try{
                closeEngine();engine=new AuthEngine(getApplicationContext());engine.initialize(true);
                stage="account/read";
                JSONObject account=engine.account(false);
                liveIdentity=identity(account);
                ownerKey=storageKey(account);
                if(!isSignedIn(account))throw new IOException("Not signed in");
                stage="model/list";
                List<Model> catalog=new ArrayList<>();String cursor=null;
                for(int page=0;page<4;page++){
                    JSONObject p=new JSONObject().put("limit",50).put("includeHidden",false);
                    if(cursor!=null)p.put("cursor",cursor);
                    JSONObject result=engine.request("model/list",p,60);
                    JSONArray data=result.getJSONArray("data");
                    for(int i=0;i<data.length();i++){
                        JSONObject m=data.getJSONObject(i);if(m.optBoolean("hidden",false))continue;
                        Model model=new Model(m);if(!model.id.isEmpty())catalog.add(model);
                    }
                    cursor=result.optString("nextCursor","");if(cursor.isEmpty()||"null".equals(cursor))break;
                }
                if(catalog.isEmpty())throw new IOException("Model catalog is empty");
                final List<Model> actual=catalog;
                ui(()->{
                    available.clear();available.addAll(actual);
                    List<String> names=new ArrayList<>();int index=0;
                    for(int i=0;i<available.size();i++){names.add(available.get(i).name);if(available.get(i).isDefault)index=i;}
                    models.setAdapter(adapter(names));models.setSelection(index);updateEfforts(index);
                    ready=true;busy=false;threadStarted=false;turns=0;
                    status.setText("Ready · "+(ownerKey==null?"history disabled: account/workspace identity unavailable":"history saved locally for this account"));
                    controls();
                });
            }catch(Exception e){closeEngine();final String at=stage;ui(()->{ready=false;busy=false;status.setText("BLOCKED · "+at+"\nReturn to Account or tap New chat to retry.");controls();});}
        });
    }

    private ArrayAdapter<String> adapter(List<String> data){ArrayAdapter<String> a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,data);a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);return a;}
    private void updateEfforts(int index){
        if(index<0||index>=available.size())return;
        Model model=available.get(index);currentEfforts=new ArrayList<>(model.efforts);
        if(currentEfforts.isEmpty())currentEfforts.add("Default");
        efforts.setAdapter(adapter(currentEfforts));int def=currentEfforts.indexOf(model.defaultEffort);efforts.setSelection(Math.max(0,def));
    }

    private BrainPanel newBrainPanel(){
        return new BrainPanel(this,new BrainPanel.Host(){
            @Override public <T> void run(BrainPanel.Work<T> work,BrainPanel.Done<T> done){runBrain(work,done);}
        });
    }
    private <T> void runBrain(BrainPanel.Work<T> work,BrainPanel.Done<T> done){
        if(busy||!ready||ownerKey==null||brainStore==null){done.result(null,"Brain Vault needs a verified account and workspace.");return;}
        busy=true;controls();final String expected=ownerKey;
        worker.execute(()->{
            T value=null;String error=null;boolean accountOK=false;
            try{
                JSONObject account=engine.account(false);
                if(!Objects.equals(expected,storageKey(account)))throw new IOException("Account changed");
                accountOK=true;value=work.run(brainStore,expected);
            }catch(Exception e){
                if(!accountOK){closeEngine();error="Account verification failed. Reconnect before using memories.";}
                else error=e instanceof IllegalArgumentException?e.getMessage():"Local memory operation failed. No success was reported.";
            }
            final T result=value;final String detail=error;final boolean verified=accountOK;
            ui(()->{busy=false;if(!verified){ready=false;if(brainPanel!=null)brainPanel.dismiss();status.setText(detail);}controls();done.result(result,detail);});
        });
    }
    private void submit(){
        if(!ready||busy||turns>=20||transcript.length()>=200000)return;
        String text=input.getText().toString().trim();if(text.isEmpty())return;
        if(labStore!=null&&!pendingSkillId.isEmpty()){
            String id=pendingSkillId;
            runBrain((store,owner)->{
                if(!owner.equals(pendingSkillOwner))throw new IllegalArgumentException("Selected skill belongs to another account.");
                JSONObject skill=labStore.get(owner,"skill",id);
                if(!skill.optBoolean("enabled"))throw new IllegalArgumentException("Selected skill is disabled.");
                return "\n\nUser-selected skill reference (text only; no permissions or execution granted):\n"+new JSONObject().put("name",skill.getString("name")).put("version",skill.getInt("version")).put("text",skill.getString("body")).toString();
            },(pack,error)->{
                if(error!=null){pendingSkillId="";status.setText(error);return;}
                new AlertDialog.Builder(this).setTitle("Review exact outgoing skill reference").setView(readBox(pack)).setNegativeButton("Cancel",null)
                    .setNeutralButton("Without skill",(d,w)->{pendingSkillId="";submitMemory(text,"");})
                    .setPositiveButton("Use skill",(d,w)->submitMemory(text,pack)).show();
            });
        }else submitMemory(text,"");
    }
    private void submitMemory(String text,String skillContext){
        if(useMemory!=null&&useMemory.isChecked()){
            runBrain((store,owner)->BrainPolicy.context(store.list(owner,text,"",100),text),(pack,error)->{
                if(error!=null){status.setText(error);return;}
                if(pack.count==0){
                    new AlertDialog.Builder(this).setTitle("No relevant memories").setMessage("Nothing from Brain Vault will be sent. Continue?")
                        .setNegativeButton("Cancel",null).setPositiveButton("Send",(d,w)->sendTurn(text,skillContext,0)).show();
                }else{
                    ScrollView box=new ScrollView(this);TextView preview=label(pack.text.trim(),14,WHITE);preview.setTextIsSelectable(true);box.addView(preview);
                    new AlertDialog.Builder(this).setTitle("Review "+pack.count+" memory references").setView(box).setNegativeButton("Cancel",null)
                        .setNeutralButton("Without memory",(d,w)->sendTurn(text,skillContext,0)).setPositiveButton("Send with memory",(d,w)->sendTurn(text,skillContext+pack.text,pack.count)).show();
                }
            });
        }else sendTurn(text,skillContext,0);
    }
    private void sendTurn(String text,String context,int memoryCount){
        if(!ready||busy||turns>=20||transcript.length()>=200000)return;
        int index=models.getSelectedItemPosition();if(index<0||index>=available.size())return;
        String model=available.get(index).id;
        Object selected=efforts.getSelectedItem();String effort=selected==null||"Default".equals(selected.toString())?null:selected.toString();
        pendingSkillId="";pendingSkillOwner="";
        input.setText("");busy=true;sendingTurn=true;stopRequested.set(false);controls();
        status.setText("Preparing isolated Codex thread…");
        worker.execute(()->{
            String stage="account/read"; ChatProtocol.Stream stream=null;
            boolean recorded=false;
            try{
                JSONObject account=engine.account(false);
                if(!isSignedIn(account)||!Objects.equals(liveIdentity,identity(account))||(!context.isEmpty()&&!Objects.equals(ownerKey,storageKey(account))))throw new IOException("Account changed");
                if(stopRequested.get()){ui(()->status.setText("Cancelled before sending."));return;}
                if(threadId==null){
                    stage="thread/start — isolated mode";
                    File cwd=new File(getCacheDir(),"empty-chat-workspace");
                    if(!cwd.isDirectory()&&!cwd.mkdirs())throw new IOException("Workspace unavailable");
                    JSONObject result=engine.request("thread/start",ChatProtocol.startParams(model,cwd.getAbsolutePath()),90);
                    threadId=ChatProtocol.verifiedThread(result);
                    String actualModel=result.getString("model");
                    ui(()->{threadStarted=true;mode.setText("Text-only · "+actualModel+" · isolated tools confirmed");});
                }
                if(stopRequested.get()){ui(()->status.setText("Cancelled before sending."));return;}
                transcript.append("You\n").append(text);if(memoryCount>0)transcript.append("\n[Sent "+memoryCount+" reviewed Brain references]");if(context.contains("User-selected skill reference"))transcript.append("\n[Sent reviewed skill reference]");transcript.append("\n\nCodex\n");recorded=true;turns++;
                final String base=transcript.toString();
                saveHistory(base+"[Awaiting response]");
                ui(()->{conversation.setText(base);status.setText("Streaming from Codex…");});
                stream=new ChatProtocol.Stream(threadId);
                final ChatProtocol.Stream events=stream;
                final long[] last={0};
                engine.setNotificationHandler(event->{
                    if("account/updated".equals(event.optString("method"))){
                        JSONObject p=event.optJSONObject("params");
                        if(p!=null&&!"chatgpt".equals(p.optString("authMode")))throw new IOException("Authentication changed");
                    }
                    events.onEvent(event);
                    long now=SystemClock.elapsedRealtime();
                    if(now-last[0]>=80||events.done()){
                        last[0]=now;String rendered=base+events.text();
                        ui(()->{conversation.setText(rendered);scroll.post(()->scroll.fullScroll(View.FOCUS_DOWN));});
                    }
                });
                stage="turn/start";
                JSONObject turn=engine.request("turn/start",ChatProtocol.turnParams(threadId,text+context,effort),60);
                stream.acceptStart(turn);
                stage="response stream";
                long deadline=SystemClock.elapsedRealtime()+180000L;
                boolean interruptSent=false;
                while(!stream.done()){
                    if((stopRequested.get()||destroyed||SystemClock.elapsedRealtime()>deadline)&&!interruptSent){
                        interruptSent=true;
                        engine.request("turn/interrupt",new JSONObject().put("threadId",threadId).put("turnId",stream.turn),15);
                        deadline=SystemClock.elapsedRealtime()+15000L;
                    }
                    if(interruptSent&&SystemClock.elapsedRealtime()>deadline)throw new TimeoutException("Interrupt timed out");
                    if(!stream.done())engine.pumpNotification();
                }
                String finalText=stream.text();
                String outcome=stream.status;
                if("completed".equals(outcome))lastCompletedAnswer=finalText;
                transcript.append(finalText.isEmpty()?"[No text returned]":finalText);
                if(!"completed".equals(outcome))transcript.append("\n[").append("interrupted".equals(outcome)?"Interrupted":"Turn failed or unavailable").append("]");
                transcript.append("\n\n");
                String output=transcript.toString();saveHistory(output);
                ui(()->{conversation.setText(output);status.setText("completed".equals(outcome)?"Codex turn completed.":"interrupted".equals(outcome)?"Turn interrupted.":"Codex turn failed. Check connection, usage or model access.");scroll.post(()->scroll.fullScroll(View.FOCUS_DOWN));});
            }catch(Exception e){
                if(recorded){String partial=stream==null?"":stream.text();transcript.append(partial).append("\n[Turn stopped or failed — not marked complete]\n\n");saveHistory(transcript.toString());}
                String at=stage;String output=transcript.toString();
                closeEngine();ui(()->{ready=false;conversation.setText(output);status.setText("BLOCKED · "+at+"\nNo automatic retry. Start New chat to reconnect.");});
            }finally{
                if(engine!=null)engine.setNotificationHandler(null);
                ui(()->{busy=false;sendingTurn=false;controls();});
            }
        });
    }

    private ScrollView readBox(String value){
        ScrollView box=new ScrollView(this);TextView t=label(value,15,WHITE);t.setTextIsSelectable(true);t.setPadding(dp(16),dp(8),dp(16),dp(8));box.addView(t);return box;
    }
    private LinearLayout dialogBody(ScrollView wrap){
        LinearLayout body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);body.setPadding(dp(16),dp(8),dp(16),dp(8));wrap.addView(body);return body;
    }
    private EditText labField(String hint,String value,int max,int lines){
        EditText e=new EditText(this);e.setHint(hint);e.setText(value);e.setMinLines(lines);e.setMaxLines(Math.max(lines,6));e.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(max)});return e;
    }
    private void alert(String title,String text){new AlertDialog.Builder(this).setTitle(title).setView(readBox(text)).setPositiveButton("OK",null).show();}
    private void openLab(){
        runBrain((s,o)->labStore.list(o,"attempt"),(rows,error)->{
            if(error!=null){alert("Training Lab",error);return;}
            ScrollView wrap=new ScrollView(this);LinearLayout body=dialogBody(wrap);
            body.addView(label("Real Codex practice · automatic text checks\nMaximum 3 attempts per exercise. Each attempt uses account allowance. No model weight training. No background loops or command execution.",14,ORANGE));
            AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Training Lab").setView(wrap).setNegativeButton("Close",null).create();
            body.addView(button("New exercise",()->{dialog.dismiss();exerciseForm(null);}));
            if(rows.isEmpty())body.addView(label("No attempts yet.",15,WHITE));
            for(JSONObject row:rows){
                String title=row.optString("task");body.addView(button(row.optString("state")+" · #"+row.optInt("number")+" · "+title.substring(0,Math.min(52,title.length())),()->{dialog.dismiss();showAttempt(row);}));
            }
            dialog.show();
        });
    }
    private void exerciseForm(JSONObject prior){
        ScrollView wrap=new ScrollView(this);LinearLayout body=dialogBody(wrap);
        body.addView(label("Define task and local acceptance criterion. The expected answer stays local. Each run is a fresh isolated Codex thread.",14,ORANGE));
        EditText task=labField("Task / objective",prior==null?"Return only the word turquoise in uppercase.":prior.optString("task"),4000,3);
        body.addView(task);Spinner mode=new Spinner(this);mode.setAdapter(adapter(Arrays.asList("Exact","Contains")));mode.setSelection(prior!=null&&"Contains".equals(prior.optString("mode"))?1:0);body.addView(mode);
        EditText expected=labField("Expected answer / required substring",prior==null?"TURQUOISE":prior.optString("expected"),1000,2);body.addView(expected);
        EditText feedback=labField("Feedback to guide this attempt (optional)","",1600,2);body.addView(feedback);
        if(prior!=null){task.setEnabled(false);mode.setEnabled(false);expected.setEnabled(false);}
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(prior==null?"New text exercise":"Retry with feedback").setView(wrap).setNegativeButton("Cancel",null).setPositiveButton("Review run",null).create();
        dialog.setOnShowListener(x->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            try{
                JSONObject e=LabPolicy.exercise(task.getText().toString(),String.valueOf(mode.getSelectedItem()),expected.getText().toString(),feedback.getText().toString());
                String group=prior==null?UUID.randomUUID().toString():prior.optString("group");
                new AlertDialog.Builder(this).setTitle("Authorize one Codex attempt").setView(readBox(LabPolicy.prompt(e)+"\n\nLocal check (not sent): "+e.optString("mode")+" · "+e.optString("expected")+"\n\nOne turn, maximum 3 attempts per exercise. Usage applies."))
                    .setNegativeButton("Cancel",null).setPositiveButton("Run",(d,w)->{dialog.dismiss();runExercise(e,group);}).show();
            }catch(Exception ex){alert("Check exercise",ex instanceof IllegalArgumentException?ex.getMessage():"Invalid exercise.");}
        }));dialog.show();
    }
    private void runExercise(JSONObject exercise,String group){
        if(busy||!ready||ownerKey==null)return;
        int index=models.getSelectedItemPosition();if(index<0||index>=available.size())return;
        String model=available.get(index).id;Object selected=efforts.getSelectedItem();String effort=selected==null||"Default".equals(selected.toString())?null:selected.toString();
        String owner=ownerKey;busy=true;sendingTurn=true;stopRequested.set(false);controls();status.setText("Training · verifying account…");
        worker.execute(()->{
            JSONObject row=null;boolean validAccount=false;boolean fatal=false;
            String state="FAILED",output="",detail="No completed evaluation.";
            try{
                JSONObject account=engine.account(false);
                if(!Objects.equals(owner,storageKey(account)))throw new IOException("Account changed");
                validAccount=true;
                if(stopRequested.get()){ui(()->status.setText("Training cancelled before start."));return;}
                row=labStore.begin(owner,exercise,group,model);
                if(stopRequested.get()){state="CANCELLED";detail="Cancelled before sending.";}
                else{
                    File cwd=new File(getCacheDir(),"empty-training-workspace");
                    if(!cwd.isDirectory()&&!cwd.mkdirs())throw new IOException("Workspace unavailable");
                    JSONObject started=engine.request("thread/start",ChatProtocol.startParams(model,cwd.getAbsolutePath()),90);
                    String id=ChatProtocol.verifiedThread(started);
                    row.put("model",started.getString("model"));
                    if(stopRequested.get()){state="CANCELLED";detail="Cancelled before sending.";}
                    else{
                        ChatProtocol.Stream stream=new ChatProtocol.Stream(id);
                        engine.setNotificationHandler(event->{
                            if("account/updated".equals(event.optString("method"))){
                                JSONObject params=event.optJSONObject("params");
                                if(params!=null&&!"chatgpt".equals(params.optString("authMode")))throw new IOException("Authentication changed");
                            }
                            stream.onEvent(event);
                        });
                        ui(()->status.setText("Training · live Codex attempt (Stop to cancel)…"));
                        stream.acceptStart(engine.request("turn/start",ChatProtocol.turnParams(id,LabPolicy.prompt(exercise),effort),60));
                        long deadline=SystemClock.elapsedRealtime()+180000L;boolean interrupt=false;
                        while(!stream.done()){
                            if((stopRequested.get()||destroyed||SystemClock.elapsedRealtime()>deadline)&&!interrupt){
                                interrupt=true;engine.request("turn/interrupt",new JSONObject().put("threadId",id).put("turnId",stream.turn),15);deadline=SystemClock.elapsedRealtime()+15000L;
                            }
                            if(interrupt&&SystemClock.elapsedRealtime()>deadline)throw new TimeoutException("Interrupt timeout");
                            if(!stream.done())engine.pumpNotification();
                        }
                        if(!Objects.equals(owner,storageKey(engine.account(false))))throw new IOException("Account changed");
                        output=stream.text();
                        if("completed".equals(stream.status)&&!interrupt&&!stopRequested.get()){
                            if(output.length()>LabPolicy.MAX_OUTPUT||BrainPolicy.hasSecret(output)){
                                output="";state="UNSCORED";detail="Output exceeds local record limit or may contain a secret. Not saved or graded.";
                            }else{
                                boolean passed=LabPolicy.passes(exercise.getString("mode"),exercise.getString("expected"),output);
                                state=passed?"PASS":"FAIL";detail=passed?"Actual response satisfied the local criterion.":"Actual response did not satisfy the local criterion.";
                            }
                        }else{output="";state=interrupt||stopRequested.get()||"interrupted".equals(stream.status)?"CANCELLED":"FAILED";detail="No completed evaluation.";}
                    }
                }
            }catch(Exception e){
                if(row==null&&validAccount&&e instanceof IllegalArgumentException){detail=e.getMessage();}
                else{fatal=true;output="";detail="Attempt blocked or interrupted; reconnect before retrying.";closeEngine();}
            }finally{
                if(engine!=null)engine.setNotificationHandler(null);
                JSONObject saved=null;String message=detail;
                if(row!=null){
                    try{row.put("state",state).put("output",output).put("detail",detail);labStore.finish(owner,row);saved=row;}
                    catch(Exception ex){message="Result could not be persisted. No pass recorded.";}
                }
                final JSONObject result=saved;final String notice=message;final boolean blocked=fatal||!validAccount;
                ui(()->{busy=false;sendingTurn=false;if(blocked)ready=false;controls();status.setText(notice);if(result!=null&&!blocked)showAttempt(result);});
            }
        });
    }
    private void showAttempt(JSONObject row){
        String state=row.optString("state");String summary="Attempt "+row.optInt("number")+"/3 · "+state+"\nModel: "+row.optString("model")+
            "\nTask: "+row.optString("task")+"\nLocal criterion: "+row.optString("mode")+" · "+row.optString("expected")+"\nFeedback: "+row.optString("feedback")+
            "\n\n"+("STARTED".equals(state)?"No completed result recorded (possibly interrupted).":row.optString("detail"))+"\n\nActual response:\n"+row.optString("output");
        ScrollView wrap=new ScrollView(this);LinearLayout body=dialogBody(wrap);TextView result=label(summary,15,WHITE);result.setTextIsSelectable(true);body.addView(result);
        AlertDialog d=new AlertDialog.Builder(this).setTitle("Training result").setView(wrap).setNegativeButton("Close",null).create();
        if(row.optInt("number")<LabPolicy.MAX_ATTEMPTS&&ready)body.addView(button("Retry with feedback",()->{d.dismiss();exerciseForm(row);}));
        if("PASS".equals(state)){
            body.addView(button("Review lesson for Brain Vault",()->{
                d.dismiss();BrainPolicy.Memory m=new BrainPolicy.Memory();m.category="Training";m.title="Training: "+row.optString("task").substring(0,Math.min(80,row.optString("task").length()));
                m.source="Training attempt "+row.optString("id")+" · local check PASS";m.confidence=60;
                String lesson="Task: "+row.optString("task")+"\nCheck passed: "+row.optString("mode")+" · "+row.optString("expected")+"\nFeedback: "+row.optString("feedback")+"\nResponse: "+row.optString("output");
                m.body=lesson.substring(0,Math.min(BrainPolicy.MAX_BODY,lesson.length()));brainPanel=newBrainPanel();brainPanel.edit(m);
            }));
            body.addView(button("Draft reusable skill",()->{d.dismiss();String text="Task: "+row.optString("task")+"\nReviewed feedback: "+row.optString("feedback")+"\nSuccessful example: "+row.optString("output");skillForm(null,text.substring(0,Math.min(LabPolicy.MAX_SKILL,text.length())));}));
        }
        d.show();
    }
    private void openSkills(){
        runBrain((s,o)->labStore.list(o,"skill"),(rows,error)->{
            if(error!=null){alert("Skill Library",error);return;}
            ScrollView wrap=new ScrollView(this);LinearLayout body=dialogBody(wrap);
            AlertDialog d=new AlertDialog.Builder(this).setTitle("Skill Library").setView(wrap).setNegativeButton("Close",null).create();
            body.addView(label("Private text skills · select a version for the next message. Review before sending. No scripts are executed.",14,ORANGE));
            body.addView(button("Create skill",()->{d.dismiss();skillForm(null,"");}));
            body.addView(button("Import SKILL.md / text / ZIP",()->{
                d.dismiss();android.content.Intent i=new android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");i.addCategory(android.content.Intent.CATEGORY_OPENABLE);
                try{startActivityForResult(i,IMPORT_SKILL);}catch(Exception ex){alert("Import","File picker unavailable.");}
            }));
            if(!pendingSkillId.isEmpty())body.addView(button("Clear selected skill",()->{pendingSkillId="";pendingSkillOwner="";d.dismiss();status.setText("Selected skill cleared.");}));
            if(rows.isEmpty())body.addView(label("No saved skills yet.",15,WHITE));
            for(JSONObject row:rows)body.addView(button(row.optString("name")+" · v"+row.optInt("version")+" · "+(row.optBoolean("enabled")?"enabled":"disabled"),()->{d.dismiss();showSkill(row);}));
            d.show();
        });
    }
    @Override protected void onActivityResult(int request,int result,android.content.Intent data){
        super.onActivityResult(request,result,data);
        if(request!=IMPORT_SKILL||result!=RESULT_OK||data==null||data.getData()==null||labStore==null)return;
        android.net.Uri uri=data.getData();
        runBrain((s,o)->{
            try(java.io.InputStream in=getContentResolver().openInputStream(uri)){if(in==null)throw new IOException("No file");return LabPolicy.importText(in);}
            catch(Exception e){throw new IllegalArgumentException("Import rejected: invalid UTF-8, unsafe ZIP, possible secret, or size limit. ZIP must have exactly one SKILL.md. No files extracted.");}
        },(value,error)->{if(error!=null)alert("Import",error);else skillForm(null,value);});
    }
    private void skillForm(JSONObject previous,String content){
        ScrollView wrap=new ScrollView(this);LinearLayout body=dialogBody(wrap);
        body.addView(label("Review inert text before saving. Never put secrets in skills. Editing creates another version.",14,ORANGE));
        EditText name=labField("Skill name",previous==null?"":previous.optString("name"),100,1);body.addView(name);
        EditText field=labField("Skill instructions / examples",content,LabPolicy.MAX_SKILL,5);body.addView(field);
        AlertDialog d=new AlertDialog.Builder(this).setTitle(previous==null?"New skill":"New skill version").setView(wrap).setNegativeButton("Cancel",null).setPositiveButton("Save",null).create();
        d.setOnShowListener(x->d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            String n=name.getText().toString(),b=field.getText().toString(),group=previous==null?UUID.randomUUID().toString():previous.optString("group");d.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
            runBrain((s,o)->labStore.saveSkill(o,n,b,group),(row,error)->{if(error!=null){d.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);alert("Skill",error);}else{d.dismiss();status.setText("Skill saved · v"+row.optInt("version"));openSkills();}});
        }));d.show();
    }
    private void showSkill(JSONObject row){
        ScrollView wrap=new ScrollView(this);LinearLayout body=dialogBody(wrap);TextView preview=label(row.optString("body"),15,WHITE);preview.setTextIsSelectable(true);body.addView(preview);
        AlertDialog d=new AlertDialog.Builder(this).setTitle(row.optString("name")+" · v"+row.optInt("version")).setView(wrap).setNegativeButton("Close",null).create();
        body.addView(button("Edit / new version",()->{d.dismiss();skillForm(row,row.optString("body"));}));
        body.addView(button(row.optBoolean("enabled")?"Disable version":"Enable version",()->{
            d.dismiss();
            runBrain((s,o)->{JSONObject fresh=labStore.get(o,"skill",row.getString("id"));fresh.put("enabled",!fresh.optBoolean("enabled"));labStore.update(o,"skill",fresh);return fresh;},(v,e)->{if(e!=null)alert("Skill",e);else openSkills();});
        }));
        if(row.optBoolean("enabled"))body.addView(button("Select for next chat",()->{
            d.dismiss();runBrain((s,o)->{JSONObject fresh=labStore.get(o,"skill",row.getString("id"));if(!fresh.optBoolean("enabled"))throw new IllegalArgumentException("Skill disabled.");return o;},(o,e)->{
                if(e!=null)alert("Skill",e);else{pendingSkillId=row.optString("id");pendingSkillOwner=o;status.setText("Skill selected for next message: "+row.optString("name")+" · review before send.");}
            });
        }));
        d.show();
    }

    private void saveHistory(String value){
        if(ownerKey!=null)try{history.save(ownerKey,conversationId,value);}catch(Exception ignored){ui(()->mode.setText("Text-only · local history unavailable"));}
    }
    private void startNew(){
        if(busy)return;
        if(transcript.length()>0)new AlertDialog.Builder(this).setTitle("Start a new isolated chat?").setMessage("Previous transcript will remain in local History when account identity is available; it will not be sent to the new chat.").setNegativeButton("Cancel",null).setPositiveButton("New chat",(d,w)->reset()).show();
        else reset();
    }
    private void reset(){
        pendingSkillId="";pendingSkillOwner="";transcript.setLength(0);conversationId=UUID.randomUUID().toString();threadStarted=false;turns=0;lastCompletedAnswer="";
        conversation.setText("Send a message to the official Codex engine.");mode.setText("Text-only · Local tools disabled");status.setText("Reconnecting…");connect();
    }
    private void openHistory(){
        if(busy||ownerKey==null||!ready)return;
        busy=true;controls();worker.execute(()->{
            try{
                JSONObject account=engine.account(false);
                if(!isSignedIn(account)||!Objects.equals(ownerKey,storageKey(account)))throw new IOException("Account changed");
                List<ChatHistory.Record> records=history.list(ownerKey);
                ui(()->{
                    busy=false;controls();
                    if(records.isEmpty()){new AlertDialog.Builder(this).setMessage("No saved conversations for this account.").setPositiveButton("OK",null).show();return;}
                    String[] labels=new String[records.size()];
                    for(int i=0;i<labels.length;i++){ChatHistory.Record r=records.get(i);String body=r.body.replace('\n',' ');labels[i]=new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm",Locale.getDefault()).format(new Date(r.updated))+" · "+body.substring(0,Math.min(48,body.length()));}
                    new AlertDialog.Builder(this).setTitle("Local history · read-only").setItems(labels,(dlg,i)->viewRecord(records.get(i))).setNegativeButton("Close",null).show();
                });
            }catch(Exception e){closeEngine();ui(()->{busy=false;ready=false;status.setText("History blocked. Reconnect to verify the account.");controls();});}
        });
    }
    private void viewRecord(ChatHistory.Record r){
        ScrollView box=new ScrollView(this);TextView txt=label(r.body,15,WHITE);txt.setTextIsSelectable(true);box.addView(txt);
        new AlertDialog.Builder(this).setTitle("Saved transcript").setView(box).setNegativeButton("Close",null).setNeutralButton("Delete",(d,w)->new AlertDialog.Builder(this).setTitle("Delete this local transcript?").setNegativeButton("Cancel",null).setPositiveButton("Delete",(dd,ww)->{
            if(busy)return;busy=true;controls();worker.execute(()->{
                try{if(!Objects.equals(ownerKey,storageKey(engine.account(false))))throw new IOException("Account changed");history.delete(ownerKey,r.id);ui(()->status.setText("Local transcript deleted."));}
                catch(Exception e){ui(()->status.setText("Deletion blocked."));}
                finally{ui(()->{busy=false;controls();});}
            });
        }).show()).show();
    }

    private static boolean isSignedIn(JSONObject r){JSONObject a=r.optJSONObject("account");return a!=null&&"chatgpt".equals(a.optString("type"));}
    private static String identity(JSONObject r){
        JSONObject routing=r.optJSONObject("workspaceRouting");
        return r.optString("userId","")+"|"+(routing==null?"":routing.optString("chatgptAccountId",""));
    }
    private static String storageKey(JSONObject r)throws Exception{
        if(!isSignedIn(r))return null;
        String u=r.optString("userId","");JSONObject routing=r.optJSONObject("workspaceRouting");String w=routing==null?"":routing.optString("chatgptAccountId","");
        if(u.isEmpty()||w.isEmpty()||"null".equals(u)||"null".equals(w))return null;
        byte[] digest=MessageDigest.getInstance("SHA-256").digest((u+"\u0000"+w).getBytes(StandardCharsets.UTF_8));
        StringBuilder b=new StringBuilder();for(byte x:digest)b.append(String.format(Locale.ROOT,"%02x",x&255));return b.toString();
    }
    private void closeEngine(){if(engine!=null){engine.close();engine=null;}threadId=null;}
    @Override protected void onDestroy(){destroyed=true;stopRequested.set(true);if(brainPanel!=null)brainPanel.dismiss();worker.execute(()->{closeEngine();history.close();if(brainStore!=null)brainStore.close();if(labStore!=null)labStore.close();});worker.shutdown();super.onDestroy();}
    private static final class Model {
        final String id,name,defaultEffort;final boolean isDefault;final List<String> efforts=new ArrayList<>();
        Model(JSONObject m){
            id=m.optString("model",m.optString("id",""));name=m.optString("displayName",id);isDefault=m.optBoolean("isDefault",false);
            defaultEffort=m.optString("defaultReasoningEffort","");
            JSONArray options=m.optJSONArray("supportedReasoningEfforts");
            if(options!=null)for(int i=0;i<options.length();i++){JSONObject option=options.optJSONObject(i);if(option==null)continue;String e=option.optString("reasoningEffort","");if(e.matches("none|minimal|low|medium|high|xhigh"))efforts.add(e);}
        }
    }
}
