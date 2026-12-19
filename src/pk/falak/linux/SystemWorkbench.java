package pk.falak.linux;

import android.app.NotificationManager;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothManager;
import android.content.Intent;
import android.content.Context;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.View;
import android.widget.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static pk.falak.linux.Frost.*;

/** A bounded, app-local, read-only diagnostic workbench. No arbitrary shell text or PID actions. */
final class SystemWorkbench {
    private final Main a;
    private TextView stateView, logView;
    private LinearLayout processRows;
    private EditText packageField;
    private int processGeneration;
    private boolean processLoading;
    private volatile Job current;
    private final ArrayDeque<String> history=new ArrayDeque<>();
    private String lastLog="";
    private final class Job{
        final String label;
        final StringBuilder log=new StringBuilder();
        volatile java.lang.Process process;
        volatile boolean cancelled, done;
        volatile String stage="Queued";
        Job(String name){label=name;}
    }
    private interface Work {void run(Job j)throws Exception;}
    SystemWorkbench(Main a){this.a=a;}
    void detach(){stateView=logView=null;processRows=null;packageField=null;processGeneration++;processLoading=false;}
    void dispose(){cancel();detach();}
    View show(){
        LinearLayout p=a.col();a.box(p,a.pad(),12);
        a.add(p,a.title("System workspace","KALI HEALTH & DIAGNOSTICS"));
        LinearLayout health=section("Runtime & storage");
        a.add(health,a.txt(health(),13,SILVER,false),WRAP,5);
        a.add(health,a.button("Check guest runtime",13,ICE,TINT,HAIR,v->start("Runtime check",j->runtime(j))),42,9);
        a.add(p,health,WRAP,10);
        LinearLayout procs=section("Active app processes");
        a.add(procs,a.txt("Only this app's UID and its terminal sessions are shown. No unrelated process access or arbitrary PID termination.",12,MUTED,false),WRAP,4);
        processRows=a.col();a.add(procs,processRows,WRAP,5);
        a.add(procs,a.button("Refresh process list",13,ICE,TINT,HAIR,v->refreshProcesses()),42,8);
        a.add(p,procs,WRAP,10);refreshProcesses();
        LinearLayout pkg=section("Package details & repair check");
        a.add(pkg,a.txt("Read installed database and cached APT metadata. No downloads, installation, removal or repair is executed here.",12,MUTED,false),WRAP,4);
        packageField=a.editorField();packageField.setSingleLine();packageField.setHint("Package name");a.add(pkg,packageField,45,8);
        a.add(pkg,a.button("Inspect package",13,ICE,TINT,HAIR,v->{String n=packageField.getText().toString().trim();if(!SystemWorkbenchRules.packageName(n)){a.note("Enter a valid package name.");return;}start("Inspect "+n,j->inspect(j,n));}),42,7);
        a.add(pkg,a.button("Check consistency / simulate repair",13,ICE,TINT,HAIR,v->start("Package consistency",j->audit(j))),42,6);
        a.add(p,pkg,WRAP,10);
        LinearLayout perms=section("Android access");
        a.add(perms,a.txt(permissionSummary(),13,SILVER,false),WRAP,5);
        a.add(perms,a.button("Check Bluetooth adapter status",13,ICE,TINT,HAIR,v->{if(Build.VERSION.SDK_INT>=31&&a.checkSelfPermission("android.permission.BLUETOOTH_CONNECT")!=PackageManager.PERMISSION_GRANTED)a.requestPermissions(new String[]{"android.permission.BLUETOOTH_CONNECT"},714);else a.info("Bluetooth status",bluetooth());}),42,6);
        a.add(perms,a.button("Open Android app settings",13,ICE,TINT,HAIR,v->settings(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)),42,8);
        a.add(perms,a.button("Open notification settings",13,ICE,TINT,HAIR,v->settingsNotifications()),42,6);
        a.add(p,perms,WRAP,10);
        LinearLayout task=section("Diagnostic task queue");
        stateView=a.txt("Idle",13,SNOW,true);a.add(task,stateView,WRAP,5);
        logView=a.mono("",11,SILVER);logView.setMaxLines(8);logView.setEllipsize(android.text.TextUtils.TruncateAt.START);a.add(task,logView,WRAP,8);
        a.add(task,a.button("Cancel active diagnostic",13,ROSE,TINT,HAIR,v->cancel()),42,7);
        a.add(task,a.button("View full recent output",13,ICE,TINT,HAIR,v->a.info("Diagnostic output",liveLog().isEmpty()?"No output yet.":liveLog())),42,6);
        a.add(task,a.button("Task history",13,ICE,TINT,HAIR,v->a.info("Session task history",history.isEmpty()?"No completed diagnostics.":android.text.TextUtils.join("\n",history))),42,6);
        a.add(p,task,WRAP,10);update();
        return a.scrolling(p);
    }
    private LinearLayout section(String name){LinearLayout c=a.card(12,12,true);a.add(c,a.txt(name,16,SNOW,true));return c;}
    private String health(){
        StatFs disk=new StatFs(a.kit.base.getPath());
        android.app.ActivityManager.MemoryInfo mem=new android.app.ActivityManager.MemoryInfo();
        ((android.app.ActivityManager)a.getSystemService(Context.ACTIVITY_SERVICE)).getMemoryInfo(mem);
        return "Linux guest: "+(a.kit.ready()?"Present":"Not prepared")+"\nArchitecture: "+a.kit.archLabel()+"\nPrivate volume: "+mb(disk.getAvailableBytes())+" MB free / "+mb(disk.getTotalBytes())+" MB\nDevice memory available: "+mb(mem.availMem)+" MB\nGuest launcher: "+(a.kit.guest.canExecute()?"Available":"Unavailable")+"\nGuest loader: "+(a.kit.loader.canExecute()?"Available":"Unavailable")+"\nRoot scope: Android app sandbox / PRoot guest only";
    }
    private String mb(long b){return String.format(Locale.ROOT,"%,d",b/1000000L);}
    private String permissionSummary(){
        StringBuilder b=new StringBuilder();
        String[] permissions={"android.permission.INTERNET","android.permission.ACCESS_NETWORK_STATE","android.permission.ACCESS_WIFI_STATE","android.permission.ACCESS_FINE_LOCATION","android.permission.ACCESS_COARSE_LOCATION","android.permission.REQUEST_INSTALL_PACKAGES"};
        for(String p:permissions)b.append(p.substring(p.lastIndexOf('.')+1)).append(": ").append(a.checkSelfPermission(p)==PackageManager.PERMISSION_GRANTED?"Granted":"Not granted").append('\n');
        if(Build.VERSION.SDK_INT>=26)b.append("Install from this source: ").append(a.getPackageManager().canRequestPackageInstalls()?"Allowed":"Not allowed").append('\n');
        NotificationManager nm=(NotificationManager)a.getSystemService(Context.NOTIFICATION_SERVICE);
        b.append("Notifications: ").append(nm!=null&&nm.areNotificationsEnabled()?"Allowed":"Disabled / unavailable").append("\nBluetooth: ").append(bluetooth()).append("\nBluetooth scanning and pairing are not requested.");
        return b.toString();
    }
    private String bluetooth(){
        if(!a.getPackageManager().hasSystemFeature(PackageManager.FEATURE_BLUETOOTH))return "Not supported by this device";
        String permission=Build.VERSION.SDK_INT>=31?"android.permission.BLUETOOTH_CONNECT":"android.permission.BLUETOOTH";
        if(a.checkSelfPermission(permission)!=PackageManager.PERMISSION_GRANTED)return "Hardware present; adapter state unavailable without permission";
        try{BluetoothManager manager=(BluetoothManager)a.getSystemService(Context.BLUETOOTH_SERVICE);
            BluetoothAdapter adapter=manager==null?null:manager.getAdapter();
            return adapter==null?"No adapter":adapter.isEnabled()?"Enabled":"Disabled";
        }catch(SecurityException e){return "Adapter state restricted by Android";}
    }
    private void settings(String action){
        try{a.startActivity(new Intent(action,Uri.parse("package:"+a.getPackageName())));}catch(Exception e){a.note("Settings screen unavailable.");}
    }
    private void settingsNotifications(){
        if(Build.VERSION.SDK_INT>=26)try{a.startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,a.getPackageName()));return;}catch(Exception ignored){}
        settings(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
    }
    private void refreshProcesses(){
        if(processRows==null)return;
        if(processLoading){a.note("Process list is refreshing.");return;}
        final int generation=++processGeneration;processLoading=true;processRows.removeAllViews();
        a.add(processRows,a.txt("App PID "+android.os.Process.myPid()+" · UID "+android.os.Process.myUid(),12,SILVER,false),WRAP,4);
        if(a.shell!=null)for(Shell.Slot slot:a.shell.slots)a.add(processRows,a.txt(slot.name+" · "+(slot.process.isRunning()?"Running":"Stopped"),12,SILVER,false),WRAP,3);
        Job j=current;if(j!=null&&!j.done)a.add(processRows,a.txt("Diagnostic: "+j.label+" · "+j.stage,12,SILVER,false),WRAP,3);
        final LinearLayout target=processRows;
        new Thread(()->{
            ArrayList<String> found=new ArrayList<>();
            File[] dirs=new File("/proc").listFiles();int examined=0;
            if(dirs!=null)for(File dir:dirs){
                if(found.size()>=20||examined>=1500)break;if(!dir.getName().matches("[0-9]+"))continue;
                examined++;String name=null;boolean own=false;
                try(BufferedReader r=new BufferedReader(new FileReader(new File(dir,"status")))){
                    String line;for(int n=0;n<50&&(line=r.readLine())!=null;n++){
                        if(line.startsWith("Name:"))name=line.substring(5).trim();
                        if(line.startsWith("Uid:")){String[] ids=line.substring(4).trim().split("\\s+");own=ids.length>0&&ids[0].equals(Integer.toString(android.os.Process.myUid()));break;}
                    }
                }catch(IOException|SecurityException ignored){}
                if(own&&name!=null&&!dir.getName().equals(Integer.toString(android.os.Process.myPid())))found.add("PID "+dir.getName()+" · "+name);
            }
            a.h.post(()->{
                if(processGeneration!=generation)return;
                processLoading=false;
                if(a.isDestroyed()||processRows!=target)return;
                if(found.isEmpty())a.add(target,a.txt("No additional same-UID processes visible to Android.",11,MUTED,false),WRAP,3);
                else for(String line:found)a.add(target,a.txt(line,12,SILVER,false),WRAP,3);
            });
        },"system-process-list").start();
    }
    private String liveLog(){Job j=current;if(j!=null)synchronized(j.log){return j.log.toString();}return lastLog;}
    private void update(){
        Job j=current;if(stateView!=null)stateView.setText(j==null?(history.isEmpty()?"Idle":history.peekFirst()):j.label+" · "+j.stage);
        if(logView!=null)logView.setText(liveLog());
    }
    private void post(){a.h.post(()->{if(!a.isDestroyed())update();});}
    private void stage(Job j,String s){j.stage=s;post();}
    private void append(Job j,String s){synchronized(j.log){SystemWorkbenchRules.append(j.log,s);} }
    private void start(String label,Work work){
        if(current!=null){a.note("A diagnostic is already running.");return;}
        if(!a.kit.ready()){a.note("Prepare the Linux runtime first.");return;}
        Job j=new Job(label);current=j;update();
        new Thread(()->{
            String result="Completed";
            try{work.run(j);}catch(Exception e){result=j.cancelled?"Cancelled":"Failed";append(j,"\n"+(e.getMessage()==null?"Diagnostic failed.":e.getMessage())+"\n");}
            if(j.cancelled)result="Cancelled";
            j.done=true;String finalResult=result;
            a.h.post(()->{if(a.isDestroyed())return;lastLog=liveLog();current=null;history.addFirst(j.label+" · "+finalResult);while(history.size()>12)history.removeLast();update();});
        },"system-diagnostic").start();
    }
    private void cancel(){Job j=current;if(j==null||j.done)return;j.cancelled=true;j.stage="Cancelling";java.lang.Process p=j.process;if(p!=null)p.destroy();update();}
    private void runtime(Job j)throws Exception{
        stage(j,"1/3: runtime architecture");run(j,"/usr/bin/dpkg","--print-architecture");
        stage(j,"2/3: guest storage");run(j,"/bin/df","-h","/root");
        stage(j,"3/3: guest environment");run(j,"/usr/bin/uname","-srm");
    }
    private void inspect(Job j,String n)throws Exception{
        stage(j,"1/3: inventory");boolean installed=false;
        for(PackageInventory.Entry e:PackageInventory.read(a.kit.linux))if(e.name.equals(n)||n.equals(e.name+":"+e.arch)){append(j,"Installed: "+e.name+" "+e.version+" · "+e.arch+"\n"+e.description+"\n");installed=true;break;}
        if(!installed)append(j,"Not recorded as installed.\n");
        stage(j,"2/3: candidate version");run(j,"/usr/bin/apt-cache","policy",n);
        stage(j,"3/3: metadata & dependencies");run(j,"/usr/bin/apt-cache","show","--no-all-versions",n);
    }
    private void audit(Job j)throws Exception{
        stage(j,"1/3: dpkg audit");run(j,"/usr/bin/dpkg","--audit");
        stage(j,"2/3: APT consistency");
        int check=exec(j,"/usr/bin/apt-get","-s","check");
        if(check!=0)append(j,"APT reports an issue; checking whether a simulated repair is available.\n");
        stage(j,"3/3: simulate repair (no removal)");run(j,"/usr/bin/apt-get","-s","--no-remove","--fix-broken","install");
        append(j,"\nSimulation only. No packages changed.\n");
    }
    private void run(Job j,String... argv)throws Exception{
        int exit=exec(j,argv);if(exit!=0)throw new IOException("Command returned "+exit+".");
    }
    private int exec(Job j,String... argv)throws Exception{
        if(j.cancelled)throw new IOException("Cancelled.");
        append(j,"\n$ "+android.text.TextUtils.join(" ",argv)+"\n");
        RuntimeKit k=a.kit;
        ProcessBuilder pb=new ProcessBuilder(k.args(argv));pb.directory(k.base);pb.redirectErrorStream(true);pb.environment().clear();
        for(String e:k.environment()){int pos=e.indexOf('=');pb.environment().put(e.substring(0,pos),e.substring(pos+1));}
        java.lang.Process p=pb.start();j.process=p;p.getOutputStream().close();
        Thread reader=new Thread(()->{try(InputStream in=p.getInputStream()){
            byte[] b=new byte[2048];int n;while((n=in.read(b))!=-1){if(n>0)append(j,new String(b,0,n,StandardCharsets.UTF_8));}
        }catch(IOException ignored){}},"system-log-reader");reader.setDaemon(true);reader.start();
        long deadline=SystemClock.elapsedRealtime()+45000;
        try{
            int exit;
            while(true){
                try{exit=p.exitValue();break;}catch(IllegalThreadStateException ignored){}
                if(j.cancelled)throw new IOException("Cancelled.");
                if(SystemClock.elapsedRealtime()>deadline)throw new IOException("Diagnostic timed out.");
                post();Thread.sleep(250);
            }
            reader.join(1500);
            append(j,"\nExit status: "+exit+"\n");
            return exit;
        }finally{p.destroy();j.process=null;}
    }
}
