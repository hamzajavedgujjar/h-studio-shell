package pk.falak.linux;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.content.res.ColorStateList;
import android.text.*;
import android.util.*;
import android.view.*;
import android.widget.*;
import java.util.Locale;

/** Shared drawing primitives. Soft gradients are rendered behind translucent panels
 * on API 24+ without requesting a GPU blur layer or sampling another window. */
class Frost extends Activity {
    static final int INK=0xff08121f, SLATE=0xff1e293b, ICE=0xff00f0ff, SNOW=0xfff2f8ff,
        SILVER=0xffcbd5e1, MUTED=0xff9aafc3, DIM=0xff849ab3, VIOLET=0xffbba7ff, ROSE=0xffff96ad,
        EDGE=0x354fa4bf, HAIR=0x23cbd5e1, TINT=0x1800f0ff;
    static final int MATCH=-1, WRAP=-2;
    static final Typeface MED=Typeface.create("sans-serif-medium",Typeface.NORMAL);
    static String fmt(String s,Object... a){return String.format(Locale.US,s,a);}
    int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    int sp(float n){return Math.round(n*getResources().getDisplayMetrics().scaledDensity);}
    int width(){return getResources().getConfiguration().screenWidthDp;}
    int pad(){return Math.max(width()<360?12:17,(width()-552)/2);}
    int theme(int normal,int narrow){return width()<355?narrow:normal;}
    boolean lightUi(){return this instanceof Main&&DesktopStyle.index((Main)this)==Appearance.DAY;}
    int skinIndex(){return this instanceof Main?IconStyle.index((Main)this):0;}
    AppSkin skin(){return AppSkin.of(skinIndex(),lightUi());}
    int uiText(int color){return AppSkin.text(color,lightUi(),skinIndex());}
    int uiSurface(int color){return AppSkin.surface(color,lightUi(),skinIndex());}
    int uiButtonText(int fg,int back){return AppSkin.buttonText(fg,back,lightUi(),skinIndex());}
    AlertDialog.Builder dialog(){
        int preset=skinIndex();if(preset!=0){
            int style=getResources().getIdentifier("Skin"+preset+(lightUi()?"Day":"Night"),"style",getPackageName());
            if(style!=0)return new AlertDialog.Builder(this,style);
        }
        return lightUi()?new AlertDialog.Builder(this,android.R.style.Theme_Material_Light_Dialog_Alert):new AlertDialog.Builder(this);
    }

    void box(View v,int x,int y){v.setPadding(dp(x),dp(y),dp(x),dp(y));}
    LinearLayout line(boolean column){
        LinearLayout l=new LinearLayout(this);
        l.setOrientation(column?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);
        l.setGravity(column?Gravity.TOP:Gravity.CENTER_VERTICAL);
        return l;
    }
    LinearLayout row(){return line(false);}
    LinearLayout col(){return line(true);}
    void add(LinearLayout l,View v,int w,int h,int left,int top,float weight){
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(w<0?w:dp(w),h<0?h:dp(h),weight);
        lp.setMargins(dp(left),dp(top),0,0); l.addView(v,lp);
    }
    void add(LinearLayout l,View v,int h,int top){add(l,v,MATCH,h,0,top,0);}
    void add(LinearLayout l,View v){add(l,v,WRAP,0);}
    void grow(LinearLayout l,View v,int h,int left){add(l,v,0,h,left,0,1);}
    void fill(LinearLayout l,View v,int top){add(l,v,MATCH,0,0,top,1);}
    void space(LinearLayout l,int n){add(l,new Space(this),n,n,0,0,0);}
    void divider(LinearLayout l){View v=new View(this);v.setBackgroundColor(uiSurface(HAIR));l.addView(v,new LinearLayout.LayoutParams(MATCH,Math.max(1,dp(.65f))));}
    TextView txt(String s,float size,int color,boolean bold){
        TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(uiText(color));
        t.setTypeface(bold?MED:Typeface.DEFAULT);t.setIncludeFontPadding(false);t.setGravity(Gravity.CENTER_VERTICAL);
        return t;
    }
    TextView mono(String s,float size,int color){
        TextView t=txt(s,size,color,false);t.setTypeface(Typeface.MONOSPACE);t.setLetterSpacing(.02f);return t;
    }
    TextView cap(String s,int color){
        TextView t=txt(s,10,color,true);t.setLetterSpacing(.13f);return t;
    }
    TextView one(TextView t){t.setSingleLine();t.setEllipsize(TextUtils.TruncateAt.END);return t;}
    GradientDrawable bg(int color,float radius,int border){
        GradientDrawable d=new GradientDrawable();d.setColor(uiSurface(color));d.setCornerRadius(dp(skinIndex()==0||radius==0||radius>=25?radius:Math.min(radius,skin().corner)));
        if(border!=0)d.setStroke(Math.max(1,dp(skinIndex()==0?.85f:skin().stroke)),uiSurface(border));return d;
    }
    final class Glass extends GradientDrawable {
        final Paint rim=new Paint(Paint.ANTI_ALIAS_FLAG);
        final Paint haze=new Paint(Paint.ANTI_ALIAS_FLAG);
        final boolean accent;final float radius;
        final RectF bounds=new RectF();
        Glass(int r,boolean luminous){
            super(Orientation.TL_BR,Frost.this.lightUi()?
              (luminous?new int[]{0xfffafcff,0xffe2edf9,0xfff0f5fc}:new int[]{0xfffcfdff,0xffeef3f9,0xffe5edf6}):luminous?
              new int[]{0xaf436078,0xbe203b50,0xdc122338}:
              new int[]{0xb338506a,0xc11e293b,0xd516263d});
            accent=luminous;radius=dp(r);
            setCornerRadius(radius);rim.setStyle(Paint.Style.STROKE);rim.setStrokeWidth(Math.max(1,dp(.85f)));
        }
        @Override protected void onBoundsChange(Rect b){
            super.onBoundsChange(b);if(b.isEmpty()||rim==null)return;
            bounds.set(b);float s=rim.getStrokeWidth()/2;bounds.inset(s,s);
            rim.setShader(new LinearGradient(b.left,b.top,b.right,b.bottom,
                Frost.this.lightUi()?new int[]{0xffc0d2e6,0xffb5c9de,0xffc8d9e8,0xffb4c4d5}:accent?new int[]{0xffa7faff,0xbe00f0ff,0x452595bf,0xa800f0ff}:
                       new int[]{0xaad9fcff,0x574cc1dc,0x2bdce3fe,0x6082d9f8},
                new float[]{0,.36f,.72f,1},Shader.TileMode.CLAMP));
            haze.setShader(new LinearGradient(b.left,b.top,b.left+b.width()*.8f,b.bottom,
               new int[]{0x1ddcfcff,0x08b9edff,0x00cfedff,0x0874afff,0x0000ffff},
               new float[]{0,.18f,.33f,.56f,1},Shader.TileMode.CLAMP));
        }
        public void draw(Canvas c){
            super.draw(c);c.drawRoundRect(bounds,radius,radius,haze);
            if(accent){
                rim.setAlpha(35);rim.setStrokeWidth(dp(5));c.drawRoundRect(bounds,radius,radius,rim);
                rim.setAlpha(255);rim.setStrokeWidth(Math.max(1,dp(.85f)));
            }
            c.drawRoundRect(bounds,radius,radius,rim);
        }
    }
    GradientDrawable glass(int r,boolean luminous){
        if(skinIndex()==0)return new Glass(r,luminous);
        AppSkin s=skin();
        GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{luminous?s.selected:s.surface,s.panel,s.surface});
        d.setCornerRadius(dp(Math.min(r,s.corner)));d.setStroke(Math.max(1,dp(s.stroke)),luminous?s.accent:s.edge);return d;
    }
    LinearLayout card(int x,int y,boolean light){
        LinearLayout l=col();box(l,x,y);l.setBackground(glass(20,light));return l;
    }
    void tap(View v,View.OnClickListener cb){
        v.setFocusable(true);v.setClickable(true);v.setOnClickListener(cb);
        v.setForeground(new RippleDrawable(ColorStateList.valueOf(AppSkin.opacity(skin().accent,0x35)),null,bg(0xff000000,14,0)));
        v.setAccessibilityDelegate(new View.AccessibilityDelegate(){
            public void onInitializeAccessibilityNodeInfo(View host,android.view.accessibility.AccessibilityNodeInfo n){
                super.onInitializeAccessibilityNodeInfo(host,n);n.setClassName("android.widget.Button");
            }
        });
    }
    TextView button(String s,int size,int fg,int back,int border,View.OnClickListener cb){
        TextView t=one(txt(s,size,fg,true));t.setTextColor(uiButtonText(fg,back));t.setGravity(Gravity.CENTER);
        t.setBackground(bg(back,12,border));box(t,6,0);tap(t,cb);return t;
    }
    TextView pill(String s,int fg,int back){
        TextView t=one(txt(s,10,fg,true));t.setLetterSpacing(.045f);t.setGravity(Gravity.CENTER);
        t.setBackground(bg(back,30,0));box(t,10,5);return t;
    }
    EditText editorField(){
        EditText e=new EditText(this);AppSkin p=skin();e.setTextColor(p.text);e.setHintTextColor(p.muted);e.setHighlightColor(AppSkin.opacity(p.accent,0x55));e.setBackgroundTintList(ColorStateList.valueOf(p.edge));return e;
    }
    ScrollView scrolling(LinearLayout content){
        ScrollView s=new ScrollView(this);s.setVerticalScrollBarEnabled(false);s.setFillViewport(true);
        s.addView(content,new ScrollView.LayoutParams(MATCH,WRAP));return s;
    }
    HorizontalScrollView strip(LinearLayout content){
        HorizontalScrollView s=new HorizontalScrollView(this);s.setHorizontalScrollBarEnabled(false);
        s.addView(content,new FrameLayout.LayoutParams(WRAP,MATCH));return s;
    }
    void section(LinearLayout p,String name,int top){add(p,cap(name,SILVER),17,top);}
    void note(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    void info(String title,String message){sheet(title,message,"OK",false,null);}
    void sheet(String title,String message,String ok,boolean danger,Runnable act){
        if(isFinishing()||isDestroyed())return;
        Dialog d=new Dialog(this); d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout c=card(21,20,true);
        add(c,txt(title,20,SNOW,true));TextView para=txt(message,14,SILVER,false);para.setLineSpacing(dp(3),1);
        para.setTextIsSelectable(true);add(c,para,WRAP,12);
        LinearLayout r=row();
        if(act!=null)grow(r,button("Cancel",14,SILVER,0x14ffffff,HAIR,v->d.dismiss()),46,0);
        grow(r,button(ok,14,INK,danger?ROSE:ICE,0,v->{d.dismiss();if(act!=null)act.run();}),46,act==null?0:9);
        add(c,r,WRAP,18);
        d.setContentView(scrolling(c));Window w=d.getWindow();w.setBackgroundDrawable(new ColorDrawable(0));
        w.setDimAmount(.68f);d.show();w.setLayout(Math.min(dp(450),getResources().getDisplayMetrics().widthPixels-dp(32)),WRAP);
    }
    void keyboard(View view,boolean show){
        android.view.inputmethod.InputMethodManager m=(android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE);
        if(show){view.requestFocus();m.showSoftInput(view,0);}else m.hideSoftInputFromWindow(view.getWindowToken(),0);
    }
    Bitmap emblem;
    Bitmap logo(){
        if(emblem==null){BitmapFactory.Options o=new BitmapFactory.Options();o.inSampleSize=2;
            emblem=BitmapFactory.decodeResource(getResources(),R.drawable.dragon,o);}
        return emblem;
    }
    ImageView dragon(int radius){
        ImageView v=new ImageView(this){
            final Path mask=new Path();
            protected void onDraw(Canvas c){
                int k=c.save();mask.reset();mask.addRoundRect(0,0,getWidth(),getHeight(),dp(radius),dp(radius),Path.Direction.CW);
                c.clipPath(mask);super.onDraw(c);c.restoreToCount(k);
            }
        };v.setBackground(bg(0, radius,0));
        v.setClipToOutline(true);v.setScaleType(ImageView.ScaleType.FIT_CENTER);v.setImageBitmap(logo());return v;
    }
    Image glyph(String id,int color){return new Image(this,id,uiText(color),0);}
    Image ico(String id,int color,int inner){return new Image(this,id,uiText(color),inner);}
    void icon(LinearLayout l,String id,int color,int size){add(l,glyph(id,color),size,size,0,0,0);}
    Image control(String id,String name,View.OnClickListener cb){
        Image g=skinIndex()!=0&&this instanceof Main?IconStyle.image((Main)this,id,40,true):ico(id,SILVER,10);if(skinIndex()==0)g.setBackground(bg(0x15cbd5e1,13,HAIR));g.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);g.setContentDescription(name);tap(g,cb);return g;
    }
    LinearLayout heading(String name,String symbol){
        LinearLayout l=row();icon(l,symbol,ICE,18);grow(l,txt(name,15,SNOW,true),WRAP,9);return l;
    }
    /** Preblur the decorative background once per window size on an offscreen
     * canvas. The transparent panels let the blurred light show through. */
    static final class Sky extends View{
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        Bitmap texture,wallpaper;final Rect frame=new Rect(),crop=new Rect();boolean light;int wallpaperId,skinPreset;
        void setAppearance(boolean value,int preset,int res){
            light=value;skinPreset=preset;
            if(wallpaperId!=res){wallpaperId=res;BitmapFactory.Options opt=new BitmapFactory.Options();opt.inSampleSize=2;wallpaper=BitmapFactory.decodeResource(getResources(),res,opt);}
            invalidate();
        }
        Sky(Context c){super(c);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
        void fog(Canvas c,float x,float y,float r,int color){
            p.setAlpha(255);p.setShader(new RadialGradient(x,y,r,color,color&0xffffff,Shader.TileMode.CLAMP));c.drawCircle(x,y,r,p);
        }
        protected void onSizeChanged(int w,int h,int oldW,int oldH){
            if(w<=0||h<=0)return;frame.set(0,0,w,h);
            int rw=192,rh=Math.min(520,Math.max(100,Math.round(rw*h/(float)w)));
            texture=Bitmap.createBitmap(rw,rh,Bitmap.Config.ARGB_8888);
            Canvas c=new Canvas(texture);c.drawColor(INK);p.setStyle(Paint.Style.FILL);
            fog(c,0,rh*.09f,155,0x77376a87);
            fog(c,182,rh*.32f,126,0x7023838b);
            fog(c,15,rh*.8f,175,0x71394c7a);
            p.setShader(null);p.setStyle(Paint.Style.STROKE);p.setMaskFilter(new BlurMaskFilter(15,BlurMaskFilter.Blur.NORMAL));
            p.setStrokeWidth(19);p.setColor(0x99229fbe);Path sweep=new Path();
            sweep.moveTo(-30,rh*.67f);sweep.cubicTo(48,rh*.29f,170,rh*.52f,210,rh*.15f);c.drawPath(sweep,p);
            p.setStrokeWidth(13);p.setColor(0x886e9dc9);sweep.reset();sweep.moveTo(115,rh*1.13f);
            sweep.cubicTo(108,rh*.67f,192,rh*.83f,210,rh*.56f);c.drawPath(sweep,p);
            p.setMaskFilter(null);p.setStyle(Paint.Style.FILL);p.setAlpha(255);
        }
        protected void onDraw(Canvas c){
            float w=getWidth(),h=getHeight();p.setAlpha(255);
            if(wallpaper!=null&&w>0&&h>0){
                float ratio=w/h,bw=wallpaper.getWidth(),bh=wallpaper.getHeight(),r=bw/bh;
                if(r>ratio){int cw=Math.round(bh*ratio);crop.set((int)(bw-cw)/2,0,(int)(bw+cw)/2,(int)bh);}
                else{int ch=Math.round(bw/ratio);crop.set(0,(int)(bh-ch)/2,(int)bw,(int)(bh+ch)/2);}
                p.setShader(null);p.setStyle(Paint.Style.FILL);c.drawBitmap(wallpaper,crop,frame,p);
                AppSkin skin=AppSkin.of(skinPreset,light);
                c.drawColor(AppSkin.opacity(skin.base,light?231:205));return;
            }
            if(light){
                p.setStyle(Paint.Style.FILL);p.setShader(new LinearGradient(0,0,w,h,new int[]{0xfff8fbff,0xffe8eff8,0xfff2f6fb},null,Shader.TileMode.CLAMP));
                c.drawRect(0,0,w,h,p);p.setShader(null);return;
            }
            if(texture!=null)c.drawBitmap(texture,null,frame,p);else c.drawColor(INK);
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1);p.setColor(0x1866e6ff);
            for(int i=0;i<8;i++){
                Path s=new Path();float y=h*.1f+i*14;
                s.moveTo(w*.47f,y-h*.25f);s.cubicTo(w*.92f,y+h*.12f,w*.8f,y-h*.05f,w*1.13f,y+h*.06f);
                c.drawPath(s,p);
            }p.setStyle(Paint.Style.FILL);p.setAlpha(255);
        }
    }
    /** All symbols are drawn on a 24-unit grid for consistent stroke weight. */
    static final class Image extends View{
        String id;int col;float inset; Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        Image(Context c,String id,int color,int pad){super(c);this.id=id;this.col=color;inset=pad*getResources().getDisplayMetrics().density;}
        void path(Canvas c,float... xy){Path s=new Path();s.moveTo(xy[0],xy[1]);for(int i=2;i<xy.length;i+=2)s.lineTo(xy[i],xy[i+1]);c.drawPath(s,p);}
        void rect(Canvas c,float l,float t,float r,float b,float k){c.drawRoundRect(l,t,r,b,k,k,p);}
        void dot(Canvas c,float x,float y,float d){p.setStyle(Paint.Style.FILL);c.drawCircle(x,y,d,p);p.setStyle(Paint.Style.STROKE);}
        protected void onDraw(Canvas c){
            float d=Math.min(getWidth(),getHeight())-2*inset;if(d<1)return;
            c.translate((getWidth()-d)/2,(getHeight()-d)/2);c.scale(d/24,d/24);
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.75f);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);p.setColor(col);
            switch(id){
                case "dash":rect(c,3,3,10,10,2);rect(c,14,3,21,10,2);rect(c,3,14,10,21,2);rect(c,14,14,21,21,2);break;
                case "term":rect(c,2,4,22,20,3);path(c,6,9,9,12,6,15);path(c,13,15,17,15);break;
                case "tools":rect(c,2,7,22,20,3);path(c,8,7,8,4,16,4,16,7);path(c,2,12,22,12);path(c,12,11,12,14);break;
                case "profile":c.drawCircle(12,8,4,p);c.drawArc(4,14,20,25,180,180,false,p);break;
                case "wave":path(c,2,12,6,12,9,4,14,20,17,12,22,12);break;
                case "link":path(c,4,17,4,20);path(c,9,13,9,20);path(c,14,9,14,20);path(c,19,4,19,20);break;
                case "down":path(c,12,4,12,20);path(c,5,13,12,20,19,13);break;
                case "up":path(c,12,4,12,20);path(c,5,11,12,4,19,11);break;
                case "cpu":rect(c,5,5,19,19,3);rect(c,9,9,15,15,1);
                    for(int i=8;i<=16;i+=4){path(c,i,2,i,5);path(c,i,19,i,22);path(c,2,i,5,i);path(c,19,i,22,i);}break;
                case "therm":rect(c,9,2,15,17,3);c.drawCircle(12,17,5,p);dot(c,12,17,2);path(c,12,10,12,16);break;
                case "desktop":rect(c,2,3,22,17,2);path(c,12,17,12,21);path(c,7,21,17,21);break;
                case "target":c.drawCircle(12,12,8,p);dot(c,12,12,2);for(int i=0;i<4;i++){path(c,12,1,12,6);c.rotate(90,12,12);}break;
                case "shield":path(c,12,2,21,6,20,14,17,19,12,22,7,19,4,14,3,6,12,2);path(c,8,12,11,15,16,9);break;
                case "wifi":for(int i=5;i<17;i+=5)c.drawArc(12-i,20-i,12+i,20+i,226,88,false,p);dot(c,12,20,1.6f);break;
                case "lock":rect(c,5,10,19,21,3);c.drawArc(8,3,16,14,180,180,false,p);path(c,8,8,8,10);path(c,16,8,16,10);dot(c,12,15,1.2f);break;
                case "sun":c.drawCircle(12,12,4,p);for(int i=0;i<8;i++){path(c,12,1,12,4);c.rotate(45,12,12);}break;
                case "moon":path(c,19,16,15,19,10,19,6,16,4,11,6,6,10,4,12,4);c.drawArc(9,2,24,17,90,165,false,p);break;
                case "menu":path(c,3,5,21,5);path(c,3,12,21,12);path(c,3,19,21,19);break;
                case "minimize":path(c,5,12,19,12);break;
                case "fullscreen":path(c,3,9,3,3,9,3);path(c,15,3,21,3,21,9);path(c,21,15,21,21,15,21);path(c,9,21,3,21,3,15);break;
                case "exitfullscreen":path(c,3,9,9,9,9,3);path(c,15,3,15,9,21,9);path(c,21,15,15,15,15,21);path(c,9,21,9,15,3,15);break;
                case "search":c.drawCircle(10,10,7,p);path(c,15,15,21,21);break;
                case "folder":path(c,2,5,10,5,13,8,22,8,22,20,2,20,2,5);break;
                case "battery":rect(c,2,6,20,18,3);path(c,22,10,22,14);path(c,6,9,6,15);path(c,10,9,10,15);break;
                case "disk":rect(c,3,3,21,21,3);path(c,3,14,21,14);dot(c,7,17.5f,1);dot(c,11,17.5f,1);break;
                case "hash":path(c,9,3,6,21);path(c,18,3,15,21);path(c,4,9,21,9);path(c,3,15,20,15);break;
                case "key":c.drawCircle(8,9,5,p);path(c,12,12,21,21);path(c,15,15,18,12);path(c,18,18,21,15);break;
                case "layers":path(c,2,8,12,3,22,8,12,13,2,8);path(c,2,12,12,17,22,12);path(c,2,16,12,21,22,16);break;
                case "chev":path(c,9,5,16,12,9,19);break;
                case "plus":path(c,5,12,19,12);path(c,12,5,12,19);break;
                case "close":path(c,6,6,18,18);path(c,6,18,18,6);break;
                case "keyboard":rect(c,2,5,22,19,3);for(int i=6;i<21;i+=4){dot(c,i,9,1);dot(c,i,12,1);}path(c,8,16,16,16);break;
                case "power":c.drawArc(3,3,21,21,-58,296,false,p);path(c,12,1,12,11);break;
                case "send":path(c,6,18,18,6,8,6);path(c,18,6,18,16);break;
                case "warn":path(c,12,3,22,20,2,20,12,3);path(c,12,9,12,13);dot(c,12,16.5f,1);break;
                default:c.drawCircle(12,12,9,p);dot(c,12,8,1.2f);path(c,12,12,12,16);
            }
        }
    }
}
