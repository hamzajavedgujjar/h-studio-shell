package pk.falak.linux;
import android.content.Intent;
import android.net.Uri;
import android.view.View;
import android.widget.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.*;
import static pk.falak.linux.Frost.*;

/** A tiny, time-limited local static development server, never bound to a LAN/public address.
 * Serves only the chosen project's public directory and a bounded allowlist of static types. */
final class LocalServices {
    static final int PAGE=23,PORT=8787;
    static final long MAX_FILE=16*1024*1024;
    final Main a;
    volatile ServerSocket listener;volatile Socket current;volatile String url="",status="Stopped";volatile long deadline;
    TextView ui;EditText project;boolean attached;volatile int generation;volatile boolean starting;
    LocalServices(Main a){this.a=a;}
    View show(){attached=true;LinearLayout c=a.col();a.box(c,a.pad(),16);a.add(c,a.title("Local Services","PRIVATE DEVELOPMENT SERVER"));
        LinearLayout card=a.card(14,13,true);a.add(card,a.txt("Static HTML workspace",19,SNOW,true));a.add(card,a.txt("Serve a project’s public folder on this phone only. Use relative asset links. Token-protected loopback access expires after 15 minutes. Other local apps can access a URL if you share it.",13,SILVER,false),WRAP,8);
        project=a.editorField();project.setSingleLine();project.setHint("Project folder name (in HamzaProjects)");a.add(card,project,44,8);
        a.add(card,a.button("Start local server",14,INK,ICE,0,v->confirm()),48,8);
        a.add(card,a.button("Open local preview",13,ICE,TINT,HAIR,v->open()),42,7);
        a.add(card,a.button("Stop server",13,ROSE,TINT,HAIR,v->stop()),42,6);
        ui=a.txt("",13,SILVER,false);ui.setTextIsSelectable(true);a.add(card,ui,WRAP,12);a.add(c,card,WRAP,14);
        a.add(c,a.button("Open Projects & Files",13,ICE,TINT,HAIR,v->a.go(14)),45,12);
        a.add(c,a.txt("Read-only GET/HEAD only; no uploads, directory listing, credentials, proxying or dynamic server-side code. The server ends when its timer expires, you stop it, or Android closes the app.",12,MUTED,false),WRAP,10);
        render();return a.scrolling(c);}
    void render(){if(ui!=null)ui.setText(status+(url.isEmpty()?"":"\n"+url));}
    void detach(){attached=false;ui=null;project=null;}
    void dispose(){stop();detach();}
    void confirm(){
        if(listener!=null||starting){a.note("A local server is already running or starting.");return;}
        final String name=project.getText().toString().trim();if(!name.matches("[A-Za-z0-9][A-Za-z0-9 _.-]{0,79}")||name.equals(".")||name.equals("..")){a.note("Choose one valid project folder name.");return;}
        try{GuestFiles g=new GuestFiles(a.kit.linux);File projects=g.child(g.home,"HamzaProjects"),p=g.child(projects,name),publicDir=g.child(p,"public");
            if(!publicDir.isDirectory()||!g.checked(new File(publicDir,"index.html")).isFile()){a.note("Create a public/index.html file in that project first.");return;}
            a.sheet("Start localhost static server?","Only files in this project's public folder with supported web file extensions will be accessible. Use this for your own trusted web project. The server is not exposed to other devices.","Start",false,()->start(publicDir));
        }catch(Exception e){a.note("Project/public folder is not available.");}
    }
    static String token(){byte[] b=new byte[18];new SecureRandom().nextBytes(b);StringBuilder t=new StringBuilder();for(byte x:b)t.append(String.format(Locale.ROOT,"%02x",x&255));return t.toString();}
    void start(File root){
        if(listener!=null||starting)return;starting=true;final int epoch=++generation;final String token=token();
        status="Starting…";render();new Thread(()->{
            try(ServerSocket s=new ServerSocket()){
                s.setReuseAddress(true);s.bind(new InetSocketAddress(InetAddress.getByAddress(new byte[]{127,0,0,1}),PORT));s.setSoTimeout(1000);
                if(generation!=epoch)return;listener=s;starting=false;deadline=android.os.SystemClock.elapsedRealtime()+15*60*1000L;url="http://127.0.0.1:"+PORT+"/"+token+"/";status="Running · 15 minute local session";a.h.post(this::render);
                while(generation==epoch&&android.os.SystemClock.elapsedRealtime()<deadline){
                    try(Socket peer=s.accept()){current=peer;peer.setSoTimeout(3200);serve(peer,root,token);}catch(SocketTimeoutException timeout){}catch(IOException ignored){}finally{current=null;}
                }
            }catch(IOException e){if(generation==epoch)status="Unable to bind local port 8787.";}
            finally{if(generation==epoch){starting=false;listener=null;url="";if(status.startsWith("Running")||status.startsWith("Starting"))status="Stopped · session ended";a.h.post(this::render);}}
        },"static-local-server").start();
    }
    void stop(){generation++;starting=false;Socket c=current;current=null;if(c!=null)try{c.close();}catch(IOException ignored){}ServerSocket s=listener;listener=null;if(s!=null)try{s.close();}catch(IOException ignored){}url="";status="Stopped";render();}
    void open(){String h=url;if(listener==null||h.isEmpty()){a.note("Start a local server first.");return;}try{a.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(h)));}catch(Exception e){a.note("No browser available.");}}
    static String line(InputStream in,int cap)throws IOException{
        ByteArrayOutputStream b=new ByteArrayOutputStream();
        for(int i=0;i<cap;i++){int x=in.read();if(x<0)throw new EOFException();if(x=='\n')return b.toString("US-ASCII").replace("\r","");if(x>127||x==0)throw new IOException("Invalid request");b.write(x);}throw new IOException("Request too long.");
    }
    static String type(String name){
        String v=name.toLowerCase(Locale.ROOT);
        if(v.endsWith(".html")||v.endsWith(".htm"))return "text/html; charset=utf-8";
        if(v.endsWith(".css"))return "text/css; charset=utf-8";if(v.endsWith(".js"))return "application/javascript; charset=utf-8";if(v.endsWith(".json"))return "application/json; charset=utf-8";
        if(v.endsWith(".png"))return "image/png";if(v.endsWith(".jpg")||v.endsWith(".jpeg"))return "image/jpeg";if(v.endsWith(".webp"))return "image/webp";if(v.endsWith(".svg"))return "image/svg+xml";if(v.endsWith(".ico"))return "image/x-icon";return null;
    }
    static File resolve(File root,String raw,String token)throws IOException{
        String prefix="/"+token+"/";if(!raw.startsWith(prefix))throw new IOException("Not found");String path=raw.substring(prefix.length());
        if(path.isEmpty())path="index.html";int q=path.indexOf('?');if(q>=0)path=path.substring(0,q);
        if(path.length()>300)throw new IOException("Not found");File f=root;
        for(String part:path.split("/",-1)){if(!part.matches("[A-Za-z0-9][A-Za-z0-9_.-]{0,100}")||part.equals(".")||part.equals(".."))throw new IOException("Not found");f=new File(f,part);}
        File abs=f.getAbsoluteFile(),canonical=f.getCanonicalFile();if(!abs.equals(canonical)||!canonical.getPath().startsWith(root.getCanonicalPath()+File.separator)||type(f.getName())==null||!f.isFile()||f.length()>MAX_FILE)throw new IOException("Not found");return canonical;
    }
    static void serve(Socket socket,File root,String token)throws IOException{
        InputStream in=new BufferedInputStream(socket.getInputStream());OutputStream out=new BufferedOutputStream(socket.getOutputStream());
        String[] request=line(in,2048).split(" ",3);if(request.length!=3){reply(out,"400 Bad Request","text/plain",0);return;}
        boolean head="HEAD".equals(request[0]);if(!head&&!"GET".equals(request[0])){reply(out,"405 Method Not Allowed","text/plain",0);return;}
        boolean host=false,ended=false;for(int i=0;i<40;i++){String h=line(in,2048);if(h.isEmpty()){ended=true;break;}if(h.equalsIgnoreCase("Host: 127.0.0.1:"+PORT))host=true;}
        if(!host||!ended){reply(out,"400 Bad Request","text/plain",0);return;}
        File f;try{f=resolve(root,request[1],token);}catch(IOException e){reply(out,"404 Not Found","text/plain",0);return;}
        long len=f.length();reply(out,"200 OK",type(f.getName()),len);
        if(!head)try(InputStream file=new FileInputStream(f)){byte[] b=new byte[8192];long remaining=len;while(remaining>0){int n=file.read(b,0,(int)Math.min(b.length,remaining));if(n<0)break;out.write(b,0,n);remaining-=n;}out.flush();}
    }
    static void reply(OutputStream out,String status,String type,long length)throws IOException{
        out.write(("HTTP/1.1 "+status+"\r\nContent-Type: "+type+"\r\nContent-Length: "+length+"\r\nConnection: close\r\nCache-Control: no-store\r\nX-Content-Type-Options: nosniff\r\nReferrer-Policy: no-referrer\r\n\r\n").getBytes(StandardCharsets.US_ASCII));out.flush();
    }
}
