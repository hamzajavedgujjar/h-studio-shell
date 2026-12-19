package pk.falak.linux;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.Build;
import android.os.SystemClock;
import android.view.View;
import java.util.Locale;

/** Decorative terminal replay. Only a display state is accepted, never an input code or key. */
final class AccessScanView extends View {
    enum Phase { IDLE, HANDSHAKE, AWAITING, CHECKING, REJECTED, OFFLINE, GRANTED }
    private static final String[] DEMO_BYTES={
        "7A 02 5F 1C A8 33 DE 40", "31 C6 0D 92 5B E7 18 A4",
        "C0 46 2B 74 0A 8E 41 D2", "D1 09 AE 5C 23 F0 B7 66",
        "4C 77 19 CE 01 DA 68 2A", "6F EB 32 DA 57 01 BC C9"
    };
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float dp,sp;
    private final int ink;
    private static final String[] CAPTIONS={"Trace A  : ","Trace B  : ","Trace C  : ","Trace D  : ","Trace E  : ","Trace F  : "};
    private Phase phase=Phase.IDLE;
    private long started;
    private long stop;
    private long cachedTick=-1;
    private String counter="";
    AccessScanView(Context c,int color){
        super(c);
        dp=c.getResources().getDisplayMetrics().density;
        sp=c.getResources().getDisplayMetrics().scaledDensity;
        ink=color;
        p.setTypeface(Typeface.MONOSPACE);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        setFocusable(false);setClickable(false);
    }
    void scan(Phase next){
        long now=SystemClock.uptimeMillis();
        if(next==Phase.HANDSHAKE||started==0||!moving()&&next==Phase.CHECKING)started=now;
        phase=next;stop=now;cachedTick=-1;invalidate();
    }
    private boolean moving(){return phase==Phase.HANDSHAKE||phase==Phase.AWAITING||phase==Phase.CHECKING;}
    private String label(){
        switch(phase){
            case HANDSHAKE:return "CONNECTING";
            case AWAITING:return "READY";
            case CHECKING:return "VERIFYING CODE…";
            case REJECTED:return "PERMISSION DENIED";
            case OFFLINE:return "VERIFICATION PAUSED";
            case GRANTED:return "PERMISSION GRANTED";
            default:return "STANDBY";
        }
    }
    private void centered(Canvas c,String text,float y){
        c.drawText(text,(getWidth()-p.measureText(text))*.5f,y,p);
    }
    @Override protected void onDraw(Canvas c){
        final boolean motion=(Build.VERSION.SDK_INT<26||ValueAnimator.areAnimatorsEnabled())&&moving();
        final long clock=motion?SystemClock.uptimeMillis():stop;
        final long time=started==0?0:Math.min(3599999L,Math.max(0L,clock-started));
        final long tick=time/100;
        final int frame=(int)(tick%DEMO_BYTES.length);
        if(tick!=cachedTick){
            cachedTick=tick;
            counter=String.format(Locale.ROOT,"[%02d:%02d:%02d]  %07d frames",
                time/3600000,time/60000%60,time/1000%60,tick*137);
        }
        final float fit=getWidth()/25f;
        final float h=getHeight();
        final float left=dp*9;
        p.setTextSize(Math.min(sp*15,fit));
        p.setColor(ink);p.setAlpha(245);
        centered(c,"aircrack-ng",h*.075f);
        p.setTextSize(Math.min(sp*13,fit));
        c.drawText(counter,left,h*.19f,p);
        final float x=left,y=h*.239f,end=getWidth()-left;
        p.setAlpha(90);c.drawLine(x,y,end,y,p);
        p.setAlpha(245);
        if(phase==Phase.GRANTED)c.drawLine(x,y,end,y,p);
        else if(moving()){
            float width=Math.max(1,end-x-dp*40);
            float dx=(float)(time%1600)/1600f*width;
            c.drawRect(x+dx,y-dp,x+dx+dp*40,y+dp,p);
        }
        p.setTextSize(Math.min(sp*17,getWidth()/24f));
        centered(c,label(),h*.36f);
        p.setTextSize(Math.min(sp*13,getWidth()/25f));
        for(int row=0;row<CAPTIONS.length;row++){
            final String t=DEMO_BYTES[(frame+row)%DEMO_BYTES.length];
            p.setAlpha(row==frame?255:165);
            final float line=h*(.48f+.076f*row);
            c.drawText(CAPTIONS[row],x,line,p);
            c.drawText(t,x+dp*90,line,p);
        }
        p.setAlpha(150);
        c.drawText(phase==Phase.GRANTED?"Opening workspace…":"Demo values only",x,h*.96f,p);
        if(motion&&isShown()&&hasWindowFocus())postInvalidateDelayed(90);
    }
    @Override public void onWindowFocusChanged(boolean focused){
        super.onWindowFocusChanged(focused);
        if(focused)invalidate();
    }
}
