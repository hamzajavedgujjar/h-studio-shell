package pk.falak.linux;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.GZIPOutputStream;
import org.apache.commons.compress.archivers.tar.TarArchiveEntry;
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream;
import org.tukaani.xz.XZInputStream;

/** Normalizes the already verified upstream rootfs for the app's private extractor. */
final class OfficialRootfs {
    private static final long MAX_TOTAL=1_050_000_000L;
    private static final int MAX_FILE=512*1024*1024;
    private static final int MAX_RECORDS=100_000;
    private final OutputStream out;
    private final Set<String> dirs=new HashSet<>(), files=new HashSet<>(), reserved=new HashSet<>();
    private final Map<String,String> hard=new LinkedHashMap<>(), syms=new LinkedHashMap<>();
    private int count;
    private long total;
    private OfficialRootfs(OutputStream out){this.out=out;}

    static int convert(File input,File output,String arch)throws IOException {
        if(!"armhf".equals(arch)&&!"arm64".equals(arch))throw new IOException("Unknown Linux architecture.");
        if(!output.createNewFile())throw new IOException("Linux output already exists.");
        boolean ok=false;
        try{
            int result;
            try(InputStream raw=new BufferedInputStream(new FileInputStream(input),65536);
                TarArchiveInputStream tar=new TarArchiveInputStream(new XZInputStream(raw,73728),"UTF-8");
                GZIPOutputStream gz=new FastGzip(new FileOutputStream(output))){
                result=new OfficialRootfs(gz).convert(tar,arch);
            }
            ok=true;
            return result;
        }finally{if(!ok)output.delete();}
    }
    private static final class FastGzip extends GZIPOutputStream {
        FastGzip(OutputStream out)throws IOException {super(out,65536);def.setLevel(1);}
    }
    private int convert(TarArchiveInputStream in,String arch)throws IOException {
        out.write(bytes("FALAK01\n"));
        final String root="kali-"+arch;
        byte[] buffer=new byte[65536];
        TarArchiveEntry entry;int entries=0;
        while((entry=in.getNextEntry())!=null){
            if(++entries>MAX_RECORDS||Thread.currentThread().isInterrupted())throw new IOException("Linux setup interrupted or archive too large.");
            String path=relative(entry.getName(),root);
            if(path.isEmpty()||skip(path))continue;
            if(entry.isDirectory()){directory(path);continue;}
            directory(parent(path));
            if(dirs.contains(path)||!reserved.add(path))throw new IOException("Duplicate Linux archive path.");
            if(entry.isSymbolicLink()){syms.put(path,entry.getLinkName());}
            else if(entry.isLink()){hard.put(path,relative(entry.getLinkName(),root));}
            else if(entry.isFile()&&!entry.isSparse()){
                long size=entry.getSize();
                if(size<0||size>MAX_FILE||total+size>MAX_TOTAL)throw new IOException("Linux archive too large.");
                header('f',path,entry.getMode(),(int)size);
                for(long left=size;left>0;){
                    int n=in.read(buffer,0,(int)Math.min(buffer.length,left));
                    if(n<=0)throw new EOFException("Incomplete Linux file.");
                    out.write(buffer,0,n);left-=n;
                }
                total+=size;files.add(path);
            }else throw new IOException("Unexpected Linux archive record.");
        }
        for(String dir:new String[]{"dev","dev/shm","proc","sys","tmp","run","root","etc/apt/apt.conf.d"})directory(dir);
        extra("etc/resolv.conf","# DNS is populated from Android at startup.\n",0644);
        extra("etc/apt/apt.conf.d/99falak","APT::Sandbox::User \"root\";\nAcquire::Languages \"none\";\n",0644);
        extra("usr/sbin/policy-rc.d","#!/bin/sh\nexit 101\n",0755);
        extra("etc/falak.bashrc","export TERM=xterm-256color LANG=C.UTF-8\n"
            +"export HISTFILE=/root/.bash_history HISTCONTROL=ignoreboth\n"
            +"shopt -s checkwinsize histappend\n"
            +"PS1='\\[\\033[1;36m\\]kali\\[\\033[0m\\] \\[\\033[1;34m\\]\\w\\[\\033[0m\\] \\$ '\n"
            +"alias ls='ls --color=auto'\nalias ll='ls -lah'\nprintf '\\033[1;36mKali GNU/Linux\\033[0m  "
            +("armhf".equals(arch)?"ARMhf":"ARM64")+"  /  NetHunter Minimal\\n'\n",0644);
        for(Map.Entry<String,String> link:hard.entrySet()){
            if(!files.contains(link.getValue()))throw new IOException("Invalid archived hard link.");
            link('h',link);files.add(link.getKey());
        }
        for(Map.Entry<String,String> link:syms.entrySet())link('s',link);
        out.write(new byte[9]);return count;
    }
    private void extra(String path,String contents,int mode)throws IOException{
        if(reserved.contains(path)||dirs.contains(path))return;
        directory(parent(path));byte[] data=bytes(contents);header('f',path,mode,data.length);out.write(data);
        reserved.add(path);files.add(path);
    }
    private void link(int kind,Map.Entry<String,String> link)throws IOException{
        String target=link.getValue();byte[] data=bytes(target);
        if(data.length==0||data.length>=2048||target.indexOf(0)>=0)throw new IOException("Invalid archived link.");
        header(kind,link.getKey(),0,data.length);out.write(data);
    }
    private void directory(String path)throws IOException{
        if(path.isEmpty()||dirs.contains(path))return;
        if(reserved.contains(path))throw new IOException("Linux archive path is not a directory.");
        directory(parent(path));header('d',path,0755,0);dirs.add(path);
    }
    private void header(int kind,String path,int mode,int len)throws IOException {
        byte[] data=bytes(path);
        if(++count>MAX_RECORDS||data.length<1||data.length>=1400)throw new IOException("Invalid Linux archive size.");
        int perm=mode&0777;
        out.write(new byte[]{(byte)kind,(byte)data.length,(byte)(data.length>>>8),(byte)perm,(byte)(perm>>>8),
            (byte)len,(byte)(len>>>8),(byte)(len>>>16),(byte)(len>>>24)});
        out.write(data);
    }
    private static String relative(String path,String root)throws IOException{
        while(path.startsWith("./"))path=path.substring(2);
        while(path.endsWith("/"))path=path.substring(0,path.length()-1);
        if(path.equals(root))return "";
        if(!path.startsWith(root+"/")||path.indexOf(0)>=0)throw new IOException("Invalid rootfs path.");
        String shortName=path.substring(root.length()+1);
        if(bytes(shortName).length>=1400)throw new IOException("Rootfs path too long.");
        for(String part:shortName.split("/",-1))
            if(part.isEmpty()||".".equals(part)||"..".equals(part)||bytes(part).length>255)throw new IOException("Invalid rootfs path.");
        return shortName;
    }
    private static String parent(String path){int n=path.lastIndexOf('/');return n<0?"":path.substring(0,n);}
    private static boolean skip(String path){
        int p=path.indexOf('/');String head=p<0?path:path.substring(0,p);
        return "dev".equals(head)||"sys".equals(head)||"proc".equals(head);
    }
    private static byte[] bytes(String s){return s.getBytes(StandardCharsets.UTF_8);}
}
