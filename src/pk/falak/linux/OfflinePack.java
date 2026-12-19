package pk.falak.linux;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.zip.*;
import android.content.Context;

/** Bundled, architecture-specific, verified local package archive. No network source is used. */
final class OfflinePack {
    static final String ASSET="offline-tools.zip";
    static final String MOUNT="/mnt/hamza-offline-pack";
    static final String[] TARGETS={"file","jq","tree","zip","unzip","htop","sqlite3","ripgrep","shellcheck","ncdu","hashdeep","yara","libimage-exiftool-perl","lynis","curl","wget","make","gpg","ipcalc","netmask","cabextract","gddrescue","xxd","diffutils","whois","rsync","7zip"};
    static final class Info {
        final String arch,sha;final long bytes,required;final int packages;
        Info(Properties p)throws IOException{
            arch=p.getProperty("arch","");sha=p.getProperty("sha256","");
            try{bytes=Long.parseLong(p.getProperty("bytes","0"));required=Long.parseLong(p.getProperty("required","0"));packages=Integer.parseInt(p.getProperty("packages","0"));}
            catch(NumberFormatException e){throw new IOException("Invalid offline pack metadata");}
            if(!Arrays.asList("armhf","arm64").contains(arch)||!sha.matches("[0-9a-f]{64}")||bytes<=0||bytes>250000000L||required<bytes||packages<1||packages>200)
                throw new IOException("Invalid offline pack metadata");
        }
    }
    static Info info(Context ctx)throws IOException{
        Properties p=new Properties();try(InputStream in=ctx.getAssets().open("offline-tools.properties")){p.load(in);}return new Info(p);
    }
    static boolean allowed(String n){return n.matches("pool/[0-9a-f]{64}\\.deb")||"manifest.tsv".equals(n);}
    static String hex(byte[] b){StringBuilder out=new StringBuilder();for(byte x:b)out.append(String.format(Locale.ROOT,"%02x",x&255));return out.toString();}
    static void prepare(RuntimeKit kit,Info meta,File dir)throws Exception{
        if(!kit.arch.equals(meta.arch))throw new IOException("Offline pack architecture mismatch.");
        if(kit.space()<meta.required)throw new IOException("Not enough internal storage for offline pack.");
        File zip=new File(dir,"verified.zip");MessageDigest md=MessageDigest.getInstance("SHA-256");long count=0;
        byte[] buf=new byte[65536];
        try(InputStream in=kit.ctx.getAssets().open(ASSET);OutputStream out=new FileOutputStream(zip)){
            int n;while((n=in.read(buf))>=0){if(n==0)continue;count+=n;if(count>meta.bytes)throw new IOException("Offline pack length mismatch");md.update(buf,0,n);out.write(buf,0,n);}
        }
        if(count!=meta.bytes||!hex(md.digest()).equals(meta.sha))throw new IOException("Offline pack failed SHA-256 verification.");
        HashSet<String> names=new HashSet<>();long total=0;int debs=0;
        try(ZipInputStream in=new ZipInputStream(new BufferedInputStream(new FileInputStream(zip)))){
            ZipEntry e;while((e=in.getNextEntry())!=null){
                String name=e.getName();
                if(e.isDirectory()||!allowed(name)||!names.add(name))throw new IOException("Unexpected file in offline pack.");
                File file=new File(dir,name);File parent=file.getParentFile();
                if(!parent.isDirectory()&&!parent.mkdirs())throw new IOException("Cannot create pack folder.");
                if(!file.getCanonicalPath().startsWith(dir.getCanonicalPath()+File.separator))throw new IOException("Unsafe package path.");
                try(OutputStream out=new FileOutputStream(file)){int n;while((n=in.read(buf))!=-1){total+=n;if(total>meta.required)throw new IOException("Package archive exceeds storage limit.");out.write(buf,0,n);}}
                if(name.startsWith("pool/"))debs++;
                in.closeEntry();
            }
        }
        if(debs!=meta.packages||!names.contains("manifest.tsv"))
            throw new IOException("Offline pack incomplete.");
        if(!zip.delete())throw new IOException("Cannot clear temporary archive.");
        // Each .deb matches the digest and size in the authenticated upstream snapshot
        // embedded in the signed APK. No repository trust setting is weakened.
        HashSet<String> checked=new HashSet<>();
        try(BufferedReader in=new BufferedReader(new InputStreamReader(new FileInputStream(new File(dir,"manifest.tsv")),StandardCharsets.US_ASCII))){
            if(!"Package\tVersion\tArchitecture\tKaliRepositoryPath\tBytes\tSHA256".equals(in.readLine()))throw new IOException("Invalid pack manifest.");
            String l;while((l=in.readLine())!=null){
                String[] f=l.split("\t",-1);
                if(f.length!=6||!f[0].matches("[a-z0-9][a-z0-9+.-]*")||!Arrays.asList(meta.arch,"all").contains(f[2])||!f[5].matches("[0-9a-f]{64}")||!checked.add(f[5]))throw new IOException("Invalid pack package record.");
                File deb=new File(dir,"pool/"+f[5]+".deb");
                if(!deb.isFile()||deb.length()!=Long.parseLong(f[4]))throw new IOException("Pack package length mismatch.");
                md.reset();try(InputStream bin=new FileInputStream(deb)){int n;while((n=bin.read(buf))!=-1)md.update(buf,0,n);}
                if(!hex(md.digest()).equals(f[5]))throw new IOException("Pack package checksum mismatch.");
            }
        }
        if(checked.size()!=debs)throw new IOException("Pack package manifest mismatch.");
        for(String n:new String[]{"lists/partial","cache/archives/partial","empty-sources"})if(!new File(dir,n).mkdirs())throw new IOException("Cannot prepare APT directories.");
        if(!new File(dir,"sources.list").createNewFile())throw new IOException("Cannot create empty source list.");
    }
    static String[] apt(File dir,boolean simulate)throws IOException{
        ArrayList<String> a=new ArrayList<>(Arrays.asList("/usr/bin/env","DEBIAN_FRONTEND=noninteractive","/usr/bin/apt-get",
            "-o","Dir::Etc::sourcelist="+MOUNT+"/sources.list",
            "-o","Dir::Etc::sourceparts="+MOUNT+"/empty-sources",
            "-o","Dir::State::lists="+MOUNT+"/lists",
            "-o","Dir::Cache::archives="+MOUNT+"/cache/archives",
            "-o","Dir::Cache::pkgcache=","-o","Dir::Cache::srcpkgcache=",
            "-o","APT::Get::allow-Downgrades=false","--no-install-recommends","--no-remove","--no-download"));
        if(simulate)a.add("-s");else Collections.addAll(a,"-y","-o","Dpkg::Options::=--force-confold");
        a.add("install");
        File[] debs=new File(dir,"pool").listFiles();
        if(debs==null||debs.length==0)throw new IOException("No verified package files.");
        Arrays.sort(debs,Comparator.comparing(File::getName));
        for(File f:debs){if(!allowed("pool/"+f.getName())||!f.isFile())throw new IOException("Invalid local package.");a.add(MOUNT+"/pool/"+f.getName());}
        return a.toArray(new String[0]);
    }
}
