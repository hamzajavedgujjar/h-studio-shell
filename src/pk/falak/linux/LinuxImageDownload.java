package pk.falak.linux;

import java.io.*;
import java.net.*;
import java.security.MessageDigest;
import java.util.function.LongConsumer;
import javax.net.ssl.HttpsURLConnection;

/** Installs one fixed, digest-pinned Linux image; never follows a redirect. */
final class LinuxImageDownload {
    private static final long MAX_BYTES=300_000_000L;
    static URL endpoint(String raw)throws IOException {
        try {
            URI u=new URI(raw);
            if(!"https".equals(u.getScheme())||!"kali.download".equals(u.getHost())||u.getRawUserInfo()!=null||
               (u.getPort()!=-1&&u.getPort()!=443)||u.getRawQuery()!=null||u.getRawFragment()!=null||
               u.getRawPath()==null||!u.getRawPath().matches(
                   "/nethunter-images/kali-2026[.]3/rootfs/kali-nethunter-rootfs-minimal-(armhf|arm64)[.]tar[.]xz")||
               !u.normalize().equals(u))
                throw new IOException("Linux download is not configured for this build.");
            return u.toURL();
        } catch(URISyntaxException | NullPointerException e) {
            throw new IOException("Linux download is not configured for this build.");
        }
    }
    static void fetch(String url,String sha,File target,LongConsumer progress)throws Exception {
        URL endpoint=endpoint(url);
        HttpsURLConnection c=(HttpsURLConnection)endpoint.openConnection();
        c.setInstanceFollowRedirects(false);
        c.setConnectTimeout(15_000);
        c.setReadTimeout(25_000);
        c.setUseCaches(false);
        c.setRequestProperty("Accept-Encoding","identity");
        try {
            if(c.getResponseCode()!=200)throw new IOException("Linux download unavailable. Try again.");
            String enc=c.getContentEncoding();
            if(enc!=null&&!"identity".equalsIgnoreCase(enc))throw new IOException("Unexpected download format.");
            long length=c.getContentLengthLong();
            try(InputStream in=c.getInputStream()){
                store(in,length,sha,target,progress);
            }
        } finally {c.disconnect();}
    }
    static void store(InputStream input,long length,String sha,File target,LongConsumer progress)throws Exception {
        if(length==0||length>MAX_BYTES||sha==null||!sha.matches("[0-9a-f]{64}"))
            throw new IOException("Invalid Linux download metadata.");
        if(target.exists())throw new IOException("Linux download is already staged.");
        File temp=File.createTempFile("linux-image-",".part",target.getParentFile());
        try {
            MessageDigest md=MessageDigest.getInstance("SHA-256");
            long total=0; byte[] buf=new byte[64*1024];
            try(FileOutputStream out=new FileOutputStream(temp)){
                int n;
                while((n=input.read(buf))!=-1){
                    if(Thread.currentThread().isInterrupted())throw new InterruptedIOException("Linux download interrupted.");
                    if(n==0)continue;
                    total+=n;
                    if(total>MAX_BYTES||(length>=0&&total>length))throw new IOException("Linux download is too large.");
                    md.update(buf,0,n);out.write(buf,0,n);
                    progress.accept(total);
                }
                if(total==0||(length>=0&&total!=length)||!hex(md.digest()).equals(sha))
                    throw new IOException("Linux download was incomplete or failed verification. Try again.");
                out.getFD().sync();
            }
            if(target.exists()||!temp.renameTo(target))throw new IOException("Could not stage the Linux image.");
        } finally {if(temp.exists())temp.delete();}
    }
    private static String hex(byte[] bytes){
        final char[] alphabet="0123456789abcdef".toCharArray(),result=new char[bytes.length*2];
        for(int i=0;i<bytes.length;i++){result[i*2]=alphabet[(bytes[i]&255)>>>4];result[i*2+1]=alphabet[bytes[i]&15];}
        return new String(result);
    }
}
