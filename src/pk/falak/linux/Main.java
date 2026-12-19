package pk.falak.linux;
import android.app.*;
import android.content.*;
import android.content.res.*;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.util.Log;

/** Single activity. The Linux filesystem, terminal sessions and page lifetimes are independent. */
public final class Main extends Frost {
    AppSecurity security; PublicWelcome welcome; boolean initialized,resumed; RuntimeKit kit; Shell shell; Telemetry data; KaliAgent agent; UpdateChecker updater; TextView updateBanner;
    Dashboard dashboard; DesktopHome desktopHome; Profile profile; Catalog catalog; FileWorkspace files; PackageCenter packages; VpnPage vpn; WifiDiagnostics wifiDiagnostics;
    AdvancedFiles advancedFiles; DeveloperSuite developerSuite; NetworkWorkbench networkWorkbench; SystemWorkbench systemWorkbench; LocalAudit localAudit; ProductivityDesk productivityDesk; LocalDesktop localDesktop; OfflineAssistant offlineAssistant; LocalServices localServices;
    LinearLayout container; FrameLayout stage; LauncherMenu launcher; Sky sky;
    int tab=-1; boolean inShell, terminalFullscreen;
    final Handler h=new Handler();
    private static volatile int state;
    private static volatile String problem;
    TextView action,caption; ProgressBar progress;
    final String[] names={"Dashboard","Terminal","Tools","Settings","System controls","AI Agent","Software update","Files","Applications","Text Editor","System Monitor","Linux Commands","VPN","Wi-Fi Diagnostics","Projects & Files","Developer Suite","Network Workbench","System Workbench","Local Security Lab","Productivity Desk","Split Workspace","Local GUI","Offline AI","Local Services"};
    @Override protected void attachBaseContext(Context base){
        Configuration english=new Configuration(base.getResources().getConfiguration());
        english.setLocales(new LocaleList(java.util.Locale.ENGLISH));
        super.attachBaseContext(base.createConfigurationContext(english));
    }
    public void onCreate(Bundle saved){
        super.onCreate(saved);security=new AppSecurity(this);
        welcome=new PublicWelcome(this);
        welcome.show();
    }
    void openWorkspace(){
        if(initialized||welcome==null||!welcome.completed()||isFinishing()||isDestroyed())return;
        initialized=true;
        kit=new RuntimeKit(this);
        shell=new Shell(this);data=new Telemetry(this);catalog=new Catalog(this);agent=new KaliAgent(this);updater=new UpdateChecker(this);files=new FileWorkspace(this);packages=new PackageCenter(this);launcher=new LauncherMenu(this);vpn=new VpnPage(this);wifiDiagnostics=new WifiDiagnostics(this);advancedFiles=new AdvancedFiles(this);developerSuite=new DeveloperSuite(this);networkWorkbench=new NetworkWorkbench(this);systemWorkbench=new SystemWorkbench(this);localAudit=new LocalAudit(this);productivityDesk=new ProductivityDesk(this);localDesktop=new LocalDesktop(this);offlineAssistant=new OfflineAssistant(this);localServices=new LocalServices(this);
        FrameLayout parent=new FrameLayout(this);
        sky=new Sky(this);parent.addView(sky,MATCH,MATCH);
        container=col();parent.addView(container,MATCH,MATCH);setContentView(parent);security.attach(parent);refreshAppearance();
        if(state==0&&problem==null&&kit.ready())go(0);else setup();
        if(resumed)resumeAuthorized();else updater.check(false);
    }
    @Override public void onConfigurationChanged(Configuration cfg){
        super.onConfigurationChanged(cfg);
        if(!initialized)return;if(tab<0)setup();else go(tab);
    }
    void about(){
        info("H Studio Shell","Version "+updater.installedVersion()+"\n\nAn unofficial Kali NetHunter Minimal environment running inside the app using PRoot. Superuser applies only inside the Linux guest; your phone is not rooted.\n\nNo online account is required. Your display name stays on this device. After the first Linux download, the terminal works offline. AI Agent contacts the hosted assistant only when you send a message. Uninstalling or clearing app data removes its private Linux files.\n\nTerminal libraries • Termux\nLinux • Kali NetHunter 2026.3\nTool icons • Kali Menu (GPL-3.0+), original SVGs and licensing bundled.");
    }
    void setup(){
        tab=-1;updateBanner=null;container.removeAllViews();LinearLayout l=col();
        l.setGravity(Gravity.CENTER_VERTICAL);l.setPadding(dp(pad()+3),dp(18),dp(pad()+3),dp(20));
        LinearLayout top=row();grow(top,cap("H STUDIO SHELL",ICE),WRAP,0);
        add(top,control("info","About H Studio Shell",v->about()),40,40,0,0,0);add(l,top);
        int height=Math.min(240,Math.max(152,(int)(getResources().getConfiguration().screenHeightDp*.31f)));
        LinearLayout hero=row();hero.setGravity(Gravity.CENTER);
        add(hero,dragon(35),height,height,0,0,0);add(l,hero,WRAP,16);
        TextView h1=txt("H Studio Shell",34,SNOW,true);h1.setGravity(Gravity.CENTER);add(l,h1,WRAP,15);
        TextView tag=cap("LINUX WORKSPACE",ICE);tag.setGravity(Gravity.CENTER);add(l,tag,WRAP,7);
        LinearLayout c=card(17,16,true);
        LinearLayout lead=heading("Linux setup","layers");add(lead,pill(fmt("%.1f GB free",kit.space()/1e9),ICE,TINT),WRAP,WRAP,2,0,0);add(c,lead);
        caption=txt("",14,SILVER,false);caption.setLineSpacing(dp(3),1);add(c,caption,WRAP,10);
        progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);progress.setProgressTintList(ColorStateList.valueOf(skin().accent));
        progress.setProgressBackgroundTintList(ColorStateList.valueOf(0x55a0b7c8));add(c,progress,8,11);
        action=button("",16,INK,ICE,0,v->{if(state==0)install();});add(c,action,51,14);
        add(l,c,WRAP,24);
        TextView help=button("AI Agent · Setup help",14,ICE,TINT,HAIR,v->{if(state==0)go(5);});add(l,help,46,8);
        TextView updates=button("Check for updates",13,ICE,TINT,HAIR,v->{if(state==0)go(6);});add(l,updates,44,6);
        TextView about=button("Setup information",13,SILVER,0,0,v->about());add(l,about,44,7);
        fill(container,scrolling(l),0);h.removeCallbacks(renderSetup);renderSetup.run();
    }
    final Runnable renderSetup=new Runnable(){
        public void run(){
            if(tab>=0||isDestroyed()||isFinishing())return;
            boolean busy=state!=0;
            progress.setVisibility(busy?View.VISIBLE:View.GONE);action.setEnabled(!busy);
            caption.setTextColor(uiText(problem==null?SILVER:ROSE));
            if(busy){
                int pct=state==2?99:kit.extracting?Math.min(98,RuntimeKit.count()*98/kit.records):0;
                progress.setIndeterminate(state!=2&&!kit.extracting);
                progress.setProgress(pct);caption.setText(state==2?"Checking terminal…":kit.extracting?"Extracting Linux files. Keep the app open.":kit.preparingImage?"Preparing verified Linux files. Keep the app open.":fmt("Downloading Linux · %.1f MB received",kit.downloadedBytes/1e6));
                action.setText(kit.extracting?"Setting up · "+pct+"%":kit.preparingImage?"Preparing Linux…":"Downloading Linux…");h.postDelayed(this,500);
            }else if(problem!=null){
                caption.setText(problem+"\n\nRetrying downloads separate Linux files that are not checked by F-Droid.");action.setText("Try again");
            }else if(kit.ready()){
                go(0);
            }else{
                caption.setText("The terminal needs a one-time Linux download (up to 300 MB). These Linux files come directly from Kali and are not checked by F-Droid. You can leave setup without downloading. Keep at least 1.5 GB free. After setup, the terminal works offline.");
                action.setText("Download Linux");
            }
        }
    };
    void install(){
        final RuntimeKit k=kit;state=1;problem=null;h.removeCallbacks(renderSetup);renderSetup.run();
        new Thread(()->{
            try{if(!k.ready())k.prepare();else k.check();state=2;Log.i("KaliLinux","Guest check passed");}
            catch(Exception e){Log.e("KaliLinux","Setup",e);problem=e.getMessage()==null?"Setup stopped.":e.getMessage();}
            finally{state=0;}
        },"linux-setup").start();
    }
    LinearLayout title(String name,String label){
        LinearLayout r=row();LinearLayout tx=col();add(tx,txt(name,24,SNOW,true));add(tx,cap(label,ICE),WRAP,4);
        grow(r,tx,WRAP,0);return r;
    }
    void go(int page){
        if(isDestroyed()||!initialized)return;
        if(!kit.ready()&&page!=5&&page!=6){if(tab==5||tab==6){agent.detach();updater.detach();setup();}return;}
        if(getCurrentFocus()!=null)keyboard(getCurrentFocus(),false);
        if(shell.tv!=null)shell.hide();
        dashboard=null;desktopHome=null;profile=null;catalog.detach();agent.detach();updater.detach();packages.detach();vpn.detach();wifiDiagnostics.detach();advancedFiles.detach();developerSuite.detach();networkWorkbench.detach();systemWorkbench.detach();localAudit.detach();productivityDesk.detach();localDesktop.detach();offlineAssistant.detach();localServices.detach();updateBanner=null;
        boolean enteringTerminal=page==1&&tab!=1;
        tab=page;inShell=page==1;
        if(enteringTerminal)terminalFullscreen=true;
        if(!inShell)terminalFullscreen=false;
        refreshAppearance();container.removeAllViews();
        if(!inShell)navigation();
        stage=new FrameLayout(this);
        fill(container,stage,0);
        View body;
        switch(page){
            case 1: body=shell.show();break;
            case 2: body=catalog.show();break;
            case 3: profile=new Profile(this);body=profile.show();break;
            case 4: dashboard=new Dashboard(this);body=dashboard.controls();break;
            case 5: body=agent.show();break;
            case 6: body=updater.show();break;
            case 7: body=files.filePage();break;
            case 8: body=packages.show();break;
            case 9: body=files.editorPage();break;
            case 10: dashboard=new Dashboard(this);body=dashboard.show();break;
            case 11: body=new CommandGuide(this).show();break;
            case 12: body=vpn.show();break;
            case 13: body=wifiDiagnostics.show();break;
            case 14: body=advancedFiles.show();break;
            case 15: body=developerSuite.show();break;
            case 16: body=networkWorkbench.show();break;
            case 17: body=systemWorkbench.show();break;
            case 18: body=localAudit.show();break;
            case 19: body=productivityDesk.show();break;
            case 20: body=new SplitWorkspace(this).show();break;
            case 21: body=localDesktop.show();break;
            case 22: body=offlineAssistant.show();break;
            case 23: body=localServices.show();break;
            default: desktopHome=new DesktopHome(this);body=desktopHome.show();
        }
        stage.addView(body,MATCH,MATCH);
        if(inShell&&shell.tv!=null)shell.tv.requestFocus();
        refreshData();
    }
    void navigation(){
        // Compact desktop-style panel with working applications, home, and clock.
        DesktopStyle p=DesktopStyle.current(this);
        LinearLayout outer=row();box(outer,6,3);
        outer.setBackground(bg(p.panel,0,p.edge));
        // Applications is the single entry into this menu; terminal retains its own navigation icon.
        TextView apps=button("Applications",11,p.text,p.surface,p.edge,v->openMenu(v));
        apps.setContentDescription("Open applications");
        add(outer,apps,WRAP,34,0,0,0);
        if(tab!=0){
            Image home=panelControl("desktop","Show workspace",p,v->go(0));
            add(outer,home,32,32,4,0,0);
        }
        TextView title=one(txt(tab==0?"H Studio Shell":names[tab],12,p.text,true));grow(outer,title,WRAP,7);
        if(!shell.slots.isEmpty()&&tab!=0){
            Image resume=panelControl("term","Restore terminal",p,v->showShell());add(outer,resume,32,32,3,0,0);
        }
        TextClock clock=new TextClock(this);clock.setFormat12Hour("h:mm a");clock.setFormat24Hour("HH:mm");
        clock.setTextColor(p.muted);clock.setTextSize(11);clock.setGravity(Gravity.CENTER);clock.setContentDescription("Local time");
        add(outer,clock,WRAP,32,4,0,0);
        add(container,outer,WRAP,0);
        if(tab!=6){updateBanner=button("Update available · Tap to install",13,INK,ICE,0,v->go(6));add(container,updateBanner,44,3);updateNotice();}
    }
    Image panelControl(String glyph,String label,DesktopStyle p,View.OnClickListener click){
        Image icon=skinIndex()!=0?IconStyle.image(this,glyph,32,true):ico(glyph,p.accent,9);icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);icon.setContentDescription(label);if(skinIndex()==0)icon.setBackground(bg(p.surface,8,p.edge));tap(icon,click);return icon;
    }
    void updateNotice(){if(updateBanner!=null&&updater!=null)updateBanner.setVisibility(updater.hasUpdate()?View.VISIBLE:View.GONE);
    }
    void openMenu(View anchor){launcher.show();}
    void refreshAppearance(){if(sky!=null)sky.setAppearance(lightUi(),IconStyle.index(this),DesktopHome.WALLPAPERS[DesktopHome.selected(this)]);applyFullscreen();}
    void applyFullscreen(){
        getWindow().setStatusBarColor(skin().base);
        getWindow().setNavigationBarColor(skin().base);
        if(terminalFullscreen){
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        }else{
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
            getWindow().getDecorView().setSystemUiVisibility(lightUi()?(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|(Build.VERSION.SDK_INT>=26?View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR:0)):0);
        }
    }
    void toggleTerminalFullscreen(){if(!inShell)return;terminalFullscreen=!terminalFullscreen;applyFullscreen();shell.updateFullscreenDot();}
    void minimizeTerminal(){terminalFullscreen=false;go(0);}
    void refreshData(){
        if(isDestroyed())return;
        if(dashboard!=null)dashboard.update();
        if(desktopHome!=null)desktopHome.update();
        if(profile!=null)profile.update();
    }
    void showShell(){go(1);}
    void confirmStop(boolean panic){
        if(!shell.any()&&shell.slots.isEmpty()){note("No terminal session is open.");return;}
        sheet(panic?"Panic Purge":"Stop the Linux workspace?",
              "Open sessions will close. Unsaved work and screen scrollback will be lost. Linux files and saved shell history will remain.",
              panic?"Purge sessions":"Stop",true,()->{shell.stop();go(0);});
    }
    @Override public void onBackPressed(){
        if(!initialized){finish();return;}
        if(state!=0){note("Please wait for setup to finish.");return;}
        if(tab==2&&catalog.resetSearch())return;
        if(terminalFullscreen){toggleTerminalFullscreen();return;}
        if(tab>0){if(!kit.ready()){agent.detach();updater.detach();setup();}else go(0);return;}
        if(shell.any()){moveTaskToBack(true);return;}super.onBackPressed();
    }
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] grants){super.onRequestPermissionsResult(request,permissions,grants);if(wifiDiagnostics!=null)wifiDiagnostics.permissionResult(request,grants);if(request==714&&tab==17)go(17);}
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(security!=null&&security.result(request,result))return;if(vpn!=null&&vpn.result(request,result,data))return;if(advancedFiles!=null&&advancedFiles.result(request,result,data))return;if(localAudit!=null&&localAudit.result(request,result,data))return;if(productivityDesk!=null&&productivityDesk.result(request,result,data))return;if(offlineAssistant!=null&&offlineAssistant.result(request,result,data))return;if(agent!=null)agent.result(request,result,data);if(updater!=null)updater.result(request,result);}
    @Override protected void onResume(){super.onResume();resumed=true;if(initialized)resumeAuthorized();}
    private void resumeAuthorized(){if(security!=null)security.resume();if(vpn!=null)vpn.resume();if(wifiDiagnostics!=null)wifiDiagnostics.resume();if(kit!=null&&kit.ready())kit.syncDns();if(data!=null)data.resume();if(updater!=null)updater.check(false);}
    @Override protected void onPause(){resumed=false;if(initialized&&security!=null)security.pause();if(vpn!=null)vpn.pause();if(wifiDiagnostics!=null)wifiDiagnostics.pause();if(data!=null)data.pause();super.onPause();}
    @Override protected void onDestroy(){if(welcome!=null)welcome.dispose();if(security!=null)security.dispose();if(launcher!=null)launcher.close();if(vpn!=null)vpn.detach();if(wifiDiagnostics!=null)wifiDiagnostics.detach();if(advancedFiles!=null)advancedFiles.detach();if(developerSuite!=null)developerSuite.detach();if(networkWorkbench!=null)networkWorkbench.detach();if(systemWorkbench!=null)systemWorkbench.dispose();if(localAudit!=null)localAudit.detach();if(productivityDesk!=null)productivityDesk.detach();if(localDesktop!=null)localDesktop.dispose();if(offlineAssistant!=null)offlineAssistant.detach();if(localServices!=null)localServices.dispose();h.removeCallbacksAndMessages(null);if(data!=null)data.shut();if(shell!=null)shell.stop();if(agent!=null)agent.detach();if(updater!=null)updater.detach();super.onDestroy();}
}
