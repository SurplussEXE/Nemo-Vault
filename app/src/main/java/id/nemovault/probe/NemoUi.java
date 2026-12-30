package id.nemovault.probe;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.view.View;
import android.widget.Button;

final class NemoUi {
    static final int BG=0xff0b0c0d, PANEL=0xff181a1d, BORDER=0xff303338, WHITE=0xfff5f5f5, MUTED=0xffa9afb6, ACCENT=0xff24d4d0;
    static int dp(Context c,float n){return Math.round(n*c.getResources().getDisplayMetrics().density);}
    static GradientDrawable surface(Context c,int fill,int stroke,float radius){
        GradientDrawable d=new GradientDrawable();d.setColor(fill);d.setCornerRadius(dp(c,radius));
        if(stroke!=0)d.setStroke(dp(c,1),stroke);return d;
    }
    static Button button(Context c,String text,Runnable action){
        Button b=new Button(c);b.setText(text);b.setAllCaps(false);b.setTextSize(13);
        b.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));b.setMinHeight(dp(c,48));b.setMinimumHeight(dp(c,48));
        b.setPadding(dp(c,8),dp(c,4),dp(c,8),dp(c,4));
        b.setTextColor(new ColorStateList(new int[][]{new int[]{-android.R.attr.state_enabled},new int[]{}},new int[]{0xff757a80,WHITE}));
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x3324d4d0),surface(c,PANEL,BORDER,18),null));
        b.setStateListAnimator(null);b.setOnClickListener(v->action.run());return b;
    }
    static void primary(Button b){
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x44000000),surface(b.getContext(),ACCENT,0,18),null));
        b.setTextColor(new ColorStateList(new int[][]{new int[]{-android.R.attr.state_enabled},new int[]{}},new int[]{0xff536968,0xff092221}));
        b.setOnTouchListener((v,e)->{if(!b.isEnabled())return false; if(e.getActionMasked()==0)v.animate().scaleX(.96f).scaleY(.96f).setDuration(90).start();else if(e.getActionMasked()==1||e.getActionMasked()==3)v.animate().scaleX(1).scaleY(1).setDuration(120).start();return false;});
    }
    static CharSequence brand(String name){
        SpannableString s=new SpannableString(name);int at=name.indexOf("Nemo");if(at>=0)s.setSpan(new ForegroundColorSpan(ACCENT),at,at+4,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        s.setSpan(new StyleSpan(Typeface.BOLD),0,s.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);return s;
    }
}
