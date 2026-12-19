package pk.falak.linux;

import java.io.*;
import java.util.*;
import java.util.zip.*;

/** Bounds untrusted archive and project operations to an explicit local root. */
final class AdvancedFilesSafe {
    static final long MAX_FILE=256L*1024*1024, MAX_TOTAL=1024L*1024*1024;
    static final int MAX_ENTRIES=10000, MAX_DEPTH=32;
    static final long MAX_ZIP_INPUT=MAX_TOTAL+64L*1024*1024;
    static final class LimitedInput extends FilterInputStream {
        long seen;
        LimitedInput(InputStream in){super(in);}
        void charge(long n)throws IOException{if(n>0&&(seen+=n)>MAX_ZIP_INPUT)throw new IOException("ZIP input exceeds size limit.");}
        @Override public int read()throws IOException{int value=in.read();if(value!=-1)charge(1);return value;}
        @Override public int read(byte[] b,int off,int len)throws IOException{int n=in.read(b,off,len);charge(n);return n;}
        @Override public long skip(long n)throws IOException{long count=in.skip(n);charge(count);return count;}
    }
    static final class Budget {
        long total; int entries;
        void entry() throws IOException { if(++entries>MAX_ENTRIES)throw new IOException("Too many entries."); }
        void bytes(int n)throws IOException{total+=n;if(total>MAX_TOTAL)throw new IOException("One GB operation limit exceeded.");}
    }
    static String name(String n)throws IOException{
        if(n==null||n.isEmpty()||n.length()>180||n.equals(".")||n.equals("..")||n.indexOf('/')>=0||n.indexOf('\\')>=0||n.indexOf(':')>=0)throw new IOException("Enter a single valid name.");
        for(int i=0;i<n.length();i++)if(Character.isISOControl(n.charAt(i)))throw new IOException("Control characters are not allowed.");
        if(sensitive(n))throw new IOException("Hidden or credential-related names are excluded from projects.");
        return n;
    }
    static boolean sensitive(String n){
        String s=n.toLowerCase(Locale.ROOT);
        return s.startsWith(".")||s.contains("secret")||s.contains("credential")||s.contains("password")||s.contains("keystore")||s.contains("private_key")||s.equals("id_rsa")||s.equals("id_ed25519")||s.equals("id_dsa")||s.endsWith(".pem")||s.endsWith(".key")||s.endsWith(".p12")||s.endsWith(".jks")||s.endsWith(".kdbx")||s.endsWith(".conf")||s.endsWith(".ovpn");
    }
    static File checked(File base,File p)throws IOException{
        File b=base.getAbsoluteFile(), f=p.getAbsoluteFile();
        if(!b.equals(b.getCanonicalFile())||!f.equals(f.getCanonicalFile())||!(f.equals(b)||f.getPath().startsWith(b.getPath()+File.separator)))throw new IOException("Linked or external paths are not allowed.");
        if(!f.equals(b)){
            String rel=f.getPath().substring(b.getPath().length()+1);
            String[] parts=rel.split("/",-1);if(parts.length>MAX_DEPTH)throw new IOException("Path too deep.");
            for(String s:parts)name(s);
        }
        return f;
    }
    static File child(File base,File parent,String n)throws IOException {return checked(base,new File(checked(base,parent),name(n)));}
    static File fresh(File base,File parent,String n,boolean dir)throws IOException{
        File f=child(base,parent,n); if(f.exists()||!(dir?f.mkdir():f.createNewFile()))throw new IOException("Name already exists or cannot create.");return f;
    }
    static long transfer(InputStream in,OutputStream out,Budget b,long limit)throws IOException{
        byte[] buf=new byte[32768];long count=0; int n;
        while((n=in.read(buf))!=-1){if(n==0)continue;count+=n;if(count>limit)throw new IOException("File exceeds size limit.");b.bytes(n);if(out!=null)out.write(buf,0,n);}
        return count;
    }
    static File[] list(File base,File dir)throws IOException{
        File[] files=checked(base,dir).listFiles();if(files==null)throw new IOException("Cannot read folder.");
        Arrays.sort(files,(x,y)->x.getName().compareToIgnoreCase(y.getName()));
        ArrayList<File> good=new ArrayList<>();
        for(File f:files){try{File c=checked(base,f);if(c.isDirectory()||c.isFile())good.add(c);}catch(IOException ignored){}}
        return good.toArray(new File[0]);
    }
    static void copy(File base,File source,File target,Budget b)throws IOException{
        source=checked(base,source); target=checked(base,target); b.entry();
        if(source.isDirectory()){
            if(target.getPath().startsWith(source.getPath()+File.separator)||!target.mkdir())throw new IOException("Cannot create destination.");
            try{for(File f:list(base,source))copy(base,f,child(base,target,f.getName()),b);}
            catch(IOException e){erase(base,target);throw e;}
        }else if(source.isFile()){
            if(!target.createNewFile())throw new IOException("Destination exists.");
            try(InputStream in=new FileInputStream(source);OutputStream out=new FileOutputStream(target)){transfer(in,out,b,MAX_FILE);}
            catch(IOException e){target.delete();throw e;}
        }else throw new IOException("Unsupported source.");
    }
    // Only called on freshly-created operation output, never on user-selected existing files.
    static void erase(File base,File target){
        try{File f=checked(base,target);if(f.equals(base))return;if(f.isDirectory()){for(File p:list(base,f))erase(base,p);}f.delete();}catch(IOException ignored){}
    }
    static void archive(File base,File project,OutputStream out)throws IOException{
        project=checked(base,project);if(!project.isDirectory()||project.equals(base))throw new IOException("Choose a project.");
        try(ZipOutputStream zip=new ZipOutputStream(out)){Budget budget=new Budget();for(File f:list(base,project))pack(base,f,f.getName(),zip,budget);}
    }
    static void pack(File base,File f,String rel,ZipOutputStream z,Budget b)throws IOException{
        f=checked(base,f);b.entry();
        if(f.isDirectory()){
            z.putNextEntry(new ZipEntry(rel+"/"));z.closeEntry();
            for(File c:list(base,f))pack(base,c,rel+"/"+c.getName(),z,b);
        }else if(f.isFile()){
            z.putNextEntry(new ZipEntry(rel));
            try(InputStream in=new FileInputStream(f)){transfer(in,z,b,MAX_FILE);}
            z.closeEntry();
        }
    }
    static String path(String raw)throws IOException{
        if(raw==null||raw.isEmpty()||raw.length()>4096)throw new IOException("Invalid archive path.");
        String s=raw.endsWith("/")?raw.substring(0,raw.length()-1):raw;
        String[] parts=s.split("/",-1);if(parts.length>MAX_DEPTH)throw new IOException("Archive path too deep.");
        for(String p:parts)name(p);return s;
    }
    static List<String> unpack(File base,File target,InputStream input)throws IOException{
        if(target!=null){checked(base,target);if(!target.isDirectory()||target.equals(base)||target.list()==null||target.list().length!=0)throw new IOException("Restore requires an empty new folder.");}
        ArrayList<String> preview=new ArrayList<>(); HashSet<String> entries=new HashSet<>(); HashSet<String> filePaths=new HashSet<>(); HashSet<String> dirs=new HashSet<>(); Budget b=new Budget();
        try(ZipInputStream z=new ZipInputStream(new BufferedInputStream(new LimitedInput(input)))){
            ZipEntry e;while((e=z.getNextEntry())!=null){
                b.entry();String p=path(e.getName());if(!entries.add(p))throw new IOException("Duplicate archive entry.");
                String[] parts=p.split("/");String prefix="";for(int i=0;i<parts.length-1;i++){prefix+=(i==0?"":"/")+parts[i];if(filePaths.contains(prefix))throw new IOException("Archive file/folder conflict.");dirs.add(prefix);}
                if(e.isDirectory()){if(filePaths.contains(p))throw new IOException("Archive file/folder conflict.");dirs.add(p);}else{if(dirs.contains(p))throw new IOException("Archive file/folder conflict.");filePaths.add(p);}
                if(preview.size()<100)preview.add(p+(e.isDirectory()?"/":""));
                if(target!=null){
                    File f=target;for(int i=0;i<parts.length;i++){f=child(base,f,parts[i]);if(i<parts.length-1||e.isDirectory()){if(!f.isDirectory()&&!f.mkdir())throw new IOException("Cannot create archive folder.");}}
                    if(!e.isDirectory()){
                        if(!f.createNewFile())throw new IOException("Restore destination already exists.");
                        try(OutputStream out=new FileOutputStream(f)){transfer(z,out,b,MAX_FILE);}
                    }else if(transfer(z,null,b,MAX_FILE)!=0)throw new IOException("Directory contains unexpected payload.");
                }else{long n=transfer(z,null,b,MAX_FILE);if(e.isDirectory()&&n!=0)throw new IOException("Directory contains unexpected payload.");}
                z.closeEntry();
            }
        }
        if(b.entries==0)throw new IOException("Archive empty or not a ZIP.");
        preview.add(b.entries+" entries · "+b.total+" bytes uncompressed");
        return preview;
    }
    static long usage(File base,File f,Budget b)throws IOException{
        f=checked(base,f);b.entry();long n=0;
        if(f.isDirectory()){for(File c:list(base,f))n+=usage(base,c,b);}else n=f.length();return n;
    }
}
