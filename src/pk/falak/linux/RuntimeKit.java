package pk.falak.linux;
import android.content.Context;
import android.os.ParcelFileDescriptor;
import android.net.ConnectivityManager;
import android.net.LinkProperties;
import android.os.StatFs;
import android.system.Os;
import android.system.OsConstants;
import java.io.*;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.util.*;

final class RuntimeKit {
    static { System.loadLibrary("unpack"); }
    private static native String unpack(int fd,long start,String path);
    static native int count();
    final String arch,imageUrl,imageDigest; final int records;
    volatile long downloadedBytes;
    volatile boolean extracting, preparingImage;
    final Context ctx;
    final File base,linux,stage,work,tmp,dns,guest,loader,installedMarker;
    RuntimeKit(Context context) {
        ctx=context.getApplicationContext();
        base=ctx.getNoBackupFilesDir();
        Properties meta=new Properties();
        try(InputStream in=ctx.getAssets().open("runtime.properties")){meta.load(in);}
        catch(IOException e){throw new IllegalStateException("Linux runtime metadata missing",e);}
        arch=meta.getProperty("arch","");
        imageUrl=meta.getProperty("image_url","");imageDigest=meta.getProperty("image_sha256","");
        if(!arch.equals("armhf")&&!arch.equals("arm64"))throw new IllegalStateException("Unsupported Linux architecture");
        records=Integer.parseInt(meta.getProperty("records","0"));
        if(records<1||records>160000)throw new IllegalStateException("Invalid Linux record count");
        if(android.os.Process.is64Bit()!=arch.equals("arm64"))throw new IllegalStateException("Android and Linux architectures differ");
        // Do not overwrite an existing ARMhf filesystem when changing to ARM64.
        linux=new File(base,arch.equals("armhf")?"kali":"kali-arm64");
        installedMarker=new File(base,"verified-linux-"+arch+".ready");
        stage=new File(base,arch.equals("armhf")?"setup":"setup-arm64");
        work=new File(base,"run");tmp=new File(base,"memory");dns=new File(base,"resolv.txt");
        guest=new File(ctx.getApplicationInfo().nativeLibraryDir,"libguest.so");
        loader=new File(ctx.getApplicationInfo().nativeLibraryDir,"libloader.so");
    }
    String archLabel(){return arch.equals("arm64")?"ARM64 / 64-bit":"ARMhf / 32-bit";}
    long space(){return new StatFs(base.toString()).getAvailableBytes();}
    boolean ready(){return linux.isDirectory()&&installedMarker.isFile();}
    static void removeTemporary(File f) throws Exception {
        if(OsConstants.S_ISDIR(Os.lstat(f.toString()).st_mode)){
            File[] list=f.listFiles();
            if(list==null)throw new IOException("Could not open the temporary folder.");
            for(File ch:list)removeTemporary(ch);
        }
        if(!f.delete())throw new IOException("Could not remove incomplete setup.");
    }
    void prepare() throws Exception {
        if(!guest.canExecute() || !loader.canExecute())throw new IOException("Runtime files are missing. Reinstall the correct APK.");
        if(linux.exists())throw new IOException("Your Linux files already exist. They were not changed.");
        if(installedMarker.exists()&&!installedMarker.delete())throw new IOException("Cannot reset the install marker.");
        if(space()<1_500_000_000L)throw new IOException("Free at least 1.5 GB of internal storage.");
        if(stage.exists())removeTemporary(stage);
        File archive=new File(base,"linux-verified-"+arch+".tar.xz");
        File image=new File(base,"linux-verified-"+arch+".pak");
        if(archive.exists()&&!archive.delete())throw new IOException("Cannot clear a previous download.");
        if(image.exists()&&!image.delete())throw new IOException("Cannot clear a previous download.");
        File[] parts=base.listFiles((dir,name)->name.startsWith("linux-image-")&&name.endsWith(".part"));
        if(parts!=null)for(File part:parts)if(!part.delete())throw new IOException("Cannot clear an incomplete download.");
        downloadedBytes=0;extracting=false;preparingImage=false;
        boolean complete=false;
        try {
            LinuxImageDownload.fetch(imageUrl,imageDigest,archive,n->downloadedBytes=n);
            preparingImage=true;
            if(OfficialRootfs.convert(archive,image,arch)!=records)throw new IOException("Unexpected Linux file count.");
            if(!archive.delete())throw new IOException("Cannot clear the temporary download.");
            preparingImage=false;
            extracting=true;
            if(!stage.mkdir())throw new IOException("Could not create the private folder.");
            try(ParcelFileDescriptor f=ParcelFileDescriptor.open(image,ParcelFileDescriptor.MODE_READ_ONLY)){
                String error=unpack(f.getFd(),0,stage.getPath());
                if(error!=null)throw new IOException(error);
            }
            if(count()!=records || !new File(stage,"usr/bin/bash").isFile())throw new IOException("Setup did not complete.");
            if(!stage.renameTo(linux))throw new IOException("Could not save the Linux folder.");
            try {
                check();
                if(!installedMarker.createNewFile())throw new IOException("Cannot record verified setup.");
                migrateStockConfig();
            } catch(Exception failure) {
                if(!linux.renameTo(stage))throw new IOException("Terminal verification failed. Contact support before retrying.",failure);
                throw failure;
            }
            complete=true;
        } finally {
            preparingImage=false;
            if(archive.exists())archive.delete();
            if(image.exists())image.delete();
            if(!complete&&stage.exists())try{removeTemporary(stage);}catch(Exception ignored){}
        }
    }
    // Preserve user-modified guest configuration. Only migrate the exact stock
    // files shipped by this app; never disable APT signature or TLS checks.
    void migrateStockConfig(){
        if(!ready())return;
        // Use the official direct HTTPS mirror to avoid redirect/mirror
        // failures. Only the two exact previous stock source files migrate;
        // repository signature checking and custom sources are preserved.
        String prefix="# See https://www.kali.org/docs/general-use/kali-apt-sources/\nTypes: deb\nURIs: ";
        String suffix="\nSuites: kali-rolling\nComponents: main contrib non-free non-free-firmware\nSigned-By: /usr/share/keyrings/kali-archive-keyring.gpg\n";
        String direct=prefix+"https://kali.download/kali"+suffix;
        replaceStock("etc/apt/sources.list.d/kali.sources",prefix+"http://http.kali.org/kali"+suffix,direct);
        replaceStock("etc/apt/sources.list.d/kali.sources",prefix+"https://http.kali.org/kali"+suffix,direct);
        String old="export TERM=xterm-256color LANG=C.UTF-8\nexport HISTFILE=/root/.bash_history HISTCONTROL=ignoreboth\nshopt -s checkwinsize histappend\nPS1='\\[\\033[1;36m\\]kali\\[\\033[0m\\] \\[\\033[1;34m\\]\\w\\[\\033[0m\\] \\$ '"
            +"\nalias ls='ls --color=auto'\nalias ll='ls -lah'\nprintf '\\033[1;36mKali GNU/Linux\\033[0m  "+(arch.equals("armhf")?"ARMhf":"ARM64")+"  /  NetHunter Minimal\\n\\n'\n";
        String changed="export TERM=xterm-256color LANG=C.UTF-8\nexport HISTFILE=/root/.bash_history HISTCONTROL=ignoreboth\nshopt -s checkwinsize histappend\nPS1='\\[\\033[1;31m\\]\\u@\\h\\[\\033[0m\\]:\\w \\$ '"
            +"\nalias ls='ls --color=auto'\nalias ll='ls -lah'\n";
        replaceStock("etc/falak.bashrc",old,changed);
    }
    void replaceStock(String relative,String original,String replacement){
        try{
            File file=new File(linux,relative);
            if(!file.isFile()||!file.getCanonicalPath().equals(new File(linux.getCanonicalFile(),relative).getAbsolutePath())||file.length()>4096)return;
            byte[] bytes=new byte[(int)file.length()];
            try(DataInputStream in=new DataInputStream(new FileInputStream(file))){in.readFully(bytes);}
            if(!original.equals(new String(bytes,StandardCharsets.UTF_8)))return;
            File temp=File.createTempFile(".hamza-config-", ".tmp",file.getParentFile());
            try{
                try(FileOutputStream out=new FileOutputStream(temp)){out.write(replacement.getBytes(StandardCharsets.UTF_8));out.getFD().sync();}
                Os.chmod(temp.getPath(),0644);Os.rename(temp.getPath(),file.getPath());
            }finally{temp.delete();}
        }catch(Exception e){android.util.Log.w("KaliLinux","Stock config migration skipped",e);}
    }
    void syncDns(){
        work.mkdirs();tmp.mkdirs();migrateStockConfig();
        try {
            StringBuilder s=new StringBuilder();
            ConnectivityManager m=(ConnectivityManager)ctx.getSystemService(Context.CONNECTIVITY_SERVICE);
            android.net.Network active=m.getActiveNetwork();
            LinkProperties lp=active==null?null:m.getLinkProperties(active);
            if(lp!=null)for(InetAddress addr:lp.getDnsServers()){
                String ip=addr.getHostAddress();
                if(ip!=null&&!addr.isAnyLocalAddress()&&!addr.isLoopbackAddress()&&ip.matches("[0-9a-fA-F:.]+"))s.append("nameserver ").append(ip).append("\n");
            }
            // Never erase a working resolver with an empty network callback.
            if(s.length()==0)return;
            try(FileOutputStream out=new FileOutputStream(dns)){
                out.write(s.toString().getBytes(StandardCharsets.US_ASCII));
            }
        }catch(Exception ignored){}
    }
    String[] args(String... cmd){return argsWithOffline(null,cmd);}
    String[] argsWithOffline(File repository,String... cmd){
        List<String> v=new ArrayList<>(Arrays.asList(guest.toString(),"--kill-on-exit","--link2symlink","-0","-r",linux.toString(),
          "-b","/dev","-b","/proc","-b","/sys","-b",tmp+":/dev/shm","-w","/root"));
        if(dns.isFile())Collections.addAll(v,"-b",dns+":/etc/resolv.conf");
        if(repository!=null)Collections.addAll(v,"-b",repository.getAbsolutePath()+":"+OfflinePack.MOUNT);
        Collections.addAll(v,"/usr/bin/env","-i","HOME=/root","USER=root","LOGNAME=root","SHELL=/bin/bash","LANG=C.UTF-8",
            "TERM=xterm-256color","TMPDIR=/tmp","PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin");
        Collections.addAll(v,cmd);return v.toArray(new String[0]);
    }
    String[] environment(){
        return new String[]{"PATH=/system/bin","TMPDIR="+work,"PROOT_TMP_DIR="+work,"PROOT_LOADER="+loader,
            "HOME="+base,"LANG=C","PROOT_NO_SECCOMP=1"};
    }
    void check() throws Exception {
        syncDns();
        ProcessBuilder pb=new ProcessBuilder(args("/bin/sh","-c","test -x /bin/bash && test -e /etc/os-release && /usr/bin/dpkg --print-architecture"));
        pb.directory(base);pb.redirectErrorStream(true);pb.environment().clear();
        for(String e:environment()){int p=e.indexOf('=');pb.environment().put(e.substring(0,p),e.substring(p+1));}
        Process test=pb.start();
        final ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        Thread reader=new Thread(()->{
            try(InputStream in=test.getInputStream()){
                byte[] b=new byte[1024];int n;
                while((n=in.read(b))>0)if(bytes.size()<8192)bytes.write(b,0,n);
            }catch(IOException ignored){}
        });
        reader.start();long end=android.os.SystemClock.elapsedRealtime()+90000;int exit;
        while(true){
            try{exit=test.exitValue();break;}
            catch(IllegalThreadStateException running){
                if(android.os.SystemClock.elapsedRealtime()>end){test.destroy();throw new IOException("Linux verification timed out.");}
                Thread.sleep(120);
            }
        }
        reader.join(2000);
        String msg=bytes.toString("UTF-8").trim();
        if(exit!=0||!msg.endsWith(arch))throw new IOException("Shell test ("+exit+") "+msg.substring(0,Math.min(msg.length(),420)));
    }
}
