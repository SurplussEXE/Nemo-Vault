package id.nemovault.probe;
import android.app.Activity;
import android.os.Bundle;
import android.graphics.Color;
import android.view.ViewGroup;
import android.widget.*;

public final class MainActivity extends Activity {
    private final java.util.concurrent.ExecutorService executor=java.util.concurrent.Executors.newSingleThreadExecutor();
    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        getWindow().setStatusBarColor(0xff101010);
        getWindow().setNavigationBarColor(0xff101010);
        ScrollView scroll=new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(0xff101010);
        LinearLayout layout=new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        int pad=(int)(24*getResources().getDisplayMetrics().density);
        layout.setPadding(pad,pad,pad,pad);
        scroll.addView(layout);
        ImageView logo=new ImageView(this);
        logo.setImageResource(id.nemovault.probe.R.drawable.nemo); logo.setContentDescription("Nemo Vault clownfish");
        layout.addView(logo,new LinearLayout.LayoutParams(pad*4,pad*4));
        text(layout,"Nemo Vault",32,0xffffffff);
        text(layout,"A brain that grows with you.",18,0xffff711d);
        text(layout,"Runtime compatibility diagnostic",20,0xffffffff);
        text(layout,"We follow OpenAI’s ChatGPT usage policies.\n\nPrivate project. Free to use. Powered by Codex.\n\nNemo Vault charges no fees. Codex access, usage limits, and any applicable subscription or AI usage charges are managed by OpenAI.",14,0xffdddddd);
        text(layout,"Independent project, not endorsed by OpenAI. This offline diagnostic uses a fresh temporary engine profile and does not access credentials, conversations or personal files.",14,0xffbbbbbb);
        String[] abis=android.os.Build.SUPPORTED_ABIS;
        boolean arm64=java.util.Arrays.asList(abis).contains("arm64-v8a");
        boolean arm32=java.util.Arrays.asList(abis).contains("armeabi-v7a");
        boolean packaged=new java.io.File(getApplicationInfo().nativeLibraryDir,"libcodex_probe.so").isFile();
        long freeMiB=new android.os.StatFs(getFilesDir().getAbsolutePath()).getAvailableBytes()/(1024L*1024L);
        text(layout,"Device: "+android.os.Build.MANUFACTURER+" "+android.os.Build.MODEL+
            "\nAndroid "+android.os.Build.VERSION.RELEASE+" (API "+android.os.Build.VERSION.SDK_INT+")"+
            "\nSupported ABIs: "+java.util.Arrays.toString(abis)+
            "\nARM64 supported: "+(arm64?"YES":"NO")+
            "\nARM32 supported: "+(arm32?"YES":"NO")+
            "\nFree internal storage: "+freeMiB+" MiB",15,0xffdddddd);
        Button button=new Button(this); button.setText("Test packaged Codex engine"); layout.addView(button);
        String initial=packaged?"Not tested. Login disabled until runtime and sandbox are validated.":
            "ABI checker only — no engine is included. "+(arm64?"This OS supports ARM64. Try the ARM64 runtime APK.":arm32?"This OS supports ARM32 but not ARM64. An ARM32 engine port is required.":"This OS does not report an ARM ABI.");
        TextView status=text(layout,initial,15,0xffff711d);
        button.setEnabled(packaged);
        button.setOnClickListener(v->{
            button.setEnabled(false); status.setText("Testing engine process…");
            executor.execute(()->{
                String result;
                try { result=EngineProbe.run(getApplicationContext()); }
                catch(Exception e){ result="BLOCKED: "+e.getClass().getSimpleName()+": "+e.getMessage()+"\nLogin and chat are unavailable."; }
                final String output=result;
                runOnUiThread(()->{if(!isFinishing()&&!isDestroyed()){status.setText(output);button.setEnabled(true);}});
            });
        });
        setContentView(scroll);
    }
    private TextView text(LinearLayout parent,String value,int size,int color){
        TextView view=new TextView(this); view.setText(value); view.setTextSize(size);view.setTextColor(color);
        view.setPadding(0,12,0,12); parent.addView(view,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT)); return view;
    }
    @Override protected void onDestroy(){executor.shutdownNow(); super.onDestroy();}
}
