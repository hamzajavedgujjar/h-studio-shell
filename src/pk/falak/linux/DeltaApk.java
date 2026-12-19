package pk.falak.linux;

import java.io.*;
import java.net.*;
import java.security.MessageDigest;

/** Reuses the byte-identical stored Linux image from an installed signed APK.
 * All other bytes come from exact HTTPS ranges of the new signed APK. */
final class DeltaApk {
    final long baseSize, baseOffset, targetOffset, length, targetSize, downloadBytes;
    final String baseSha;
    DeltaApk(long bs,long bo,long to,long len,long ts,String sha,long bytes) throws IOException {
        if(bs<1||ts<1||bo<0||to<0||len<1||bo>bs||len>bs-bo||to>ts||len>ts-to||
            bytes!=ts-len||bytes<1||bytes>=ts||sha==null||!sha.matches("[a-f0-9]{64}"))
            throw new IOException("Invalid incremental update.");
        baseSize=bs;baseOffset=bo;targetOffset=to;length=len;targetSize=ts;baseSha=sha;downloadBytes=bytes;
    }
    interface Status { void check() throws IOException; void transferred(long count); }
    static String sha(File file)throws Exception{
        MessageDigest digest=MessageDigest.getInstance("SHA-256");
        try(InputStream in=new FileInputStream(file)){byte[] b=new byte[65536];int n;while((n=in.read(b))>0)digest.update(b,0,n);}
        return hex(digest.digest());
    }
    static String hex(byte[] bytes){
        char[] chars="0123456789abcdef".toCharArray();StringBuilder out=new StringBuilder(bytes.length*2);
        for(byte b:bytes){out.append(chars[(b&255)>>>4]);out.append(chars[b&15]);}return out.toString();
    }
    boolean matches(File base)throws Exception{return base.isFile()&&base.length()==baseSize&&baseSha.equals(sha(base));}
    void reconstruct(File base,File result,String url,String targetSha,Status status)throws Exception{
        if(!matches(base))throw new IOException("Installed APK does not match the incremental update.");
        MessageDigest digest=MessageDigest.getInstance("SHA-256");
        try(FileOutputStream out=new FileOutputStream(result);RandomAccessFile old=new RandomAccessFile(base,"r")){
            range(url,0,targetOffset,out,digest,status,0);
            old.seek(baseOffset);byte[] buf=new byte[65536];long left=length;
            while(left>0){status.check();int n=old.read(buf,0,(int)Math.min(left,buf.length));if(n<=0)throw new EOFException("Installed APK is incomplete.");out.write(buf,0,n);digest.update(buf,0,n);left-=n;}
            range(url,targetOffset+length,targetSize-targetOffset-length,out,digest,status,targetOffset);
            out.getFD().sync();
        }
        if(result.length()!=targetSize||!hex(digest.digest()).equals(targetSha))throw new IOException("Incremental update did not match the signed APK.");
    }
    private void range(String url,long start,long count,FileOutputStream out,MessageDigest digest,Status status,long done)throws Exception{
        if(count==0)return;
        status.check(); if(!ReleaseNetworkSafety.officialDownload(url))throw new IOException("Invalid update download URL.");
        HttpURLConnection conn=(HttpURLConnection)new URL(url).openConnection();
        conn.setInstanceFollowRedirects(false);conn.setConnectTimeout(15000);conn.setReadTimeout(60000);conn.setUseCaches(false);
        conn.setRequestProperty("Range","bytes="+start+"-"+(start+count-1));
        conn.setRequestProperty("Accept-Encoding","identity");
        try{
            if(conn.getResponseCode()!=206||!("bytes "+start+"-"+(start+count-1)+"/"+targetSize).equals(conn.getHeaderField("Content-Range")))
                throw new IOException("Server did not provide the requested update range.");
            long left=count;byte[] b=new byte[65536];
            try(InputStream in=conn.getInputStream()){
                while(left>0){status.check();int n=in.read(b,0,(int)Math.min(left,b.length));if(n<=0)throw new EOFException("Update range ended early.");out.write(b,0,n);digest.update(b,0,n);left-=n;status.transferred(done+count-left);}
                if(in.read()!=-1)throw new IOException("Unexpected data in update range.");
            }
        }finally{conn.disconnect();}
    }
}
