package pk.falak.linux;

import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.cert.Certificate;
import java.security.cert.X509Certificate;
import java.util.Locale;
import java.util.concurrent.*;
import javax.net.ssl.HttpsURLConnection;
import static pk.falak.linux.Frost.*;

/** Explicit, single-target network diagnostics. No discovery or background traffic. */
final class NetworkWorkbench {
    final Main a;
    final Handler ui = new Handler(Looper.getMainLooper());
    final ThreadPoolExecutor io = new ThreadPoolExecutor(1,1,10,TimeUnit.SECONDS,
        new ArrayBlockingQueue<Runnable>(1), r->{Thread t=new Thread(r,"network-diagnostic");t.setDaemon(true);return t;});
    Future<?> pending;
    int generation;
    boolean attached;
    NetworkWorkbench(Main a){this.a=a;io.allowCoreThreadTimeOut(true);}
    void detach(){attached=false;generation++; if(pending!=null)pending.cancel(true);io.purge();pending=null;}
    interface Work { String run() throws Exception; }
    interface Request { Work build() throws Exception; }
    private void execute(TextView output, Request factory) {
        if(!attached)return;
        Work work;
        try {work=factory.build();}catch(Exception e){output.setText("Check the input and try again.");return;}
        if(io.getActiveCount()>0 || !io.getQueue().isEmpty() || pending!=null&&!pending.isDone()){
            output.setText("Another diagnostic is running. Please wait.");return;
        }
        output.setText("Working…");
        final int token=++generation;
        try {
            pending=io.submit(()->{
                String result;
                try {result=work.run();}catch(Exception e){
                    // Do not echo requests or secret-containing exception strings.
                    result="Request failed ("+e.getClass().getSimpleName()+"). Check the address, connection, and timeout.";
                }
                final String value=result;
                ui.post(()->{if(attached&&generation==token){output.setText(value);generation++;}});
            });
            ui.postDelayed(()->{if(attached&&generation==token){generation++;if(pending!=null)pending.cancel(true);output.setText("Diagnostic timed out. Please try again later.");}},12000);
        }catch(RejectedExecutionException e){output.setText("Diagnostic unavailable. Try again later.");}
    }
    private EditText field(String hint){
        EditText e=a.editorField();e.setTextSize(14);e.setSingleLine(true);
        e.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        e.setHint(hint);return e;
    }
    private LinearLayout card(LinearLayout page,String title,String detail){
        LinearLayout p=a.card(13,12,false);
        a.add(p,a.txt(title,17,SNOW,true));a.add(p,a.txt(detail,12,SILVER,false),WRAP,7);
        a.add(page,p,WRAP,12);return p;
    }
    private TextView output(LinearLayout p){
        TextView out=a.mono("Ready",12,SILVER);out.setTextIsSelectable(true);a.add(p,out,WRAP,10);return out;
    }
    private View action(String label,View.OnClickListener listener){return a.button(label,13,INK,ICE,0,listener);}
    View show(){
        detach();attached=true;
        LinearLayout page=a.col();a.box(page,15,12);
        a.add(page,a.title("Network Workbench","LOCAL DIAGNOSTICS"));
        a.add(page,a.txt("Use only with networks and servers you own or are authorized to administer. Nothing connects until you tap a diagnostic.",13,SILVER,false),WRAP,10);

        LinearLayout d=card(page,"DNS lookup","Resolve one explicitly entered hostname.");
        EditText name=field("example.com");a.add(d,name,42,6);TextView dr=output(d);
        a.add(d,action("Resolve hostname",v->execute(dr,()->{String host=hostname(name.getText().toString());return ()->dns(host);})),44,8);

        LinearLayout sn=card(page,"IPv4 subnet calculator","Works offline. Enter one IPv4 address with a CIDR prefix.");
        EditText ip=field("192.168.1.42/24");a.add(sn,ip,42,6);TextView sr=output(sn);
        a.add(sn,action("Calculate subnet",v->{try{sr.setText(subnet(ip.getText().toString()));}catch(Exception e){sr.setText("Enter an IPv4 address and prefix between 0 and 32.");}}),44,8);

        LinearLayout tls=card(page,"TLS certificate viewer","Inspect a trusted HTTPS certificate. Invalid or untrusted certificates are rejected.");
        EditText address=field("https://example.com/");a.add(tls,address,42,6);TextView tr=output(tls);
        a.add(tls,action("Inspect certificate",v->execute(tr,()->{URL u=endpoint(address.getText().toString(),true);return ()->certificate(u);})),44,8);

        LinearLayout api=card(page,"HTTP API client","GET / HEAD only; no redirects, credentials or custom headers. Responses capped at 32 KiB. Android may block cleartext HTTP.");
        EditText url=field("https://example.com/api");a.add(api,url,42,6);TextView ar=output(api);
        LinearLayout methods=a.row();
        a.grow(methods,action("GET",v->execute(ar,()->{URL u=endpoint(url.getText().toString(),false);return ()->http(u,"GET");})),44,0);
        a.grow(methods,action("HEAD",v->execute(ar,()->{URL u=endpoint(url.getText().toString(),false);return ()->http(u,"HEAD");})),44,8);
        a.add(api,methods,44,8);

        LinearLayout local=card(page,"Local service status","Check a single service on 127.0.0.1. No port ranges or external checks.");
        EditText port=field("Port (e.g. 8080)");port.setInputType(InputType.TYPE_CLASS_NUMBER);a.add(local,port,42,6);TextView lr=output(local);
        a.add(local,action("Check local service",v->execute(lr,()->{int p=port(port.getText().toString());return ()->local(p);})),44,8);

        LinearLayout ssh=card(page,"SSH / SFTP","Connect to your own server via the installed OpenSSH client. Use key-based authentication; verify the host key in Terminal.");
        EditText user=field("Username"), server=field("Server hostname"), sshPort=field("Port (default 22)");
        sshPort.setInputType(InputType.TYPE_CLASS_NUMBER);
        a.add(ssh,user,42,6);a.add(ssh,server,42,3);a.add(ssh,sshPort,42,3);
        a.add(ssh,a.txt("SSH: "+availability("ssh")+" · SFTP: "+availability("sftp"),12,SILVER,false),WRAP,8);
        LinearLayout clients=a.row();
        a.grow(clients,action("Open SSH",v->launch(false,user,server,sshPort)),44,0);
        a.grow(clients,action("Open SFTP",v->launch(true,user,server,sshPort)),44,8);
        a.add(ssh,clients,44,8);
        a.space(page,12);return a.scrolling(page);
    }
    private boolean installed(String name){
        try{
            File root=a.kit.linux.getCanonicalFile();
            File f=new File(root,"usr/bin/"+name).getCanonicalFile();
            return f.getPath().startsWith(root.getPath()+File.separator)&&f.isFile()&&f.canExecute();
        }catch(Exception e){return false;}
    }
    private String availability(String name){return installed(name)?"Installed":"Client not installed";}
    private void launch(boolean sftp,EditText user,EditText server,EditText p){
        String name=sftp?"sftp":"ssh";
        if(!installed(name)){a.info("Client unavailable","The official "+name+" executable is not installed in the Linux workspace.");return;}
        try{
            String command=clientCommand(sftp,user.getText().toString(),server.getText().toString(),p.getText().toString());
            a.shell.launch(sftp?"SFTP":"SSH",command);
        }catch(Exception e){a.info("Invalid server details","Enter a simple username, valid hostname, and port from 1 to 65535.");}
    }
    static String hostname(String raw){
        String s=raw.trim(); if(s.length()==0||s.length()>253||s.endsWith(".")||s.contains("_"))throw new IllegalArgumentException();
        String h=IDN.toASCII(s,IDN.USE_STD3_ASCII_RULES).toLowerCase(Locale.ROOT);
        if(h.length()>253)throw new IllegalArgumentException();
        for(String part:h.split("\\.",-1))if(!part.matches("[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?"))throw new IllegalArgumentException();
        return h;
    }
    static int port(String raw){
        String s=raw.trim();if(!s.matches("[0-9]{1,5}"))throw new IllegalArgumentException();
        int p=Integer.parseInt(s);if(p<1||p>65535)throw new IllegalArgumentException();return p;
    }
    static String clientCommand(boolean sftp,String rawUser,String rawHost,String rawPort){
        String u=rawUser.trim();if(!u.matches("[A-Za-z0-9_][A-Za-z0-9_.-]{0,31}"))throw new IllegalArgumentException();
        String h=hostname(rawHost);int p=rawPort.trim().isEmpty()?22:port(rawPort);
        return "/usr/bin/"+(sftp?"sftp":"ssh")+" -F /dev/null -o StrictHostKeyChecking=ask -o PasswordAuthentication=no -o KbdInteractiveAuthentication=no -o ConnectTimeout=10 -o PermitLocalCommand=no -o ClearAllForwardings=yes -o ForwardAgent=no -o ForwardX11=no "+(sftp?"-P":"-p")+" "+p+" -- "+u+"@"+h;
    }
    static URL endpoint(String raw,boolean tls) throws Exception {
        String s=raw.trim();if(s.length()==0||s.length()>2048)throw new IllegalArgumentException();
        URI u=new URI(s);String scheme=u.getScheme();
        if(!"https".equalsIgnoreCase(scheme)&&(!"http".equalsIgnoreCase(scheme)||tls))throw new IllegalArgumentException();
        if(u.getHost()==null||u.getRawUserInfo()!=null||u.getRawFragment()!=null)throw new IllegalArgumentException();
        hostname(u.getHost());if(u.getPort()!=-1)port(""+u.getPort());
        return u.toURL();
    }
    static String dns(String name)throws Exception{
        InetAddress[] values=InetAddress.getAllByName(name);
        StringBuilder out=new StringBuilder();for(int i=0;i<Math.min(16,values.length);i++)out.append(values[i].getHostAddress()).append('\n');
        return out.toString().trim();
    }
    private static long ipv4(String s){
        String[] chunks=s.split("\\.",-1);if(chunks.length!=4)throw new IllegalArgumentException();
        long value=0;for(String chunk:chunks){if(!chunk.matches("0|[1-9][0-9]{0,2}"))throw new IllegalArgumentException();int x=Integer.parseInt(chunk);if(x>255)throw new IllegalArgumentException();value=(value<<8)|x;}return value;
    }
    private static String ip(long x){return ((x>>>24)&255)+"."+((x>>>16)&255)+"."+((x>>>8)&255)+"."+(x&255);}
    static String subnet(String raw){
        String[] parts=raw.trim().split("/",-1);if(parts.length!=2||!parts[1].matches("[0-9]{1,2}"))throw new IllegalArgumentException();
        long addr=ipv4(parts[0]);int bits=Integer.parseInt(parts[1]);if(bits>32)throw new IllegalArgumentException();
        long mask=bits==0?0:(0xffffffffL<<(32-bits))&0xffffffffL;
        long base=addr&mask,end=base|(~mask&0xffffffffL);
        long count=end-base+1, usable=bits>=31?count:count-2;
        return "Network: "+ip(base)+"/"+bits+"\nMask: "+ip(mask)+"\n"+(bits>=31?"Last address: ":"Broadcast: ")+ip(end)+"\nUsable addresses: "+usable+"\nFirst usable: "+ip(bits>=31?base:base+1)+"\nLast usable: "+ip(bits>=31?end:end-1);
    }
    private static HttpURLConnection connection(URL url,String method)throws Exception{
        HttpURLConnection c=(HttpURLConnection)url.openConnection(Proxy.NO_PROXY);
        c.setInstanceFollowRedirects(false);c.setConnectTimeout(5000);c.setReadTimeout(5000);c.setUseCaches(false);c.setRequestMethod(method);
        c.setRequestProperty("Accept","text/plain, application/json, text/html");
        return c;
    }
    static String http(URL url,String method)throws Exception{
        if(!method.equals("GET")&&!method.equals("HEAD"))throw new IllegalArgumentException();
        HttpURLConnection c=connection(url,method);
        try{
            int code=c.getResponseCode();String type=c.getContentType();
            String header="HTTP "+code+(type==null?"":"\nContent-Type: "+type)+"\n";
            if(method.equals("HEAD")||code>=300&&code<400)return header;
            if(type==null||!(type.toLowerCase(Locale.ROOT).startsWith("text/")||type.toLowerCase(Locale.ROOT).contains("json")))return header+"Non-text body omitted.";
            try(InputStream in=code>=400?c.getErrorStream():c.getInputStream()){
                if(in==null)return header;
                ByteArrayOutputStream bytes=new ByteArrayOutputStream();byte[] buf=new byte[1024];int n;
                long until=System.nanoTime()+TimeUnit.SECONDS.toNanos(9);
                while(bytes.size()<32768&&(n=in.read(buf,0,Math.min(buf.length,32768-bytes.size())))!=-1){
                    bytes.write(buf,0,n);if(Thread.currentThread().isInterrupted()||System.nanoTime()>until)throw new SocketTimeoutException();
                }
                return header+"\n"+new String(bytes.toByteArray(),StandardCharsets.UTF_8)+(bytes.size()==32768?"\n[response limit reached]":"");
            }
        }finally{c.disconnect();}
    }
    static String certificate(URL url)throws Exception{
        HttpsURLConnection c=(HttpsURLConnection)connection(url,"HEAD");
        try{
            c.connect();Certificate[] chain=c.getServerCertificates();
            if(chain.length==0||!(chain[0] instanceof X509Certificate))return "No X.509 certificate received.";
            X509Certificate cert=(X509Certificate)chain[0];cert.checkValidity();
            byte[] digest=MessageDigest.getInstance("SHA-256").digest(cert.getEncoded());StringBuilder fp=new StringBuilder();
            for(byte b:digest){if(fp.length()>0)fp.append(':');fp.append(String.format(Locale.ROOT,"%02X",b&255));}
            return "Trusted TLS connection\nSubject: "+cert.getSubjectX500Principal().getName()+"\nIssuer: "+cert.getIssuerX500Principal().getName()+"\nValid from: "+cert.getNotBefore()+"\nValid until: "+cert.getNotAfter()+"\nSHA-256: "+fp;
        }finally{c.disconnect();}
    }
    static String local(int port)throws Exception{
        try(Socket s=new Socket()){s.connect(new InetSocketAddress(InetAddress.getByAddress(new byte[]{127,0,0,1}),port),2000);return "127.0.0.1:"+port+" accepts TCP connections.";}
        catch(ConnectException e){return "No listening TCP service accepted the connection on 127.0.0.1:"+port+".";}
    }
}
