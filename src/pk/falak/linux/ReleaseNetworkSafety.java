package pk.falak.linux;

import java.io.*;
import java.net.*;
import java.nio.ByteBuffer;
import java.nio.charset.*;
import java.util.regex.Pattern;

/** Small, pure helpers for official access and update service responses.
 * No network calls or device fingerprinting occur here. */
final class ReleaseNetworkSafety {
    static final String ORIGIN="https://hamza-support-desk-demo.reflectiveburl64.chatgpt.site";
    private static final String HOST="hamza-support-desk-demo.reflectiveburl64.chatgpt.site";
    private static final Pattern DOWNLOAD=Pattern.compile("/download/[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");
    static boolean officialDownload(String url){
        if(url==null||url.length()>256)return false;
        try{
            URI uri=new URI(url);
            return "https".equals(uri.getScheme())&&HOST.equalsIgnoreCase(uri.getHost())&&uri.getPort()==-1&&uri.getRawUserInfo()==null&&uri.getRawQuery()==null&&uri.getRawFragment()==null&&DOWNLOAD.matcher(uri.getRawPath()).matches();
        }catch(Exception ignored){return false;}
    }
    /** Respect numeric retry advice within a finite UI delay; never a permanent lockout. */
    static long retryDelayMillis(int status,String value){
        if(status!=429&&status!=503)return 0;
        long seconds=30;
        if(value!=null&&value.length()<=16&&value.matches("[0-9]+")){
            try{seconds=Long.parseLong(value);}catch(NumberFormatException ignored){}
        }
        return Math.max(3,Math.min(seconds,120))*1000L;
    }
    /** Stop oversized, non-UTF-8 and trickle-fed JSON before parsing it. Socket
     * connect/read timeouts are configured by the caller as a separate bound. */
    static String readUtf8(InputStream source,int max,long millis)throws IOException{
        if(source==null||max<1||max>131072||millis<1)throw new IOException("Invalid response.");
        long start=System.nanoTime();
        try(InputStream in=source;ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] b=new byte[Math.min(4096,max)];int n;
            while((n=in.read(b))!=-1){
                if(System.nanoTime()-start>=millis*1_000_000L)throw new IOException("Response timed out.");
                if(n==0)continue;
                if(n>max-out.size())throw new IOException("Response too large.");
                out.write(b,0,n);
            }
            if(System.nanoTime()-start>=millis*1_000_000L)throw new IOException("Response timed out.");
            return StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(out.toByteArray())).toString();
        }
    }
}
