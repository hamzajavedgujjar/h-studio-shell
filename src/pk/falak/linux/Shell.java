package pk.falak.linux;
import android.app.AlertDialog;
import android.content.*;
import android.graphics.Typeface;
import android.util.Log;
import android.view.*;
import android.widget.*;
import java.io.File;
import java.util.ArrayList;
import com.termux.view.*;
import com.termux.terminal.*;
import static pk.falak.linux.Frost.*;

final class Shell implements TerminalViewClient, TerminalSessionClient {
    static final int LIMIT=7;
    static final class Slot{
        String name;TerminalSession process;boolean desktop;
        Slot(String n,TerminalSession s){name=n;process=s;}
    }
    final Main a;
    final ArrayList<Slot> slots=new ArrayList<>();
    final SharedPreferences prefs;
    TerminalSession session;
    TerminalView tv;TextView ctrlKey,altKey,status;
    FrameLayout fullscreenDot;Image fullscreenGlyph;
    int font,serial=1,themeMode;boolean ctrl,alt,embedded;
    static final String[] THEME_NAMES={"Night / Dark","Day / Light"};
    static final int[][] PALETTES={
      {0xfff2f8ff,0xff101c2b,0xff00f0ff,0xff92b8fe,0xff00d7d7,0xffff657c,0xff9cdd6b,0xffe9d47f},
      {0xff192333,0xfffafbfc,0xff1167a8,0xff2657b0,0xff087c87,0xffb42338,0xff276c31,0xff93671a}
    };
    LinearLayout themeBody,themeHead,themeKeys;FrameLayout themeBlock;Image themeMenu,themeToggle;
    int[] palette(){
        int[] p=PALETTES[themeMode];int i=IconStyle.index(a);if(i==0)return p;
        int[] copy=p.clone();AppSkin skin=AppSkin.of(i,light());copy[0]=skin.text;copy[1]=skin.field;copy[2]=skin.accent;return copy;
    }
    boolean light(){return themeMode==Appearance.DAY;}
    int panel(){return IconStyle.index(a)!=0?a.skin().panel:light()?0xffe8edf3:0xff152536;}
    int edge(){return IconStyle.index(a)!=0?a.skin().edge:light()?0xffd2dae5:0x353b5a70;}
    int keyBg(){return IconStyle.index(a)!=0?a.skin().surface:light()?0xffedf1f6:0xff1a2a3b;}
    void setTheme(int mode){themeMode=Appearance.normalize(mode);DesktopStyle.persist(a,themeMode);applyTheme();a.refreshAppearance();if(a.tab==SplitWorkspace.PAGE)a.go(SplitWorkspace.PAGE);}
    void applyPalette(TerminalEmulator em){
        if(em!=null)applyPaletteColors(em.mColors.mCurrentColors);
    }
    void applyPaletteColors(int[] c){
        int[] p=palette();
        c[256]=p[0];c[257]=p[1];c[258]=p[2];c[4]=c[12]=p[3];c[6]=c[14]=p[4];c[1]=c[9]=p[5];c[2]=c[10]=p[6];c[3]=c[11]=p[7];
        c[7]=c[15]=p[0];c[0]=light()?0xff18212f:0xff101010;c[8]=light()?0xff586877:0xff9ea8b3;
    }
    void applyTheme(){
        applyPaletteColors(TerminalColors.COLOR_SCHEME.mDefaultColors);
        int[] p=palette();
        if(themeBody!=null){themeBody.setBackgroundColor(p[1]);themeHead.setBackground(a.bg(panel(),9,edge()));themeBlock.setBackground(a.bg(p[1],8,edge()));themeMenu.col=p[0];themeMenu.invalidate();themeToggle.id=Appearance.icon(themeMode);themeToggle.col=p[0];themeToggle.setContentDescription(Appearance.name(themeMode)+". Tap to switch to "+Appearance.name(Appearance.next(themeMode)));themeToggle.invalidate();
            for(int i=0;i<themeKeys.getChildCount();i++){TextView key=(TextView)themeKeys.getChildAt(i);key.setTextColor(p[0]);key.setBackground(a.bg(keyBg(),9,edge()));}
            if(status!=null)status.setTextColor(a.uiText(ROSE));keyStyle(ctrlKey,ctrl);keyStyle(altKey,alt);
        }
        for(Slot slot:slots)applyPalette(slot.process.getEmulator());
        if(tv!=null){tv.setBackgroundColor(p[1]);tv.invalidate();}
    }
    Shell(Main a){
        this.a=a;prefs=a.getSharedPreferences("terminal",Context.MODE_PRIVATE);
        font=prefs.getInt("font",Math.min(14,Math.max(11,(a.width()-36)/26)));
        themeMode=DesktopStyle.index(a);
        applyPaletteColors(TerminalColors.COLOR_SCHEME.mDefaultColors);
    }
    String preferred(){return "sh".equals(prefs.getString("shell","bash"))?"sh":"bash";}
    void selector(){
        String[] labels={"Bash   /bin/bash","POSIX sh   /bin/sh"};
        a.dialog().setTitle("Shell Selector").setSingleChoiceItems(labels,preferred().equals("sh")?1:0,
        (d,i)->{
            prefs.edit().putString("shell",i==0?"bash":"sh").apply();d.dismiss();a.refreshData();
            a.note("New sessions will open with "+preferred()+".");
        }).setNegativeButton("Cancel",null).show();
    }
    boolean live(){return session!=null&&session.isRunning();}
    int count(){int n=0;for(Slot v:slots)if(v.process.isRunning())n++;return n;}
    boolean any(){return count()>0;}
    Slot selected(){for(Slot s:slots)if(s.process==session)return s;return null;}
    void select(int index){
        if(slots.isEmpty())create(null,null,false);
        else session=slots.get(Math.min(Math.max(0,index),slots.size()-1)).process;
    }
    boolean create(String title,String command,boolean desktop){
        if(slots.size()>=LIMIT){
            for(int j=slots.size()-1;j>=0&&slots.size()>=LIMIT;j--)if(!slots.get(j).process.isRunning())slots.remove(j);
            if(slots.size()>=LIMIT){a.note("Close a session first.");return false;}
        }
        RuntimeKit k=a.kit;k.syncDns();
        boolean sh=preferred().equals("sh");
        String name=title==null?fmt("%s_%02d",preferred(),serial++):title;
        String[] interactive=sh?new String[]{"/bin/sh","-i"}:new String[]{"/bin/bash","--noprofile","--rcfile","/etc/falak.bashrc","-i"};
        // Catalog supplies static commands only. Never append a search term, pasted input or intent.
        String[] cmd=command==null?interactive:new String[]{"/bin/sh","-c",
            desktop?command:command+"\nprintf '\n'\nexec "+(sh?"/bin/sh -i":"/bin/bash --noprofile --rcfile /etc/falak.bashrc -i")};
        session=new TerminalSession(k.guest.toString(),k.base.toString(),k.args(cmd),k.environment(),3000,this);
        Slot slot=new Slot(name,session);slot.desktop=desktop;slots.add(slot);return true;
    }
    void startInBackground(){
        if(!create(null,null,false))return;
        session.updateSize(72,24,8,16);a.refreshData();
    }
    void fresh(){if(create(null,null,false))a.showShell();}
    void launch(String title,String command){
        if(!any()&&slots.isEmpty())startInBackground();
        if(create(title,command,false))a.showShell();
    }
    void hide(){
        if(tv!=null){tv.clearFocus();tv=null;}
        status=ctrlKey=altKey=null;fullscreenDot=null;fullscreenGlyph=null;themeBody=themeHead=themeKeys=null;themeBlock=null;themeMenu=themeToggle=null;ctrl=alt=false;
    }
    void stop(){
        hide();for(Slot s:slots)if(s.process.isRunning()&&s.process.getPid()>0)s.process.finishIfRunning();
        slots.clear();session=null;serial=1;
    }
    void close(Slot s){
        if(s==null)return;
        if(s.process.getPid()>0)s.process.finishIfRunning();slots.remove(s);
        if(session==s.process)session=slots.isEmpty()?null:slots.get(slots.size()-1).process;
        if(a.inShell||a.tab==SplitWorkspace.PAGE)a.go(slots.isEmpty()?0:a.tab);else if(a.tab==LocalDesktop.PAGE)a.go(LocalDesktop.PAGE);else a.refreshData();
    }
    boolean hasDesktop(){for(Slot v:slots)if(v.desktop&&v.process.isRunning())return true;return false;}
    String desktopIssue(){
        File home=a.kit.linux;
        if(!new File(home,"usr/bin/tigervncserver").isFile()||!new File(home,"usr/bin/startxfce4").isFile())
            return "The minimal edition does not include TigerVNC or Xfce. This switch is for a preconfigured local desktop only.";
        if(!new File(home,"root/.config/tigervnc/passwd").isFile()&&!new File(home,"root/.vnc/passwd").isFile())
            return "A preconfigured local TigerVNC password file is required.";
        return "";
    }
    boolean canDesktop(){return desktopIssue().isEmpty();}
    void desktop(){
        for(Slot s:slots)if(s.desktop&&s.process.isRunning()){
            a.sheet("Stop local desktop?","Unsaved desktop work may be lost.","Stop",true,()->close(s));return;
        }
        if(!canDesktop()){a.info("VNC / KeX Desktop",desktopIssue());return;}
        a.sheet("Local desktop","Open the configured desktop only on this device with a local VNC viewer. Display :1, port 5901.","Start",false,()->{
            String pwd=new File(a.kit.linux,"root/.config/tigervnc/passwd").isFile()?"/root/.config/tigervnc/passwd":"/root/.vnc/passwd";
            if(create("desktop","exec /usr/bin/tigervncserver :1 -fg -localhost yes -geometry 1024x768 -depth 24 -SecurityTypes VncAuth -PasswordFile "+pwd+" -xstartup /usr/bin/startxfce4",true))a.showShell();
        });
    }
    View show(){return show(false);}
    View show(boolean split){
        embedded=split;
        if(selected()==null)select(0);
        // The terminal is its own workspace: no global title, no duplicate
        // heading, no separate minimize row, and only one shortcut strip.
        LinearLayout body=a.col();themeBody=body;body.setBackgroundColor(palette()[1]);
        body.setPadding(a.dp(5),a.dp(3),a.dp(5),a.dp(3));
        LinearLayout head=a.row();themeHead=head;
        head.setBackground(a.bg(panel(),9,edge()));
        Image menu=a.ico("menu",palette()[0],11);themeMenu=menu;menu.setContentDescription("Open navigation menu");
        a.tap(menu,v->{if(embedded)menu();else a.openMenu(v);});a.add(head,menu,embedded?29:38,embedded?32:40,0,0,0);
        themeToggle=a.ico(Appearance.icon(themeMode),palette()[0],11);a.tap(themeToggle,v->setTheme(Appearance.next(themeMode)));a.add(head,themeToggle,embedded?29:38,embedded?32:40,0,0,0);
        View spacer=new View(a);a.grow(head,spacer,1,0);
        status=a.mono("",10,ROSE);status.setVisibility(View.GONE);a.add(head,status,WRAP,WRAP,4,0,0);
        a.add(head,windowDot("minimize","Zoom out",0xffff6b81,v->size(font-1)),42,40,0,0,0);
        a.add(head,windowDot("plus","Zoom in",0xffffcb6b,v->size(font+1)),42,40,0,0,0);
        fullscreenDot=windowDot("fullscreen",embedded?"Open full terminal":"Fullscreen",0xff58d9a0,v->{if(embedded)a.go(1);else a.toggleTerminalFullscreen();});
        fullscreenGlyph=(Image)fullscreenDot.getChildAt(0);
        a.add(head,fullscreenDot,42,40,0,0,0);
        updateFullscreenDot();a.add(body,head);
        FrameLayout block=new FrameLayout(a);themeBlock=block;
        block.setBackground(a.bg(palette()[1],8,edge()));block.setPadding(a.dp(5),a.dp(4),a.dp(4),a.dp(4));
        tv=new TerminalView(a,null);tv.setTerminalViewClient(this);tv.setTextSize(a.sp(font));tv.setTypeface(Typeface.MONOSPACE);
        tv.setFocusable(true);tv.setFocusableInTouchMode(true);tv.attachSession(session);
        tv.setContentDescription("Linux terminal");block.addView(tv,new FrameLayout.LayoutParams(MATCH,MATCH));a.fill(body,block,3);
        LinearLayout keys=a.row();themeKeys=keys;
        keys(keys,new String[]{"ESC","TAB","CTRL","ALT","^C"},new String[]{"\033","\t","","","\003"});
        a.add(body,keys,32,3);applyTheme();
        body.addOnLayoutChangeListener((v,l,t,r,b,pl,pt,pr,pb)->{
            keys.setVisibility(b-t<a.dp(130)?View.GONE:View.VISIBLE);
        });
        return body;
    }
    FrameLayout windowDot(String symbol,String label,int color,View.OnClickListener action){
        FrameLayout hit=new FrameLayout(a);Image glyph=a.ico(symbol,INK,4);
        glyph.setBackground(a.bg(color,30,0));glyph.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        FrameLayout.LayoutParams p=new FrameLayout.LayoutParams(a.dp(22),a.dp(22),Gravity.CENTER);
        hit.addView(glyph,p);hit.setContentDescription(label);a.tap(hit,action);return hit;
    }
    void updateFullscreenDot(){
        if(fullscreenDot==null||fullscreenGlyph==null)return;
        fullscreenDot.setContentDescription(embedded?"Open full terminal":a.terminalFullscreen?"Exit fullscreen":"Fullscreen");
        fullscreenGlyph.id=a.terminalFullscreen?"exitfullscreen":"fullscreen";fullscreenGlyph.invalidate();
    }
    void keys(LinearLayout line,String[] names,String[] codes){
        for(int i=0;i<names.length;i++){
            final String name=names[i],seq=codes[i];
            TextView k=a.button(name,11,palette()[0],keyBg(),edge(),v->{
                if(!live()){restart();return;}
                if(name.equals("CTRL")){setCtrl(!ctrl);return;}
                if(name.equals("ALT")){setAlt(!alt);return;}
                String code=alt?"\033"+seq:seq;
                setCtrl(false);setAlt(false);session.write(code);if(tv!=null)tv.requestFocus();
            });
            k.setPadding(0,0,0,0);if(name.equals("CTRL"))ctrlKey=k;if(name.equals("ALT"))altKey=k;
            a.add(line,k,0,MATCH,i==0?0:3,0,1);
        }
    }
    void setCtrl(boolean v){ctrl=v;keyStyle(ctrlKey,v);}
    void setAlt(boolean v){alt=v;keyStyle(altKey,v);}
    void keyStyle(TextView v,boolean on){
        if(v==null)return;v.setTextColor(on?(light()?0xffffffff:INK):palette()[0]);v.setBackground(a.bg(on?palette()[2]:keyBg(),9,edge()));
    }
    void restart(){Slot s=selected();if(s!=null&&!live())slots.remove(s);fresh();}
    void askClose(Slot slot){
        if(slot==null)return;
        a.sheet("Close "+slot.name+"?","Unsaved work in this session may be lost.","Close",true,()->close(slot));
    }
    void switchSession(){
        if(slots.isEmpty()){a.note("No sessions are open.");return;}
        String[] names=new String[slots.size()];int chosen=0;
        for(int i=0;i<slots.size();i++){Slot slot=slots.get(i);names[i]=slot.name+(slot.process.isRunning()?"":" · Ended");if(slot.process==session)chosen=i;}
        a.dialog().setTitle("Switch terminal session").setSingleChoiceItems(names,chosen,(d,i)->{
            if(i>=0&&i<slots.size()){session=slots.get(i).process;d.dismiss();a.showShell();}
        }).setNegativeButton("Cancel",null).show();
    }
    void menu(){
        String[] list={"Open keyboard","Paste from clipboard","Increase text size","Decrease text size","Shell help","Close session","New session","Switch session","Minimize terminal",a.terminalFullscreen?"Exit fullscreen":"Fullscreen","Extra keys"};
        a.dialog().setTitle("Terminal").setItems(list,(d,i)->{
            if(i==0&&tv!=null)tv.postDelayed(()->{if(tv!=null)a.keyboard(tv,true);},150);
            if(i==1&&live())paste();if(i==2||i==3)size(font+(i==2?1:-1));
            if(i==4)a.info("Terminal","Tap to open the keyboard; long-press to copy. Use the main menu’s Terminal options to switch, resize, start or close sessions. CTRL and ALT modify the next key. ESC, TAB and Ctrl+C are in the compact shortcut row. Other keys are available in Terminal options.\n\npwd    Current folder\nls -la    Files\npython3    Python\nnano note.txt    Write a note\nexit    Close shell");
            if(i==5)askClose(selected());if(i==6)fresh();if(i==7)switchSession();if(i==8)a.minimizeTerminal();if(i==9){if(embedded)a.go(1);else a.toggleTerminalFullscreen();}if(i==10)extraKeys();
        }).show();
    }
    void extraKeys(){
        String[] labels={"Left","Up","Down","Right","Pipe |","Clear screen"};
        String[] sequences={"\033[D","\033[A","\033[B","\033[C","|","\014"};
        a.dialog().setTitle("Extra keys").setItems(labels,(d,i)->{
            if(!live())return;
            String code=sequences[i];
            if(i<4&&(alt||ctrl))code="\033[1;"+(1+(alt?2:0)+(ctrl?4:0))+code.substring(2);
            else if(alt)code="\033"+code;
            setCtrl(false);setAlt(false);session.write(code);if(tv!=null)tv.requestFocus();
        }).show();
    }
    void paste(){
        ClipboardManager cm=(ClipboardManager)a.getSystemService(Context.CLIPBOARD_SERVICE);ClipData clip=cm.getPrimaryClip();
        if(clip==null||clip.getItemCount()==0||clip.getItemAt(0).getText()==null){a.note("Clipboard is empty.");return;}
        String s=clip.getItemAt(0).getText().toString();if(s.length()>4096){a.note("Text is too long.");return;}
        TerminalSession target=session;
        a.sheet("Paste this text?",s,"Paste",false,()->{if(session==target&&live()&&session.getEmulator()!=null)session.getEmulator().paste(s);});
    }
    void size(int s){font=Math.max(9,Math.min(s,26));prefs.edit().putInt("font",font).apply();if(tv!=null)tv.setTextSize(a.sp(font));}
    public void onTextChanged(TerminalSession s){if(s==session&&tv!=null)tv.onScreenUpdated();}
    public void onTitleChanged(TerminalSession s){}
    public void onSessionFinished(TerminalSession s){
        if(s==session&&(a.inShell||a.tab==SplitWorkspace.PAGE)&&tv!=null){if(status!=null){status.setText("Ended");status.setTextColor(ROSE);status.setVisibility(View.VISIBLE);}a.keyboard(tv,false);}
        a.refreshData();
    }
    public void onCopyTextToClipboard(TerminalSession s,String t){
        if(s==session&&(a.inShell||a.tab==SplitWorkspace.PAGE)&&t!=null)((ClipboardManager)a.getSystemService(Context.CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Terminal",t));
    }
    public void onPasteTextFromClipboard(TerminalSession s){if(s==session&&(a.inShell||a.tab==SplitWorkspace.PAGE))paste();}
    public void onBell(TerminalSession s){}
    public void onColorsChanged(TerminalSession s){if(s==session&&tv!=null)tv.invalidate();}
    public void onTerminalCursorStateChange(boolean s){}
    public Integer getTerminalCursorStyle(){return 0;}
    public float onScale(float scale){if(scale>1.12f||scale<.89f){size(font+(scale>1?1:-1));return 1;}return scale;}
    public void onSingleTapUp(MotionEvent e){if(live()&&tv!=null)a.keyboard(tv,true);else restart();}
    public boolean shouldBackButtonBeMappedToEscape(){return false;}
    public boolean shouldEnforceCharBasedInput(){return true;}
    public boolean shouldUseCtrlSpaceWorkaround(){return false;}
    public boolean isTerminalViewSelected(){return a.inShell||a.tab==SplitWorkspace.PAGE;}
    public void copyModeChanged(boolean mode){}
    public boolean onKeyDown(int k,KeyEvent e,TerminalSession s){if(!live()&&k==KeyEvent.KEYCODE_ENTER){restart();return true;}return false;}
    public boolean onKeyUp(int k,KeyEvent e){return false;}
    public boolean onLongPress(MotionEvent e){return false;}
    public boolean readControlKey(){boolean was=ctrl;if(was)setCtrl(false);return was;}
    public boolean readAltKey(){boolean was=alt;if(was)setAlt(false);return was;}
    public boolean readShiftKey(){return false;}
    public boolean readFnKey(){return false;}
    public boolean onCodePoint(int codePoint,boolean control,TerminalSession s){return false;}
    public void onEmulatorSet(){if(tv!=null){applyPalette(tv.mEmulator);tv.setBackgroundColor(palette()[1]);tv.invalidate();}}
    public void logError(String tag,String msg){Log.e("KaliLinux",msg);}
    public void logWarn(String tag,String msg){Log.w("KaliLinux",msg);}
    public void logInfo(String tag,String msg){}
    public void logDebug(String tag,String msg){}
    public void logVerbose(String tag,String msg){}
    public void logStackTraceWithMessage(String tag,String msg,Exception e){Log.e("KaliLinux",msg,e);}
    public void logStackTrace(String tag,Exception e){Log.e("KaliLinux","Terminal",e);}
}
