package pk.falak.linux;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.Build;
import android.os.SystemClock;
import android.view.View;

/** Artwork only. No terminal process, network requests, input, or real device data. */
final class AccessBackdropView extends View {
    static final String[] NAMES={"Matrix Green","Neon Cyberpunk","Cinematic Scan"};
    static final int[][] PALETTES={
        {0xff020806,0xff061a0d,0xff27f86f,0xffbaffce,0xff65ff96},
        {0xff090516,0xff241139,0xffff40bb,0xffffcefc,0xff40defa},
        {0xff031018,0xff08253c,0xff28bfff,0xffd8faff,0xffffa864}
    };
    private static final String[] GLYPHS={
        "0","1","2","3","4","5","6","7","8","9","A","B","C","D","E","F",
        "+","×","⌁","⟋","┃","▛","░","▰"
    };
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float dp;
    private final long born=SystemClock.uptimeMillis();
    private int effect;
    private int cols, rows;
    private float w,h,cellW,cellH;
    private Shader bg,beam,halo,vignette;

    AccessBackdropView(Context context,int chosen){
        super(context);
        dp=context.getResources().getDisplayMetrics().density;
        setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        setFocusable(false);
        setClickable(false);
        paint.setTypeface(Typeface.MONOSPACE);
        effect=clamp(chosen);
    }

    static int clamp(int index){return index>=0&&index<NAMES.length?index:0;}

    void changeEffect(int next){
        effect=clamp(next);
        initShaders();
        invalidate();
    }

    @Override protected void onSizeChanged(int width,int height,int oldW,int oldH){
        super.onSizeChanged(width,height,oldW,oldH);
        w=width;h=height;
        cols=Math.max(8,Math.min(44,(int)(w/(dp*14f))));
        rows=Math.max(5,Math.min(66,(int)(h/(dp*16f))));
        cellW=w/cols;cellH=h/rows;
        initShaders();
    }

    private void initShaders(){
        if(w<=0||h<=0)return;
        final int[] p=PALETTES[effect];
        bg=new LinearGradient(w*.10f,0,w*.9f,h,
            new int[]{p[1],p[0],p[1]},new float[]{0f,.56f,1f},Shader.TileMode.CLAMP);
        final int rgb=p[4]&0x00ffffff;
        halo=new RadialGradient(w*.55f,h*.40f,Math.max(w,h)*.64f,
            new int[]{0x38000000|rgb,0x12000000|(p[2]&0xffffff),0},null,Shader.TileMode.CLAMP);
        vignette=new RadialGradient(w*.50f,h*.47f,Math.max(w,h)*.67f,
            new int[]{0,0,0xaf000008},new float[]{0f,.48f,1f},Shader.TileMode.CLAMP);
        beam=new LinearGradient(0,0,w,0,
            new int[]{rgb,0xc9000000|rgb,rgb},null,Shader.TileMode.CLAMP);
    }

    private void style(int color,int alpha,Paint.Style type){
        paint.setShader(null);
        paint.setStyle(type);
        paint.setColor(color);
        paint.setAlpha(alpha);
        paint.setStrokeWidth(Math.max(1,dp*.65f));
    }

    private void rain(Canvas c,long time,int[] palette){
        paint.setTypeface(Typeface.MONOSPACE);
        for(int col=0;col<cols;col++){
            final int millis=64+((col*57+31)%125);
            final int length=8+(col*7)%10;
            final float phase=(time/(float)millis)+(col*13%47);
            final int head=(int)phase;
            final float shift=phase-head;
            final float x=(col+.08f)*cellW;
            for(int tail=length-1;tail>=0;tail--){
                final int row=Math.floorMod(head-tail,rows+5)-3;
                if(row< -1||row>=rows)continue;
                final int glyph=Math.floorMod(col*59+row*31+head/3+tail*11,GLYPHS.length);
                final int strength=tail==0?188:Math.max(14,98-tail*6);
                final int color=tail==0?palette[3]:(effect==1&&col%4==0?palette[4]:palette[2]);
                style(color,strength,Paint.Style.FILL);
                paint.setTextSize(Math.min(cellW*1.26f,dp*17f));
                c.drawText(GLYPHS[glyph],x,(row+.95f+shift)*cellH,paint);
            }
        }
    }

    private void neon(Canvas c,long time,int[] p){
        final float horizon=h*.66f;
        style(p[4],68,Paint.Style.STROKE);
        for(int i=-8;i<=8;i++)
            c.drawLine(w*.5f+i*w*.019f,horizon,w*.5f+i*w*.16f,h,paint);
        final float offset=(time%1300L)/1300f;
        for(int i=0;i<8;i++){
            float t=(i+offset)/8f,y=horizon+(h-horizon)*t*t;
            c.drawLine(0,y,w,y,paint);
        }
        style(p[2],88,Paint.Style.STROKE);
        float inset=dp*13f;
        c.drawLine(inset,horizon,w-inset,horizon,paint);
        for(int i=0;i<11;i++){
            float x=w*.08f+i*w*.077f;
            float y=horizon-dp*(14+i*19%51);
            c.drawRect(x,y,x+w*.043f,horizon,paint);
        }
    }

    private void scanner(Canvas c,long time,int[] p){
        final float cx=w*.5f,cy=h*.24f,r=Math.min(w*.43f,h*.23f);
        style(p[2],75,Paint.Style.STROKE);
        c.drawCircle(cx,cy,r,paint);
        c.drawCircle(cx,cy,r*.80f,paint);
        c.drawCircle(cx,cy,r*.57f,paint);
        float a=(time%11000L)*360f/11000f;
        style(p[4],195,Paint.Style.STROKE);
        paint.setStrokeWidth(dp*1.8f);
        c.drawArc(cx-r,cy-r,cx+r,cy+r,a,43f,false,paint);
        c.drawArc(cx-r,cy-r,cx+r,cy+r,a+180f,23f,false,paint);
        for(int i=0;i<12;i++){
            double t=i*Math.PI/6.0;
            c.drawLine(cx+(float)Math.cos(t)*r*.90f,cy+(float)Math.sin(t)*r*.90f,
                       cx+(float)Math.cos(t)*r*.95f,cy+(float)Math.sin(t)*r*.95f,paint);
        }
    }

    @Override protected void onDraw(Canvas c){
        super.onDraw(c);
        if(w<=0||h<=0)return;
        final boolean motion=Build.VERSION.SDK_INT<26||ValueAnimator.areAnimatorsEnabled();
        final long time=motion?SystemClock.uptimeMillis()-born:850L;
        final int[] p=PALETTES[effect];
        style(Color.WHITE,255,Paint.Style.FILL);
        paint.setShader(bg);
        c.drawRect(0,0,w,h,paint);

        paint.setShader(halo);
        c.drawRect(0,0,w,h,paint);
        if(effect==1)neon(c,time,p);
        rain(c,time,p);
        if(effect==2)scanner(c,time,p);

        style(Color.WHITE,255,Paint.Style.FILL);
        paint.setShader(vignette);
        c.drawRect(0,0,w,h,paint);
        final float y=(time%6900L)/6900f*h;
        style(p[4],255,Paint.Style.FILL);
        paint.setShader(beam);
        c.drawRect(0,y,w,y+dp*1.6f,paint);
        final float inset=dp*10f, len=dp*24f;
        style(p[4],152,Paint.Style.STROKE);
        paint.setStrokeWidth(dp*1.1f);
        for(int ix=0;ix<2;ix++)for(int iy=0;iy<2;iy++){
            final float x=ix==0?inset:w-inset, edge=iy==0?inset:h-inset;
            c.drawLine(x,edge,x+(ix==0?len:-len),edge,paint);
            c.drawLine(x,edge,x,edge+(iy==0?len:-len),paint);
        }
        if(motion&&isShown()&&hasWindowFocus())postInvalidateDelayed(32L);
    }

    @Override public void onWindowFocusChanged(boolean focused){
        super.onWindowFocusChanged(focused);
        if(focused)invalidate();
    }
    @Override protected void onVisibilityChanged(View view,int visibility){
        super.onVisibilityChanged(view,visibility);
        if(visibility==VISIBLE)invalidate();
    }
}
