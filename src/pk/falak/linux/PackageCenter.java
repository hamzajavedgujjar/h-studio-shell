package pk.falak.linux;

import android.app.AlertDialog;
import android.graphics.Typeface;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static pk.falak.linux.Frost.*;

/** Native package inventory and visible, user-authorized APT operations.
 * Fixed development utilities only; free text is search, never shell input. */
final class PackageCenter {
    private static final String[] UTILITIES={"nano","git","curl","wget","jq","make","tree","zip","unzip","htop","python3"};
    final Main a; LinearLayout results;TextView summary,jobStatus,jobOutput;EditText search;
    List<PackageInventory.Entry> inventory=new ArrayList<>();int visible=40;boolean busy,loaded;
    String query="",state="No package operation running.",output="";
    PackageCenter(Main a){this.a=a;}
    void detach(){results=null;summary=jobStatus=jobOutput=null;search=null;}
    View show(){
        LinearLayout p=a.col();a.box(p,a.pad(),12);a.add(p,a.title("Applications","LINUX PACKAGES & WORKSPACE"));
        LinearLayout tiles=a.row();a.grow(tiles,a.button("Files",13,ICE,TINT,HAIR,v->a.go(7)),43,0);a.grow(tiles,a.button("Text Editor",13,ICE,TINT,HAIR,v->a.go(9)),43,5);a.grow(tiles,a.button("Settings",13,ICE,TINT,HAIR,v->a.go(3)),43,5);a.add(p,tiles,WRAP,12);
        LinearLayout job=a.card(12,12,true);a.add(job,a.txt("Package manager",16,SNOW,true));
        jobStatus=a.txt(state,12,SILVER,false);a.add(job,jobStatus,WRAP,5);
        LinearLayout actions=a.row();
        a.grow(actions,a.button("Refresh",13,ICE,TINT,HAIR,v->run("Refresh signed lists",null)),41,0);
        a.grow(actions,a.button("Install utility",13,INK,ICE,0,v->choose()),41,6);
        a.add(job,actions,WRAP,8);
        a.add(job,a.button("Diagnose installation",13,ICE,TINT,HAIR,v->diagnose()),42,6);
        jobOutput=a.mono(output,11,SILVER);jobOutput.setTypeface(Typeface.MONOSPACE);jobOutput.setMaxLines(7);jobOutput.setEllipsize(android.text.TextUtils.TruncateAt.START);a.add(job,jobOutput,WRAP,6);
        a.add(job,a.button("View full recent output",12,SILVER,TINT,HAIR,v->a.info("Package operation",output.isEmpty()?"No output yet.":output)),36,4);
        a.add(p,job,WRAP,10);
        search=a.editorField();search.setSingleLine();search.setTextColor(a.uiText(SNOW));search.setHintTextColor(a.uiText(MUTED));search.setHint("Search installed packages");search.setText(query);a.add(p,search,44,10);
        search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int c,int d){}public void onTextChanged(CharSequence s,int a,int b,int c){query=s.toString();visible=40;render();}public void afterTextChanged(Editable e){}});
        summary=a.cap("CHECKING INSTALLED PACKAGES",ICE);a.add(p,summary,WRAP,8);
        results=a.col();a.add(p,results,WRAP,4);
        render();load();return a.scrolling(p);
    }
    void load(){
        new Thread(()->{
            try{List<PackageInventory.Entry> list=PackageInventory.read(a.kit.linux);a.h.post(()->{if(a.isDestroyed())return;inventory=list;loaded=true;render();});}
            catch(IOException e){a.h.post(()->{if(summary!=null)summary.setText("Package database unavailable.");});}
        },"package-inventory").start();
    }
    void render(){
        if(results==null)return;
        results.removeAllViews();if(!loaded){summary.setText("READING INSTALLED PACKAGES…");return;}
        String term=query.trim().toLowerCase(Locale.ROOT);int count=0;
        for(PackageInventory.Entry e:inventory){
            if(!(e.name+" "+e.description).toLowerCase(Locale.ROOT).contains(term))continue;
            if(count<visible){LinearLayout card=a.card(11,9,false);a.add(card,a.one(a.txt(e.name,15,SNOW,true)));a.add(card,a.one(a.txt(e.version+" · "+e.arch,11,ICE,false)),WRAP,3);a.add(card,a.one(a.txt(e.description,12,SILVER,false)),WRAP,3);
                a.tap(card,v->a.info(e.name,"Installed version: "+e.version+"\nArchitecture: "+e.arch+"\n\n"+e.description+"\n\nPackage inventory records installed software. Some packages are libraries or command-line utilities, not graphical apps."));a.add(results,card,WRAP,5);}
            count++;
        }
        summary.setText(count+" MATCHES / "+inventory.size()+" INSTALLED");
        if(count==0)a.add(results,a.txt("No matching installed packages.",13,MUTED,false));
        if(count>visible)a.add(results,a.button("Show more",13,ICE,TINT,HAIR,v->{visible+=40;render();}),42,8);
    }
    void choose(){
        if(busy){a.note("A package operation is already running.");return;}
        a.dialog().setTitle("Install development utility").setItems(UTILITIES,(d,i)->{
            final String name=UTILITIES[i];
            a.sheet("Install "+name+"?","This downloads the package and dependencies from Kali's signed repository. Keep the app open until installation finishes.","Install",false,()->run("Install "+name,name));
        }).setNegativeButton("Cancel",null).show();
    }
    void offlineOptions(){
        if(busy){a.note("A package operation is already running.");return;}
        try{
            OfflinePack.Info p=OfflinePack.info(a);
            a.sheet("Install offline tools?",OfflinePack.TARGETS.length+" development, system and defensive utilities. The APK contains "+a.fmt("%.1f MB",p.bytes/1000000.0)+" of verified packages for "+a.kit.archLabel()+". Installation works without internet. At least "+a.fmt("%.0f MB",p.required/1000000.0)+" free space is required. Existing files stay in place; required package dependencies may update. No package removal or downgrade is requested.","Install offline",false,()->installOffline(p));
        }catch(IOException e){a.note("Offline pack unavailable in this build.");}
    }
    void installOffline(OfflinePack.Info meta){
        if(busy){a.note("A package operation is already running.");return;}
        if(a.kit.space()<meta.required){a.note("Not enough internal storage for this pack.");return;}
        busy=true;state="Preparing verified offline tools…";output="";updateJob();
        new Thread(()->{
            StringBuilder log=new StringBuilder();int exit=-1;File dir=null;
            try{
                RuntimeKit k=a.kit;
                dir=File.createTempFile("offline-pack-",".stage",k.base);
                if(!dir.delete()||!dir.mkdir())throw new IOException("Cannot prepare private offline workspace.");
                OfflinePack.prepare(k,meta,dir);
                // Only this package process gets the local repository bind; normal terminal
                // sessions and the user's normal APT sources and lists are unchanged.
                File mount=new File(k.linux,"mnt/hamza-offline-pack");
                if(!mount.getCanonicalPath().equals(new File(k.linux.getCanonicalFile(),"mnt/hamza-offline-pack").getAbsolutePath()))
                    throw new IOException("Offline mount is not a safe directory.");
                if(!mount.isDirectory()&&!mount.mkdirs())throw new IOException("Cannot create local mount point.");
                log.append("APK pack and all package checksums verified. No online source is enabled.\nChecking offline dependencies and package safety…\n");
                exit=execOffline(k,dir,log,OfflinePack.apt(dir,true));
                if(exit==0){log.append("\nInstalling verified local package files…\n");exit=execOffline(k,dir,log,OfflinePack.apt(dir,false));}
            }catch(Exception e){log.append("\n").append(e.getMessage()==null?"Offline installation failed.":e.getMessage());}
            finally{if(dir!=null&&dir.exists())try{RuntimeKit.removeTemporary(dir);}catch(Exception e){log.append("\nTemporary pack cleanup incomplete.");}}
            final int code=exit; final String result=log.toString();
            a.h.post(()->{if(a.isDestroyed())return;busy=false;state=code==0?"Offline tools installed.":"Offline pack failed ("+code+"). See output.";output=result;updateJob();load();});
        },"offline-apt").start();
    }
    int execOffline(RuntimeKit k,File repo,StringBuilder log,String... cmd)throws Exception{
        return execArgs(k,log,k.argsWithOffline(repo,cmd));
    }
    void updateJob(){if(jobStatus!=null)jobStatus.setText(state);if(jobOutput!=null)jobOutput.setText(output);}
    void diagnose(){
        if(busy){a.note("A package operation is already running.");return;}
        busy=true;state="Diagnosing package installation…";output="";updateJob();
        new Thread(()->{
            StringBuilder log=new StringBuilder();int exit=-1;
            try{
                RuntimeKit k=a.kit;k.syncDns();
                exec(k,log,"/bin/sh","-c","printf 'Architecture: '; dpkg --print-architecture; printf '\\nStorage:\\n'; df -h /root; printf '\\nDNS:\\n'; getent hosts kali.download; printf '\\nPackage audit:\\n'; dpkg --audit");
                log.append("\nSigned repository refresh:\n");
                exit=exec(k,log,"/usr/bin/apt-get","-o","APT::Update::Error-Mode=any","-o","Acquire::http::Timeout=25","-o","Acquire::https::Timeout=25","update");
            }catch(Exception e){log.append("\n").append(e.getMessage()==null?"Diagnostic failed.":e.getMessage());}
            final int code=exit;final String result=log.toString();
            a.h.post(()->{if(a.isDestroyed())return;busy=false;state=code==0?"Repository refresh succeeded.":"Repository refresh failed ("+code+")";output=result;updateJob();});
        },"apt-diagnostics").start();
    }
    void run(String label,String pkg){
        if(busy){a.note("A package operation is already running.");return;}
        if(pkg!=null&&!Arrays.asList(UTILITIES).contains(pkg)){a.note("Unsupported package selection.");return;}
        busy=true;state=label+" · running";output="";updateJob();
        new Thread(()->{
            StringBuilder log=new StringBuilder();int exit=-1;
            try{
                RuntimeKit kit=a.kit;kit.syncDns();
                // Direct argv to the guest; no user-provided command strings.
                exit=exec(kit,log,"/usr/bin/apt-get","-o","APT::Update::Error-Mode=any","update");
                if(exit==0&&pkg!=null)exit=exec(kit,log,"/usr/bin/env","DEBIAN_FRONTEND=noninteractive","/usr/bin/apt-get","--no-install-recommends","-y","install",pkg);
            }catch(Exception e){log.append("\n").append(e.getMessage()==null?"Package operation failed.":e.getMessage());}
            final int status=exit;final String text=log.toString();
            a.h.post(()->{if(a.isDestroyed())return;busy=false;state=status==0?label+" · completed":label+" · failed ("+status+")";output=text;updateJob();if(status==0||pkg!=null)load();});
        },"native-apt").start();
    }
    int exec(RuntimeKit kit,StringBuilder log,String... argv)throws Exception{
        return execArgs(kit,log,kit.args(argv));
    }
    int execArgs(RuntimeKit kit,StringBuilder log,String... args)throws Exception{
        ProcessBuilder pb=new ProcessBuilder(args);pb.directory(kit.base);pb.redirectErrorStream(true);pb.environment().clear();
        for(String e:kit.environment()){int k=e.indexOf('=');pb.environment().put(e.substring(0,k),e.substring(k+1));}
        Process process=pb.start();process.getOutputStream().close();
        try(BufferedReader in=new BufferedReader(new InputStreamReader(process.getInputStream(),StandardCharsets.UTF_8))){
            String line;long next=0;
            while((line=in.readLine())!=null){
                if(line.length()>4096)line=line.substring(0,4096);log.append(line).append('\n');
                if(log.length()>16000)log.delete(0,log.length()-16000);
                long now=android.os.SystemClock.elapsedRealtime();if(now>next){next=now+250;String s=log.toString();a.h.post(()->{if(!a.isDestroyed()){output=s;updateJob();}});}
            }
        }
        return process.waitFor();
    }
}
