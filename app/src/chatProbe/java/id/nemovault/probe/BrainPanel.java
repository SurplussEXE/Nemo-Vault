package id.nemovault.probe;

import android.app.*;
import android.graphics.Color;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import java.text.SimpleDateFormat;
import java.util.*;

/** Native memory manager. Operations run on the chat worker after account revalidation. */
final class BrainPanel {
    interface Work<T>{T run(BrainStore store,String owner)throws Exception;}
    interface Done<T>{void result(T value,String error);}
    interface Host {<T> void run(Work<T> work,Done<T> done);}
    private final Activity activity;
    private final Host host;
    private final Dialog dialog;
    private LinearLayout root,content;
    private TextView notice;
    private EditText search;
    private Spinner category;
    private Button toggle;
    private boolean graph,inFlight;
    private List<BrainPolicy.Memory> entries=new ArrayList<>();
    BrainPanel(Activity a,Host h){
        activity=a;host=h;dialog=new Dialog(a);
        dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
    }
    private int dp(int i){return (int)(activity.getResources().getDisplayMetrics().density*i+.5f);}
    private TextView text(String s,int size,int color){TextView t=new TextView(activity);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setPadding(0,dp(6),0,dp(6));return t;}
    private Button button(String label,Runnable action){return NemoUi.button(activity,label,()->{if(!inFlight)action.run();});}
    private EditText field(String hint,String value,int max){EditText e=new EditText(activity);e.setHint(hint);e.setText(value);e.setTextColor(0xffeeeeee);e.setHintTextColor(0xff999999);e.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(max)});return e;}
    private Spinner spinner(String[] options){Spinner s=new Spinner(activity);ArrayAdapter<String> a=new ArrayAdapter<>(activity,android.R.layout.simple_spinner_item,options);a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);s.setAdapter(a);return s;}
    void show(){
        root=new LinearLayout(activity);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(16),dp(12),dp(16),dp(12));root.setBackgroundColor(NemoUi.BG);
        root.addView(text("Brain Vault",26,0xffffffff));root.addView(text("Private to this account and workspace · local SQLite",13,NemoUi.ACCENT));
        search=field("Search memories","",200);search.setSingleLine(true);root.addView(search);
        String[] options=new String[BrainPolicy.CATEGORIES.length+1];options[0]="All categories";System.arraycopy(BrainPolicy.CATEGORIES,0,options,1,BrainPolicy.CATEGORIES.length);
        category=spinner(options);root.addView(category,new LinearLayout.LayoutParams(-1,dp(42)));
        LinearLayout row=new LinearLayout(activity);row.addView(button("Add",()->edit(new BrainPolicy.Memory())),new LinearLayout.LayoutParams(0,dp(48),1));row.addView(button("Search",this::load),new LinearLayout.LayoutParams(0,dp(48),1));toggle=button("Map",()->{graph=!graph;toggle.setText(graph?"List":"Map");render();});row.addView(toggle,new LinearLayout.LayoutParams(0,dp(48),1));root.addView(row);
        notice=text("",13,0xffbbbbbb);root.addView(notice);
        content=new LinearLayout(activity);content.setOrientation(LinearLayout.VERTICAL);root.addView(content,new LinearLayout.LayoutParams(-1,0,1));
        root.addView(button("Close",this::dismiss));
        dialog.setContentView(root);
        dialog.show();dialog.getWindow().setLayout(-1,-1);load();
    }
    void dismiss(){if(dialog.isShowing())dialog.dismiss();}
    private void load(){
        if(inFlight)return;
        String q=search.getText().toString(),cat=category.getSelectedItemPosition()==0?"":String.valueOf(category.getSelectedItem());
        inFlight=true;notice.setText("Reading local vault…");
        host.run((store,owner)->store.list(owner,q,cat,100),(value,error)->{
            inFlight=false;if(!dialog.isShowing())return;
            if(error!=null){entries.clear();render();notice.setText(error);return;}
            entries=value;render();
        });
    }
    private void render(){
        if(!dialog.isShowing())return;
        content.removeAllViews();notice.setText(entries.size()+" matching memories"+(entries.size()==100?" · first 100 shown":"")+(graph?" · map up to 24; turquoise links = shared project/tag":""));
        if(graph){if(entries.isEmpty()){content.addView(text("Your Brain is empty. Add a reviewed memory or import a backup from the Workspace menu. Nodes appear only for real saved memories.",15,NemoUi.MUTED));content.addView(button("Add first memory",()->edit(new BrainPolicy.Memory())));}else content.addView(new BrainGraphView(activity,entries,this::detail),new LinearLayout.LayoutParams(-1,-1));return;}
        ScrollView scroll=new ScrollView(activity);LinearLayout list=new LinearLayout(activity);list.setOrientation(LinearLayout.VERTICAL);scroll.addView(list);
        if(entries.isEmpty())list.addView(text("No memories yet. Add a reviewed memory or try another search.",15,0xffaaaaaa));
        for(BrainPolicy.Memory m:entries){
            LinearLayout item=new LinearLayout(activity);item.setOrientation(LinearLayout.VERTICAL);item.setPadding(dp(10),dp(8),dp(10),dp(8));item.setBackground(NemoUi.surface(activity,NemoUi.PANEL,NemoUi.BORDER,16));
            item.addView(text(m.title,17,0xffffffff));item.addView(text(m.category+" · "+m.confidence+"% confidence"+(m.pinned?" · Pinned":"")+(m.locked?" · Locked":""),12,NemoUi.ACCENT));
            item.addView(text(m.body.length()>120?m.body.substring(0,120)+"…":m.body,14,0xffdddddd));item.setOnClickListener(v->{if(!inFlight)detail(m);});
            LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,-2);params.bottomMargin=dp(6);list.addView(item,params);
        }
        content.addView(scroll,new LinearLayout.LayoutParams(-1,-1));
    }
    private void detail(BrainPolicy.Memory m){
        if(inFlight)return;
        inFlight=true;host.run((store,owner)->store.get(owner,m.id),(value,error)->{inFlight=false;if(!dialog.isShowing())return;if(error!=null){notice.setText(error);return;}showDetail(value);});
    }
    private void showDetail(BrainPolicy.Memory m){
        String date=new SimpleDateFormat("yyyy-MM-dd HH:mm",Locale.getDefault()).format(new Date(m.updated));
        String created=new SimpleDateFormat("yyyy-MM-dd HH:mm",Locale.getDefault()).format(new Date(m.created));
        ScrollView wrap=new ScrollView(activity);LinearLayout body=new LinearLayout(activity);body.setOrientation(LinearLayout.VERTICAL);body.setPadding(dp(16),dp(6),dp(16),dp(6));wrap.addView(body);
        TextView detail=text(m.body+"\n\nCategory: "+m.category+"\nTags: "+m.tags+"\nProject: "+m.project+"\nSource: "+m.source+"\nConfidence: "+m.confidence+"%\nCreated: "+created+"\nUpdated: "+date,15,0xffeeeeee);detail.setTextIsSelectable(true);body.addView(detail);
        AlertDialog d=new AlertDialog.Builder(activity).setTitle(m.title).setView(wrap).setNegativeButton("Close",null).create();
        body.addView(button(m.pinned?"Unpin":"Pin",()->{d.dismiss();mutate((s,o)->{s.flags(o,m,!m.pinned,null);return null;},"Pin updated.");}));
        body.addView(button(m.locked?"Unlock":"Lock",()->{d.dismiss();new AlertDialog.Builder(activity).setTitle(m.locked?"Unlock memory?":"Lock memory?").setMessage(m.locked?"Editing and deletion will be allowed again.":"Memory cannot be edited or forgotten until unlocked.").setNegativeButton("Cancel",null).setPositiveButton("Confirm",(x,y)->mutate((s,o)->{s.flags(o,m,null,!m.locked);return null;},"Lock updated.")).show();}));
        if(!m.locked){
            body.addView(button("Edit",()->{d.dismiss();edit(m.copy());}));
            body.addView(button("Forget",()->{d.dismiss();new AlertDialog.Builder(activity).setTitle("Forget this memory?").setMessage("Deletes the local memory and its search entry. Context previously sent to Codex is not revoked.").setNegativeButton("Cancel",null).setPositiveButton("Forget",(x,y)->mutate((s,o)->{s.forget(o,m);return null;},"Memory forgotten.")).show();}));
        }
        d.show();
    }
    void edit(BrainPolicy.Memory draft){
        if(inFlight)return;
        ScrollView wrap=new ScrollView(activity);LinearLayout body=new LinearLayout(activity);body.setOrientation(LinearLayout.VERTICAL);body.setPadding(dp(16),dp(6),dp(16),dp(6));wrap.addView(body);
        body.addView(text("Review before saving. Do not store passwords, tokens, cookies, API keys or other secrets.",13,NemoUi.ACCENT));
        EditText title=field("Title",draft.title,100);body.addView(title);EditText memory=field("Memory",draft.body,BrainPolicy.MAX_BODY);memory.setMinLines(3);memory.setMaxLines(7);body.addView(memory);
        body.addView(text("Category",13,0xffdddddd));Spinner cat=spinner(BrainPolicy.CATEGORIES);cat.setSelection(Math.max(0,Arrays.asList(BrainPolicy.CATEGORIES).indexOf(draft.category)));body.addView(cat);
        EditText tags=field("Tags (comma separated)",draft.tags,160);body.addView(tags);EditText project=field("Project (optional)",draft.project,100);body.addView(project);EditText source=field("Source",draft.source,120);body.addView(source);
        TextView confidenceLabel=text("Confidence: "+draft.confidence+"%",13,0xffdddddd);body.addView(confidenceLabel);SeekBar confidence=new SeekBar(activity);confidence.setMax(100);confidence.setProgress(draft.confidence);body.addView(confidence);confidence.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int p,boolean from){confidenceLabel.setText("Confidence: "+p+"%");}public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}});
        AlertDialog d=new AlertDialog.Builder(activity).setTitle(draft.id.isEmpty()?"Review new memory":"Edit memory").setView(wrap).setNegativeButton("Cancel",null).setPositiveButton("Save",null).create();
        d.setOnShowListener(v->d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(b->{
            if(inFlight)return;
            draft.title=title.getText().toString();draft.body=memory.getText().toString();draft.category=String.valueOf(cat.getSelectedItem());draft.tags=tags.getText().toString();draft.project=project.getText().toString();draft.source=source.getText().toString();draft.confidence=confidence.getProgress();
            try{BrainPolicy.validate(draft);}catch(IllegalArgumentException e){memory.setError(e.getMessage());return;}
            inFlight=true;d.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
            host.run((store,owner)->{store.save(owner,draft);return null;},(unused,error)->{
                inFlight=false;if(!d.isShowing())return;
                if(error==null){d.dismiss();if(dialog.isShowing()){load();}else Toast.makeText(activity,"Memory saved.",Toast.LENGTH_SHORT).show();}
                else{memory.setError(error);d.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);}
            });
        }));d.show();
    }
    private void mutate(Work<Void> work,String success){
        if(inFlight)return;inFlight=true;host.run(work,(v,error)->{inFlight=false;if(!dialog.isShowing())return;if(error!=null)notice.setText(error);else{notice.setText(success);load();}});
    }
}
