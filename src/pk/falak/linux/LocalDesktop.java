package pk.falak.linux;
import android.graphics.*;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.io.File;
import java.util.concurrent.*;
import static pk.falak.linux.Frost.*;

/** Optional locally installed Xfce/TigerVNC desktop; all server traffic is loopback-only. */
final class LocalDesktop {
    static final int PAGE=21;
    final Main a;LocalRfb client;TextView state,connect,server;CanvasView screen;
    boolean attached;long lastMotion;int epoch;
    final ThreadPoolExecutor input=new ThreadPoolExecutor(1,1,0,TimeUnit.MILLISECONDS,new ArrayBlockingQueue<Runnable>(128),new ThreadPoolExecutor.DiscardOldestPolicy());
    LocalDesktop(Main a){this.a=a;}
    View show(){
        attached=true;
        LinearLayout c=a.col();a.box(c,5,5);
        LinearLayout head=a.row();a.grow(head,a.txt("Local GUI",19,SNOW,true),WRAP,5);
        a.add(head,a.button("Home",12,ICE,TINT,HAIR,v->a.go(0)),54,36,4,0,0);a.add(c,head);
        LinearLayout card=a.card(10,8,false);state=a.txt("",12,SILVER,false);a.add(card,state);
        LinearLayout buttons=a.row();
        a.grow(buttons,a.button("Install GUI",11,ICE,TINT,HAIR,v->install()),38,0);
        a.grow(buttons,a.button("Password",11,ICE,TINT,HAIR,v->password()),38,4);
        server=a.button("Start server",11,ICE,TINT,HAIR,v->a.shell.desktop());a.grow(buttons,server,38,4);a.add(card,buttons,WRAP,6);
        connect=a.button("Connect viewer",13,INK,ICE,0,v->{if(client!=null&&!client.closed)disconnect();else connect();});a.add(card,connect,40,6);
        a.add(c,card,WRAP,5);
        screen=new CanvasView();a.fill(c,screen,5);
        LinearLayout keys=a.row();
        a.grow(keys,a.button("Type text",11,ICE,TINT,HAIR,v->textInput()),35,0);
        a.grow(keys,a.button("ESC",11,ICE,TINT,HAIR,v->key(0xff1b)),35,3);
        a.grow(keys,a.button("TAB",11,ICE,TINT,HAIR,v->key(0xff09)),35,3);
        a.grow(keys,a.button("Enter",11,ICE,TINT,HAIR,v->key(0xff0d)),35,3);
        a.grow(keys,a.button("⌫",11,ICE,TINT,HAIR,v->key(0xff08)),35,3);a.add(c,keys,WRAP,4);
        state.setText(a.shell.canDesktop()?"Optional Xfce desktop ready for local startup.":"Optional desktop not installed/configured. "+a.shell.desktopIssue());
        server.setText(a.shell.hasDesktop()?"Stop server":"Start server");return c;
    }
    void install(){
        a.sheet("Install optional Xfce GUI?","The package manager will show download and storage requirements. This can require several hundred MB or more and ARM compatibility depends on the official repository. Only the desktop packages are requested; Linux workspace files remain.","Open installer",false,()->a.shell.launch("Optional local GUI","apt-get install --no-install-recommends --no-remove xfce4 tigervnc-standalone-server dbus-x11"));
    }
    void password(){
        File v=new File(a.kit.linux,"usr/bin/vncpasswd"),t=new File(a.kit.linux,"usr/bin/tigervncpasswd");
        if(!v.isFile()&&!t.isFile()){a.note("Install the optional GUI packages first.");return;}
        a.sheet("Local desktop password","Choose a separate 6–8 ASCII character VNC password in the terminal. It will not be sent to the AI or saved by the viewer.","Open password setup",false,()->a.shell.launch("Set local desktop password",v.isFile()?"/usr/bin/vncpasswd":"/usr/bin/tigervncpasswd"));
    }
    void connect(){
        if(!a.shell.canDesktop()){a.note(a.shell.desktopIssue());return;}
        if(!a.shell.hasDesktop()){a.note("Start the local desktop server first.");return;}
        EditText e=a.editorField();e.setHint("VNC password");e.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);e.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(8)});
        a.dialog().setTitle("Connect to localhost:5901").setMessage("Enter the separate VNC password. The connection cannot leave the phone.").setView(e).setPositiveButton("Connect",(d,i)->{char[] p=new char[e.length()];e.getText().getChars(0,e.length(),p,0);e.setText("");start(p);}).setNegativeButton("Cancel",null).show();
    }
    void start(char[] p){
        disconnect();if(p.length==0){a.note("VNC password required.");return;}
        final int generation=++epoch;
        LocalRfb r=new LocalRfb(5901,new LocalRfb.Listener(){
            @Override public void frame(int w,int h,int[] pixels){Bitmap b=Bitmap.createBitmap(pixels,w,h,Bitmap.Config.ARGB_8888);a.h.post(()->{if(attached&&generation==epoch&&client!=null&&!client.closed&&screen!=null){screen.bitmap=b;screen.invalidate();}});}
            @Override public void state(String text){a.h.post(()->{if(attached&&generation==epoch&&state!=null){state.setText(text);if(connect!=null)connect.setText(text.equals("Local desktop connected")?"Disconnect viewer":"Connect viewer");}});}
        });
        client=r;state.setText("Connecting to local desktop…");connect.setText("Cancel connection");
        new Thread(()->r.run(p),"local-desktop-viewer").start();
    }
    void disconnect(){epoch++;if(client!=null){client.close();client=null;}input.getQueue().clear();if(connect!=null)connect.setText("Connect viewer");if(screen!=null){screen.bitmap=null;screen.invalidate();}}
    void detach(){attached=false;disconnect();screen=null;connect=server=state=null;}
    void dispose(){detach();input.shutdownNow();}
    void key(int symbol){LocalRfb r=client;if(r==null||!r.connected){a.note("Connect the local viewer first.");return;}input.execute(()->r.key(symbol));}
    void textInput(){
        LocalRfb r=client;if(r==null||!r.connected){a.note("Connect the local viewer first.");return;}
        EditText e=a.editorField();e.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(256)});
        a.dialog().setTitle("Type into local desktop").setView(e).setPositiveButton("Type",(d,i)->{
            String s=e.getText().toString();e.setText("");
            input.execute(()->s.codePoints().forEach(cp->r.key(cp<256?cp:0x01000000|cp)));
        }).setNegativeButton("Cancel",null).show();
    }
    final class CanvasView extends View {
        Bitmap bitmap;final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);final RectF dest=new RectF();
        CanvasView(){super(a);setContentDescription("Local graphical Linux desktop");}
        @Override protected void onDraw(Canvas c){
            c.drawColor(a.skin().field);
            if(bitmap==null){paint.setColor(a.skin().muted);paint.setTextSize(a.sp(13));paint.setTextAlign(Paint.Align.CENTER);c.drawText("Connect the optional local desktop viewer",getWidth()/2f,getHeight()/2f,paint);return;}
            float scale=Math.min(getWidth()/(float)bitmap.getWidth(),getHeight()/(float)bitmap.getHeight());
            float w=bitmap.getWidth()*scale,h=bitmap.getHeight()*scale;dest.set((getWidth()-w)/2,(getHeight()-h)/2,(getWidth()+w)/2,(getHeight()+h)/2);c.drawBitmap(bitmap,null,dest,paint);
        }
        @Override public boolean onTouchEvent(android.view.MotionEvent event){
            LocalRfb r=client;if(r==null||!r.connected||bitmap==null||dest.width()<=0)return false;
            int act=event.getActionMasked();if(act!=MotionEvent.ACTION_DOWN&&act!=MotionEvent.ACTION_MOVE&&act!=MotionEvent.ACTION_UP&&act!=MotionEvent.ACTION_CANCEL)return false;
            if(act==MotionEvent.ACTION_DOWN&&!dest.contains(event.getX(),event.getY()))return false;
            long now=android.os.SystemClock.elapsedRealtime();if(act==MotionEvent.ACTION_MOVE&&now-lastMotion<35)return true;lastMotion=now;
            int x=(int)((event.getX()-dest.left)*bitmap.getWidth()/dest.width()),y=(int)((event.getY()-dest.top)*bitmap.getHeight()/dest.height());
            boolean down=act==MotionEvent.ACTION_DOWN||act==MotionEvent.ACTION_MOVE;
            input.execute(()->r.pointer(x,y,down));return true;
        }
    }
}
