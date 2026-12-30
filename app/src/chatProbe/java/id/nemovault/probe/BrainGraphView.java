package id.nemovault.probe;

import android.content.Context;
import android.graphics.*;
import android.view.*;
import java.util.*;
import java.util.function.Consumer;

/** Lightweight interactive graph. Every peripheral node is a real database entry. */
final class BrainGraphView extends View {
    private final List<BrainPolicy.Memory> entries;
    private final Consumer<BrainPolicy.Memory> select;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final ScaleGestureDetector zoom;
    private final GestureDetector pan;
    private float scale=1f,offsetX,offsetY;
    BrainGraphView(Context c,List<BrainPolicy.Memory> records,Consumer<BrainPolicy.Memory> select){
        super(c);this.entries=new ArrayList<>(records.subList(0,Math.min(records.size(),24)));this.select=select;
        setBackgroundColor(NemoUi.BG);setContentDescription("Interactive memory graph. Turquoise links indicate shared tag or project. Pan, pinch to zoom, tap a memory. List view is also available.");
        zoom=new ScaleGestureDetector(c,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
            @Override public boolean onScale(ScaleGestureDetector d){scale=Math.max(.5f,Math.min(3f,scale*d.getScaleFactor()));invalidate();return true;}
        });
        pan=new GestureDetector(c,new GestureDetector.SimpleOnGestureListener(){
            @Override public boolean onDown(MotionEvent e){return true;}
            @Override public boolean onScroll(MotionEvent a,MotionEvent b,float dx,float dy){if(!zoom.isInProgress()){offsetX=Math.max(-getWidth()*2f,Math.min(getWidth()*2f,offsetX-dx));offsetY=Math.max(-getHeight()*2f,Math.min(getHeight()*2f,offsetY-dy));invalidate();}return true;}
            @Override public boolean onSingleTapUp(MotionEvent e){float x=(e.getX()-getWidth()/2f-offsetX)/scale,y=(e.getY()-getHeight()/2f-offsetY)/scale;for(int i=0;i<entries.size();i++){PointF p=point(i);if(Math.hypot(x-p.x,y-p.y)<dp(24)){performClick();select.accept(entries.get(i));return true;}}return true;}
            @Override public boolean onDoubleTap(MotionEvent e){scale=1;offsetX=offsetY=0;invalidate();return true;}
        });
    }
    private float dp(float x){return x*getResources().getDisplayMetrics().density;}
    private PointF point(int i){
        int count=entries.size(), ring=i<8?0:1;
        int n=ring==0?Math.min(8,count):count-8;int j=ring==0?i:i-8;
        float base=Math.max(dp(65),Math.min(getWidth(),getHeight())*.25f);
        float radius=ring==0?base:base*1.65f;
        double angle=2*Math.PI*j/Math.max(1,n)-Math.PI/2+(ring==1?.19:0);
        return new PointF((float)(radius*Math.cos(angle)),(float)(radius*Math.sin(angle)));
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);c.save();c.translate(getWidth()/2f+offsetX,getHeight()/2f+offsetY);c.scale(scale,scale);
        paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(dp(1));paint.setColor(0xff4a4a4a);
        for(int i=0;i<entries.size();i++){PointF p=point(i);c.drawLine(0,0,p.x,p.y,paint);}
        paint.setColor(0xff167b79);int linked=0;for(int i=0;i<entries.size()&&linked<36;i++)for(int j=i+1;j<entries.size()&&linked<36;j++)if(WorkspacePolicy.related(entries.get(i),entries.get(j))){PointF a=point(i),b=point(j);c.drawLine(a.x,a.y,b.x,b.y,paint);linked++;}
        paint.setStyle(Paint.Style.FILL);paint.setColor(NemoUi.ACCENT);c.drawCircle(0,0,dp(27),paint);
        paint.setColor(0xff171717);paint.setTextAlign(Paint.Align.CENTER);paint.setTextSize(dp(11));c.drawText("BRAIN",0,dp(4),paint);
        for(int i=0;i<entries.size();i++){
            BrainPolicy.Memory m=entries.get(i);PointF p=point(i);paint.setColor(m.pinned?NemoUi.ACCENT:0xffeeeeee);c.drawCircle(p.x,p.y,dp(8),paint);
            if(m.locked){paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(dp(1.5f));c.drawCircle(p.x,p.y,dp(12),paint);paint.setStyle(Paint.Style.FILL);}
            paint.setColor(0xffdddddd);paint.setTextSize(dp(10));String title=m.title.length()>16?m.title.substring(0,15)+"…":m.title;c.drawText(title,p.x,p.y+dp(21),paint);
        }
        if(entries.isEmpty()){paint.setColor(0xffaaaaaa);paint.setTextSize(dp(12));c.drawText("No saved memories",0,dp(50),paint);}
        c.restore();
    }
    @Override public boolean onTouchEvent(MotionEvent e){zoom.onTouchEvent(e);pan.onTouchEvent(e);return true;}
    @Override public boolean performClick(){super.performClick();return true;}
}
