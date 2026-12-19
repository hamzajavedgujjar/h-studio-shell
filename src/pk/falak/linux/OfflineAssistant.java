package pk.falak.linux;
import android.app.Activity;
import android.app.ActivityManager;
import android.content.*;
import android.net.Uri;
import android.os.SystemClock;
import android.widget.*;
import android.view.View;
import java.io.*;
import java.nio.charset.StandardCharsets;
import static pk.falak.linux.Frost.*;

/** Optional on-device inference. Runs only a user-installed trusted llama-cli and a user-imported
 * GGUF file. No model downloads, automatic execution, fake model responses or network connection. */
final class OfflineAssistant {
    static final int PAGE=22,PICK=850,MAX_OUTPUT=65536;
    static final long MAX_MODEL=2L*1024*1024*1024;
    final Main a;boolean attached,busy;volatile int generation;
    volatile Process process;volatile Thread task;volatile InputStream activeInput;
    String path="",output="",status="";EditText model,prompt;TextView result,info,run;
    OfflineAssistant(Main a){this.a=a;}
    View show(){
        attached=true;LinearLayout c=a.col();a.box(c,a.pad(),16);a.add(c,a.title("Offline AI","OPTIONAL · LOCAL MODEL"));
        LinearLayout card=a.card(14,12,true);info=a.txt("",13,SILVER,false);a.add(card,info);
        a.add(card,a.button("Check local engine",13,ICE,TINT,HAIR,v->render()),42,7);
        a.add(card,a.button("Import trusted GGUF model",13,ICE,TINT,HAIR,v->pick()),45,7);
        model=a.editorField();model.setSingleLine();model.setHint("/root/HamzaProjects/Models/my-model.gguf");model.setText(path);a.add(card,model,48,8);
        a.add(card,a.txt("An ARM-compatible llama-cli is required. This app does not bundle or download an AI model; large files may exceed phone RAM. Imported models are used locally only.",12,MUTED,false),WRAP,8);a.add(c,card,WRAP,14);
        LinearLayout query=a.card(12,12,false);prompt=a.editorField();prompt.setHint("Ask your local model…");prompt.setMaxLines(6);prompt.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(1600)});a.add(query,prompt,WRAP,0);
        run=a.button("Run local model",14,INK,ICE,0,v->start());a.add(query,run,46,8);
        a.add(query,a.button("Cancel",12,ROSE,TINT,HAIR,v->cancel()),42,5);
        result=a.mono(output.isEmpty()?"No local response yet.":output,12,SNOW);result.setTextIsSelectable(true);a.add(query,result,WRAP,12);a.add(c,query,WRAP,12);
        render();return a.scrolling(c);
    }
    String engine(){
        for(String g:new String[]{"/usr/bin/llama-cli","/usr/local/bin/llama-cli"}){
            File f=new File(a.kit.linux,g.substring(1));if(f.isFile()&&f.canExecute())return g;
        }return "";
    }
    long ram(){ActivityManager m=(ActivityManager)a.getSystemService(Context.ACTIVITY_SERVICE);ActivityManager.MemoryInfo i=new ActivityManager.MemoryInfo();if(m!=null)m.getMemoryInfo(i);return i.availMem;}
    void render(){if(info==null)return;String e=engine();info.setText((e.isEmpty()?"Local engine not installed":"Local engine found · "+e)+"\nAvailable RAM · "+fmt("%.1f GB",ram()/1e9)+(status.isEmpty()?"":"\n"+status));if(run!=null)run.setEnabled(!busy&&!e.isEmpty());if(model!=null&&!model.getText().toString().equals(path)&&!path.isEmpty()&&!model.hasFocus())model.setText(path);if(result!=null)result.setText(output.isEmpty()?"No local response yet.":output);}
    File checkedModel(String guest)throws Exception{
        if(!guest.startsWith("/root/HamzaProjects/")||!guest.endsWith(".gguf")||guest.length()>400)throw new IOException("Select a GGUF file inside /root/HamzaProjects.");
        GuestFiles g=new GuestFiles(a.kit.linux);File f=g.checked(new File(g.root,guest.substring(1)));
        if(!g.writable(f)||!f.isFile()||f.length()<32||f.length()>MAX_MODEL)throw new IOException("Model missing or outside supported size.");
        try(InputStream in=new FileInputStream(f)){if(in.read()!='G'||in.read()!='G'||in.read()!='U'||in.read()!='F')throw new IOException("Invalid GGUF header.");}
        return f;
    }
    void pick(){if(busy)return;try{a.startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_LOCAL_ONLY,true),PICK);}catch(Exception e){a.note("File picker unavailable.");}}
    boolean result(int req,int res,Intent data){
        if(req!=PICK)return false;if(res!=Activity.RESULT_OK||data==null||data.getData()==null||!attached)return true;
        if(busy)return true;Uri uri=data.getData();final int epoch=++generation;busy=true;status="Importing model locally…";render();
        task=new Thread(()->{File temp=null;try{
            GuestFiles g=new GuestFiles(a.kit.linux);File projects=g.child(g.home,"HamzaProjects");if(!projects.exists()&&!projects.mkdir())throw new IOException("Cannot create project directory.");
            File models=g.child(projects,"Models");if(!models.exists()&&!models.mkdir())throw new IOException("Cannot create models directory.");
            temp=File.createTempFile(".gguf-import-",".tmp",models);long max=Math.min(MAX_MODEL,Math.max(0,a.kit.space()-128L*1024*1024));
            if(max<32)throw new IOException("Not enough free storage.");
            try(InputStream in=a.getContentResolver().openInputStream(uri);OutputStream out=new FileOutputStream(temp)){
                if(in==null)throw new IOException("Unable to read file.");activeInput=in;
                byte[] magic=new byte[4];DataInputStream d=new DataInputStream(in);d.readFully(magic);if(!java.util.Arrays.equals(magic,new byte[]{'G','G','U','F'}))throw new IOException("Invalid GGUF file.");
                out.write(magic);long size=4;byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1){if(Thread.currentThread().isInterrupted()||generation!=epoch)throw new InterruptedIOException("Canceled.");size+=n;if(size>max)throw new IOException("Model exceeds storage/import limit (up to 2 GB).");out.write(b,0,n);}
                if(size<32)throw new IOException("Model is incomplete.");
            }finally{activeInput=null;}
            File dest=g.child(models,"model-"+System.currentTimeMillis()+".gguf");if(dest.exists()||!temp.renameTo(dest))throw new IOException("Could not save model.");
            temp=null;String guest=g.label(dest);
            a.h.post(()->{if(generation==epoch){path=guest;if(model!=null)model.setText(path);status="Model imported.";finish(epoch);}});
        }catch(Exception e){String message=e.getMessage();a.h.post(()->{if(generation==epoch){status=message==null?"Model import failed.":message;finish(epoch);}});}finally{if(temp!=null)temp.delete();}},"offline-model-import");task.start();return true;
    }
    void start(){
        if(busy||engine().isEmpty()||prompt==null)return;
        final String selected=model.getText().toString().trim(),question=prompt.getText().toString().trim(),engine=engine();if(question.isEmpty()){a.note("Type a prompt first.");return;}
        try{File f=checkedModel(selected);if(ram()<f.length()+256L*1024*1024){a.note("Not enough available RAM for this model.");return;}}
        catch(Exception e){a.note(e.getMessage());return;}
        a.sheet("Run trusted local model?","The installed llama-cli will process your prompt on this phone. CPU and memory use may be high. No OpenAI/cloud request is made.","Run",false,()->infer(engine,selected,question));
    }
    void infer(String engine,String selected,String question){
        if(busy)return;path=selected;final int epoch=++generation;busy=true;status="Running local inference…";output="";render();
        task=new Thread(()->{Process p=null;Thread read=null;final ByteArrayOutputStream bytes=new ByteArrayOutputStream();
            try{
                checkedModel(selected);
                ProcessBuilder pb=new ProcessBuilder(a.kit.args(engine,"-m",selected,"-p",question,"-n","128","-c","1024","-t","2"));pb.directory(a.kit.base);pb.redirectErrorStream(true);pb.environment().clear();
                for(String v:a.kit.environment()){int eq=v.indexOf('=');pb.environment().put(v.substring(0,eq),v.substring(eq+1));}p=pb.start();process=p;p.getOutputStream().close();final Process proc=p;
                read=new Thread(()->{try(InputStream in=proc.getInputStream()){byte[] b=new byte[4096];int n;while((n=in.read(b))>0){synchronized(bytes){int allowed=Math.min(n,MAX_OUTPUT-bytes.size());if(allowed>0)bytes.write(b,0,allowed);}if(bytes.size()>=MAX_OUTPUT){proc.destroy();break;}}}catch(IOException ignored){}},"offline-model-output");read.start();
                if(!p.waitFor(90,java.util.concurrent.TimeUnit.SECONDS)){p.destroyForcibly();throw new IOException("Local inference timed out.");}
                read.join(1500);int exit=p.exitValue();String actual; synchronized(bytes){actual=new String(bytes.toByteArray(),StandardCharsets.UTF_8);}String text=actual.length()>MAX_OUTPUT?actual.substring(0,MAX_OUTPUT):actual;
                a.h.post(()->{if(generation==epoch){output=text;status=exit==0?"Local inference finished.":"Local engine exited with code "+exit;finish(epoch);}});
            }catch(Exception e){String safe=e.getMessage();a.h.post(()->{if(generation==epoch){status=safe==null?"Local inference failed.":safe;finish(epoch);}});}finally{if(p!=null&&p.isAlive())p.destroyForcibly();if(process==p)process=null;}
        },"offline-model-inference");task.start();
    }
    void finish(int epoch){if(generation==epoch){busy=false;task=null;render();}}
    void cancel(){generation++;Process p=process;if(p!=null)p.destroyForcibly();Thread t=task;if(t!=null)t.interrupt();InputStream in=activeInput;if(in!=null)new Thread(()->{try{in.close();}catch(IOException ignored){}}).start();busy=false;task=null;status="Canceled.";render();}
    void detach(){boolean was=attached;attached=false;if(was&&busy)cancel();model=prompt=null;info=result=run=null;}
}
