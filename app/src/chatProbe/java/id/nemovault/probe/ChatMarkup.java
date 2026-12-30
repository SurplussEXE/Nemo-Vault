package id.nemovault.probe;

import android.graphics.Color;
import android.graphics.Typeface;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.*;
import java.util.regex.Pattern;
import java.util.regex.Matcher;

/** Native, selectable rich text. Never parses HTML, links, or executes code.
 * Preserve every original character, including unfinished streaming fences. */
final class ChatMarkup {
    private static final Pattern INLINE=Pattern.compile("\\*\\*([^*\\n]+)\\*\\*|`([^`\\n]+)`");
    static CharSequence render(String raw){
        SpannableStringBuilder text=new SpannableStringBuilder(raw);
        boolean fenced=false;
        for(int start=0;start<raw.length();){
            int newline=raw.indexOf('\n',start),end=newline<0?raw.length():newline;
            String line=raw.substring(start,end);boolean marker=line.trim().startsWith("```");
            if(marker||fenced){
                span(text,new TypefaceSpan("monospace"),start,end);
                span(text,new BackgroundColorSpan(0xff202427),start,end);
                span(text,new ForegroundColorSpan(0xffcbe9e5),start,end);
                if(marker)fenced=!fenced;
            }else{
                if(line.equals("You")||line.equals("Codex")){
                    span(text,new StyleSpan(Typeface.BOLD),start,end);
                    span(text,new ForegroundColorSpan(line.equals("You")?NemoUi.WHITE:NemoUi.ACCENT),start,end);
                }else if(line.matches("^#{1,6}\\s+.*")){
                    span(text,new StyleSpan(Typeface.BOLD),start,end);span(text,new RelativeSizeSpan(1.16f),start,end);
                }
                Matcher match=INLINE.matcher(line);while(match.find()){
                    if(match.group(1)!=null)span(text,new StyleSpan(Typeface.BOLD),start+match.start(),start+match.end());
                    else{span(text,new TypefaceSpan("monospace"),start+match.start(),start+match.end());span(text,new BackgroundColorSpan(0xff202427),start+match.start(),start+match.end());}
                }
            }
            start=end+1;
        }
        return text;
    }
    private static void span(SpannableStringBuilder s,Object span,int start,int end){if(end>start)s.setSpan(span,start,end,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);}
}
