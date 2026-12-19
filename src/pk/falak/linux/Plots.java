package pk.falak.linux;
import android.view.View;
import android.graphics.*;
import static pk.falak.linux.Frost.*;

final class Plots {
    private Plots(){}
    static class Wave extends View {
        Main a;Paint p=new Paint(3); Path path=new Path(),fill=new Path();
        Wave(Main a){super(a);this.a=a;setContentDescription("Network history, download and upload");}
        protected void onDraw(Canvas c){
            Telemetry t=a.data;float w=getWidth(),h=getHeight();
            p.setShader(null);p.setStrokeWidth(1);p.setColor(AppSkin.opacity(a.skin().accent,0x20));
            for(int i=0;i<5;i++)c.drawLine(0,h*i/4,w,h*i/4,p);
            p.setColor(AppSkin.opacity(a.skin().edge,0x25));
            for(int i=0;i<13;i++)c.drawLine(w*i/12,0,w*i/12,h,p);
            float max=1024;for(int i=0;i<Telemetry.N;i++)max=Math.max(max,Math.max(t.rx[i],t.tx[i]));
            if(t.count>0){plot(c,t.tx,t.count,max,VIOLET,4);plot(c,t.rx,t.count,max,ICE,1);}
            else{
                p.setStyle(Paint.Style.FILL);p.setColor(a.uiText(MUTED));p.setTextSize(a.sp(11));
                c.drawText("Waiting for traffic counters",a.dp(2),h*.62f,p);
            }
        }
        void plot(Canvas c,float[] values,int count,float max,int color,int base){
            float w=getWidth()-a.dp(4),h=getHeight()-a.dp(base+3),step=w/(values.length-1f);
            int start=values.length-count;float px=start*step,py=h-(h-a.dp(5))*values[start]/max;
            path.reset();path.moveTo(px,py);
            for(int i=start+1;i<values.length;i++){
                float x=i*step, y=h-(h-a.dp(5))*values[i]/max;
                path.cubicTo((x+px)/2,py,(x+px)/2,y,x,y);px=x;py=y;
            }
            fill.set(path);fill.lineTo(w,h);fill.lineTo(start*step,h);fill.close();
            p.setStyle(Paint.Style.FILL);
            int ink=a.uiText(color);p.setShader(new LinearGradient(0,0,0,h,AppSkin.opacity(ink,0x63),ink&0xffffff,Shader.TileMode.CLAMP));
            c.drawPath(fill,p);p.setShader(null);p.setStyle(Paint.Style.STROKE);
            p.setStrokeJoin(Paint.Join.ROUND);p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(a.dp(6));p.setColor(AppSkin.opacity(ink,0x19));c.drawPath(path,p);
            p.setStrokeWidth(a.dp(1.65f));p.setColor(a.uiText(color));c.drawPath(path,p);
            p.setStyle(Paint.Style.FILL);c.drawCircle(px,py,a.dp(2.6f),p);p.setColor(a.uiText(SNOW));c.drawCircle(px,py,a.dp(1),p);
        }
    }
    static class Gauge extends View {
        Main a;boolean temp; Paint p=new Paint(3); RectF ring=new RectF();
        Gauge(Main a,boolean temp){super(a);this.a=a;this.temp=temp;}
        void text(Canvas c,String s,float x,float y,int color,float size,boolean bold){
            p.setTypeface(bold?MED:Typeface.DEFAULT);p.setTextSize(a.sp(size));
            if(p.measureText(s)>getWidth()-a.dp(4))p.setTextSize(p.getTextSize()*(getWidth()-a.dp(4))/p.measureText(s));
            p.setStyle(Paint.Style.FILL);p.setColor(a.uiText(color));p.setTextAlign(Paint.Align.CENTER);
            c.drawText(s,x,y-(p.ascent()+p.descent())/2,p);
        }
        protected void onDraw(Canvas c){
            Telemetry.Reading n=a.data.now;
            float val=temp?n.temp:n.load; boolean ok=!Float.isNaN(val)&&val>=0;
            float ratio=ok?Math.min(1,val/(temp?90:100)):0;
            float x=getWidth()*.5f,y=getHeight()*.50f,r=Math.min(getWidth()*.4f,getHeight()*.397f);
            p.setStyle(Paint.Style.STROKE);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeWidth(a.dp(1));
            for(int i=0;i<=34;i++){
                double v=Math.toRadians(140+i*260/34f);float u=(float)Math.cos(v),m=(float)Math.sin(v),k=i%4==0?7:5;
                p.setColor(ok&&i<=ratio*34?a.skin().accent:AppSkin.opacity(a.skin().muted,0x68));
                c.drawLine(x+u*(r+a.dp(4)),y+m*(r+a.dp(4)),x+u*(r+a.dp(k)),y+m*(r+a.dp(k)),p);
            }
            ring.set(x-r,y-r,x+r,y+r);
            p.setColor(a.skin().edge);p.setStrokeWidth(a.dp(5));c.drawArc(ring,140,260,false,p);
            if(ratio>0){
                p.setColor(AppSkin.opacity(a.skin().accent,0x26));p.setStrokeWidth(a.dp(11));c.drawArc(ring,140,260*ratio,false,p);
                p.setStrokeWidth(a.dp(5));p.setShader(new LinearGradient(x-r,0,x+r,0,a.skin().muted,a.skin().accent,Shader.TileMode.CLAMP));
                c.drawArc(ring,140,260*ratio,false,p);p.setShader(null);
                double v=Math.toRadians(140+260*ratio);
                p.setStyle(Paint.Style.FILL);p.setColor(a.uiText(SNOW));c.drawCircle(x+r*(float)Math.cos(v),y+r*(float)Math.sin(v),a.dp(2),p);
            }
            String v=ok?Math.round(val)+(temp?"°C":"%"):"—";
            String sub=!ok?(temp?"No sensor":"Measuring"):(temp?(n.batterySensor?"Battery":"CPU sensor"):(n.appOnly?"App · 1 core":"All cores"));
            text(c,v,x,y-a.dp(4),SNOW,24,true);text(c,sub,x,y+a.dp(16),SILVER,10,false);
            String desc=(temp?"System Temp ":"Core Load ")+v+" "+sub;
            if(!desc.contentEquals(getContentDescription()==null?"":getContentDescription()))setContentDescription(desc);
        }
    }
    static class Toggle extends View {
        final Main a;boolean on,enabled;
        Toggle(Main a,boolean value,boolean enabled){super(a);this.a=a;this.on=value;this.enabled=enabled;setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
        protected void onDraw(Canvas c){
            float h=a.dp(22),x=getWidth()*.5f,y=getHeight()*.5f,w=a.dp(40);
            Paint p=new Paint(3);p.setColor(on?AppSkin.opacity(a.skin().accent,0x55):enabled?a.skin().surface:AppSkin.opacity(a.skin().surface,0x72));
            c.drawRoundRect(x-w/2,y-h/2,x+w/2,y+h/2,h/2,h/2,p);
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(Math.max(1,a.dp(.9f)));p.setColor(on?a.uiText(ICE):AppSkin.opacity(a.skin().edge,0x77));
            c.drawRoundRect(x-w/2,y-h/2,x+w/2,y+h/2,h/2,h/2,p);
            p.setStyle(Paint.Style.FILL);p.setColor(on?a.uiText(ICE):enabled?a.uiText(SILVER):a.skin().muted);
            c.drawCircle(x+(on?1:-1)*(w-h)/2,y,a.dp(7.5f),p);
        }
    }
}
