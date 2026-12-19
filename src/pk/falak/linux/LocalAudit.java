package pk.falak.linux;

import android.app.Activity;
import android.app.KeyguardManager;
import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.view.View;
import android.widget.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import static pk.falak.linux.Frost.*;

final class LocalAudit {
    static final int PICK=830, EXPORT=831;
    final Main a;
    volatile Thread worker;
    volatile Process process;
    volatile Closeable activeInput;
    boolean attached;
    TextView status,details,scanStatus; EditText expected,notes;
    LocalAuditData.Result latest;
    Uri selected;
    String selectedName="",scanReport="",pendingReport;
    int pendingFormat;
    LocalAudit(Main a){this.a=a;}
    View show(){
        attached=true;
        LinearLayout c=a.col();a.box(c,a.pad(),16);a.add(c,a.title("Local Security Lab","READ-ONLY · OFFLINE ANALYSIS"));
        LinearLayout panel=a.card(14,13,true);
        a.add(panel,a.heading("File analysis","search"));
        a.add(panel,a.txt("Select one local file. SHA-256, SHA-512, file signature, entropy and classic PCAP header summary. Up to 64 MiB. No packet payload inspection.",13,SILVER,false),WRAP,8);
        a.add(panel,a.button("Select local file",14,INK,ICE,0,v->pick()),46,10);
        status=a.txt("No file selected.",13,SILVER,false);a.add(panel,status,WRAP,11);
        details=a.mono("",12,SNOW);details.setTextIsSelectable(true);a.add(panel,details,WRAP,9);
        expected=a.editorField();expected.setHint("Expected SHA-256 or SHA-512");expected.setSingleLine(true);a.add(panel,expected,48,9);
        a.add(panel,a.button("Verify expected digest",13,ICE,TINT,HAIR,v->{if(latest==null)a.note("Select and analyze a file first.");else a.note(latest.compare(expected.getText().toString()));}),43,7);
        a.add(panel,a.button("Reveal first 16 bytes (hex)",13,ICE,TINT,HAIR,v->{if(latest==null)a.note("Select a file first.");else new android.app.AlertDialog.Builder(a).setTitle("File header (hex)").setMessage(latest.header).setPositiveButton("Close",null).show();}),43,7);
        a.add(c,panel,WRAP,13);
        LinearLayout av=a.card(14,13,false);a.add(av,a.heading("ClamAV antivirus","shield"));a.add(av,a.txt("Optional single-file scan with your installed Kali ClamAV and local signatures. No installation, signature download, quarantine or deletion. Temporary copy is removed after scan.",13,SILVER,false),WRAP,7);
        scanStatus=a.txt(scanReport.isEmpty()?"Not scanned.":scanReport,13,SILVER,false);a.add(av,scanStatus,WRAP,8);
        a.add(av,a.button("Scan selected file",14,ICE,TINT,HAIR,v->scan()),44,8);a.add(c,av,WRAP,12);
        LinearLayout checks=a.card(14,13,false);a.add(checks,a.heading("Security checklist","shield"));a.add(checks,a.txt(checklist(),13,SNOW,false),WRAP,9);a.add(c,checks,WRAP,12);
        LinearLayout report=a.card(14,13,false);a.add(report,a.heading("Local notes & report","file"));
        a.add(report,a.txt("Notes stay in private app storage. Export is an explicit local document choice and excludes the raw file header.",12,SILVER,false),WRAP,7);
        notes=a.editorField();notes.setHint("Analysis notes (max 4,000 characters)");notes.setSingleLine(false);notes.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(4000)});notes.setText(a.getSharedPreferences("local_audit",0).getString("notes",""));notes.setMinLines(3);a.add(report,notes,WRAP,8);
        a.add(report,a.button("Save notes locally",13,ICE,TINT,HAIR,v->{a.getSharedPreferences("local_audit",0).edit().putString("notes",notes.getText().toString()).apply();a.note("Notes saved locally.");}),42,8);
        a.add(report,a.button("Export report (PDF / HTML / Text)",14,INK,ICE,0,v->a.dialog().setTitle("Export audit report").setItems(new String[]{"PDF","HTML","Text"},(d,i)->export(i)).setNegativeButton("Cancel",null).show()),44,8);a.add(c,report,WRAP,12);render();return a.scrolling(c);
    }
    String checklist(){
        KeyguardManager km=(KeyguardManager)a.getSystemService(Context.KEYGUARD_SERVICE);
        return  "Package signature: managed by Android\nDevice screen lock: "+(km!=null&&km.isDeviceSecure()?"Configured":"Not detected")+"\nKali workspace: "+(a.kit!=null&&a.kit.ready()?"Present":"Not available")+"\nAndroid security patch: "+android.os.Build.VERSION.SECURITY_PATCH+"\nReview app permissions and updates in Settings. A guest-root prompt does not prove Android root. These checks do not prove the device is secure.";
    }
    void render(){if(!attached||status==null)return;status.setText(latest==null?(worker!=null?"Processing selected file…":"No completed file analysis."):selectedName);details.setText(latest==null?"":latest.report());}
    void detach(){attached=false;status=details=scanStatus=null;expected=notes=null;if(worker!=null)worker.interrupt();Process p=process;if(p!=null)p.destroy();Closeable in=activeInput;if(in!=null){Thread closer=new Thread(()->{try{in.close();}catch(IOException ignored){}});closer.setDaemon(true);closer.start();}}
    void pick(){if(worker!=null){a.note("Please wait for the current task.");return;}try{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");i.addCategory(Intent.CATEGORY_OPENABLE);i.putExtra(Intent.EXTRA_LOCAL_ONLY,true);i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);a.startActivityForResult(i,PICK);}catch(Exception e){a.note("Local file picker unavailable.");}}
    boolean result(int request,int result,Intent data){
        if(request!=PICK&&request!=EXPORT)return false;
        if(result!=Activity.RESULT_OK||data==null||data.getData()==null){if(request==EXPORT)pendingReport=null;return true;}
        if(request==PICK){selected=data.getData();latest=null;scanReport="";analyze(selected);}
        else {String s=pendingReport;int kind=pendingFormat;pendingReport=null;Uri u=data.getData();if(s!=null)new Thread(()->{
          boolean ok=false;try(OutputStream out=a.getContentResolver().openOutputStream(u,"w")){if(out==null)throw new IOException();if(kind==0)ProductivityDesk.writePdf(s,out);else if(kind==1)out.write(("<!doctype html><meta charset=\"UTF-8\"><title>Kali Local Security Lab</title><style>body{font:15px system-ui;margin:2rem}pre{white-space:pre-wrap;overflow-wrap:anywhere}</style><h1>Local Security Lab</h1><pre>"+android.text.TextUtils.htmlEncode(s)+"</pre>").getBytes(StandardCharsets.UTF_8));else out.write(s.getBytes(StandardCharsets.UTF_8));ok=true;}catch(Exception ignored){}final boolean success=ok;a.h.post(()->{if(!a.isDestroyed())a.note(success?"Report exported.":"Report could not be exported.");});
        },"local-report-export").start();}
        return true;
    }
    String name(Uri u)throws IOException {
        try(Cursor c=a.getContentResolver().query(u,new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE},null,null,null)){
            if(c!=null&&c.moveToFirst()){if(!c.isNull(1)&&c.getLong(1)>LocalAuditData.LIMIT)throw new IOException("File exceeds 64 MiB limit.");String n=c.getString(0);if(n!=null)return n.replaceAll("[\\p{Cntrl}]","?").substring(0,Math.min(n.length(),160));}
        }return "Selected document";
    }
    void analyze(Uri u){if(worker!=null)return;if(status!=null)status.setText("Reading file locally…");if(details!=null)details.setText("");
        launch(()->{String n=name(u);try(InputStream in=a.getContentResolver().openInputStream(u)){if(in==null)throw new IOException("File cannot be opened.");activeInput=in;LocalAuditData.Result r=LocalAuditData.inspect(in);a.h.post(()->{selectedName=n;latest=r;render();});}});
    }
    interface Job {void run()throws Exception;}
    void launch(Job j){worker=new Thread(()->{try{j.run();}catch(Exception e){final String m=e instanceof IOException&&e.getMessage()!=null?e.getMessage():"Local operation failed.";a.h.post(()->{if(attached){a.note(m);if(status!=null&&latest==null)status.setText(m);if(scanStatus!=null&&latest!=null)scanStatus.setText(m);}});}finally{activeInput=null;worker=null;process=null;}},"local-audit");worker.setDaemon(true);final Thread current=worker;worker.start();Thread watchdog=new Thread(()->{try{current.join(100000);}catch(InterruptedException ignored){}if(current.isAlive()&&worker==current){current.interrupt();Process p=process;if(p!=null)p.destroy();Closeable in=activeInput;if(in!=null)try{in.close();}catch(IOException ignored){}}},"audit-timeout");watchdog.setDaemon(true);watchdog.start();}
    void scan(){
        if(worker!=null){a.note("Wait for the current task.");return;}if(selected==null||latest==null){a.note("Select and analyze a file first.");return;}
        Uri u=selected;new android.app.AlertDialog.Builder(a).setTitle("Scan local file?").setMessage("Copy the selected file temporarily into Kali and run installed ClamAV without altering the original.").setNegativeButton("Cancel",null).setPositiveButton("Scan",(d,w)->{scanStatus.setText("Checking local scanner…");launch(()->scanNow(u));}).show();
    }
    void scanNow(Uri u)throws Exception {
        if(a.kit==null||!a.kit.ready())throw new IOException("Linux workspace unavailable.");
        GuestFiles gf=new GuestFiles(a.kit.linux);
        File bin=gf.checked(new File(gf.root,"usr/bin/clamscan"));
        if(!bin.isFile()||!bin.canExecute()||!installedClamAV())throw new IOException("ClamAV is not verified installed.");
        File db=gf.checked(new File(gf.root,"var/lib/clamav"));
        boolean signatures=false;for(String ext:new String[]{"main.cvd","main.cld","daily.cvd","daily.cld"}){File f=gf.checked(new File(db,ext));if(f.isFile()&&f.length()>0)signatures=true;}
        if(!signatures)throw new IOException("No local ClamAV signature database found.");
        File home=gf.checked(gf.home);if(!home.isDirectory())throw new IOException("Guest home unavailable.");
        File temp=File.createTempFile(".audit-", ".data",home);
        try{
            gf.checked(temp);java.security.MessageDigest digest=java.security.MessageDigest.getInstance("SHA-256");long count=0,end=System.nanoTime()+LocalAuditData.TIME_NANOS;
            try(InputStream in=a.getContentResolver().openInputStream(u);OutputStream out=new FileOutputStream(temp)){if(in==null)throw new IOException("Selected file unavailable.");activeInput=in;byte[] b=new byte[32768];int n;while((n=in.read(b))!=-1){LocalAuditData.deadline(end);count+=n;if(count>LocalAuditData.LIMIT)throw new IOException("File exceeds 64 MiB limit.");digest.update(b,0,n);out.write(b,0,n);}}
            activeInput=null;if(latest==null||!latest.sha256.equals(LocalAuditData.hex(digest.digest(),32)))throw new IOException("File changed after analysis. Select it again.");gf.checked(temp);
            int code=run(60000,"/usr/bin/clamscan","--no-summary","--max-filesize=64M","--max-scansize=64M","--max-recursion=8","--max-files=1000","--","/root/"+temp.getName());
            scanReport=code==0?"ClamAV completed: no threat reported within scan limits.":code==1?"ClamAV reported a detection. No file was removed.":"ClamAV failed or could not finish. Exit code "+code+".";
            a.h.post(()->{if(attached&&scanStatus!=null)scanStatus.setText(scanReport);});
        }finally{try{gf.checked(temp).delete();}catch(IOException ignored){}}
    }
    boolean installedClamAV()throws Exception{ByteArrayOutputStream b=new ByteArrayOutputStream();int code=run(5000,b,"/usr/bin/dpkg-query","-W","-f=${db:Status-Status}","clamav");return code==0&&"installed".equals(b.toString("UTF-8").trim());}
    int run(long millis,String... args)throws Exception{return run(millis,null,args);}
    int run(long millis,ByteArrayOutputStream capture,String... args)throws Exception{
        ProcessBuilder pb=new ProcessBuilder(a.kit.args(args));pb.directory(a.kit.base);pb.redirectErrorStream(true);pb.environment().clear();for(String e:a.kit.environment()){int p=e.indexOf('=');pb.environment().put(e.substring(0,p),e.substring(p+1));}Process p=pb.start();process=p;
        Thread drain=new Thread(()->{try(InputStream in=p.getInputStream()){byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1){if(capture!=null&&capture.size()<1024)capture.write(b,0,Math.min(n,1024-capture.size()));}}catch(IOException ignored){}});drain.setDaemon(true);drain.start();
        long end=System.nanoTime()+millis*1000000L;
        try{while(true){try{int code=p.exitValue();drain.join(1000);return code;}catch(IllegalThreadStateException running){LocalAuditData.deadline(end);Thread.sleep(100);}}}finally{p.destroy();process=null;}
    }
    void export(int kind){if(notes==null||pendingReport!=null)return;pendingFormat=kind;pendingReport="Kali Local Security Lab\n\n"+checklist()+"\n\n"+(latest==null?"No completed file analysis.":selectedName+"\n"+latest.report())+"\n\n"+scanReport+"\n\nNotes:\n"+notes.getText()+"\n";try{Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.setType(kind==0?"application/pdf":kind==1?"text/html":"text/plain");i.addCategory(Intent.CATEGORY_OPENABLE);i.putExtra(Intent.EXTRA_LOCAL_ONLY,true);i.putExtra(Intent.EXTRA_TITLE,"kali-local-audit."+(kind==0?"pdf":kind==1?"html":"txt"));a.startActivityForResult(i,EXPORT);}catch(Exception e){pendingReport=null;a.note("Local document export unavailable.");}}
}
