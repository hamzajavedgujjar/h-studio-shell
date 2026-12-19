package pk.falak.linux;

import java.io.*;
import java.security.*;
import java.util.Locale;

/** Bounded, streaming local-file metadata only: packet payloads are never interpreted. */
final class LocalAuditData {
    static final long LIMIT=64L*1024*1024;
    static final long TIME_NANOS=30_000_000_000L;
    static String hex(byte[] b,int n){StringBuilder s=new StringBuilder(n*2);for(int i=0;i<n;i++){int v=b[i]&255;s.append("0123456789abcdef".charAt(v>>>4)).append("0123456789abcdef".charAt(v&15));}return s.toString();}
    static void deadline(long end)throws IOException{if(Thread.currentThread().isInterrupted()||System.nanoTime()-end>=0)throw new IOException("Analysis cancelled or timed out.");}
    static final class Result {
        long size; String sha256,sha512,type,header,capture; double entropy;
        String report(){return "Length: "+size+" bytes\nType (signature): "+type+"\nEntropy: "+String.format(Locale.US,"%.3f",entropy)+" bits/byte\nSHA-256: "+sha256+"\nSHA-512: "+sha512+(capture.isEmpty()?"":"\n"+capture);}
        String compare(String expected){String x=expected.trim().toLowerCase(Locale.ROOT);if(!x.matches("[a-f0-9]{64}|[a-f0-9]{128}"))return "Enter a complete SHA-256 (64 hex) or SHA-512 (128 hex) digest.";return MessageDigest.isEqual(x.getBytes(java.nio.charset.StandardCharsets.US_ASCII),(x.length()==64?sha256:sha512).getBytes(java.nio.charset.StandardCharsets.US_ASCII))?"Digest matches.":"Digest does not match.";}
    }
    static Result inspect(InputStream in)throws IOException, GeneralSecurityException {
        long end=System.nanoTime()+TIME_NANOS;MessageDigest d256=MessageDigest.getInstance("SHA-256"),d512=MessageDigest.getInstance("SHA-512");
        byte[] buf=new byte[32768],header=new byte[24];long[] histogram=new long[256];int front=0,n;Pcap p=new Pcap();Result r=new Result();
        while((n=in.read(buf))!=-1){
            deadline(end);if(n==0)continue;if(r.size+n>LIMIT)throw new IOException("File exceeds 64 MiB limit.");
            d256.update(buf,0,n);d512.update(buf,0,n);
            for(int i=0;i<n;i++)histogram[buf[i]&255]++;
            int take=Math.min(header.length-front,n);System.arraycopy(buf,0,header,front,take);front+=take;r.size+=n;p.consume(buf,n);
        }
        deadline(end);r.sha256=hex(d256.digest(),32);r.sha512=hex(d512.digest(),64);
        r.header=hex(header,Math.min(front,16));r.type=type(header,front);r.capture=p.summary();
        for(long c:histogram)if(c>0){double v=(double)c/r.size;r.entropy-=v*Math.log(v)/Math.log(2);}
        return r;
    }
    static String type(byte[] b,int n){String h=hex(b,Math.min(n,8));if(h.startsWith("89504e470d0a1a0a"))return "PNG image";if(h.startsWith("ffd8ff"))return "JPEG image";if(h.startsWith("255044462d"))return "PDF";if(h.startsWith("504b0304")||h.startsWith("504b0506"))return "ZIP container";if(h.startsWith("7f454c46"))return "ELF executable";if(h.startsWith("1f8b"))return "GZIP";if(h.startsWith("0a0d0d0a"))return "PCAPNG (summary unsupported)";if(Pcap.magic(h))return "Classic PCAP";return "Unknown / no recognized signature";}
    static final class Pcap {
        byte[] global=new byte[24],record=new byte[16];int g=0,head=0;long remaining=0,count=0,bytes=0;boolean classic,invalid,little;long snap,link;
        static boolean magic(String h){return h.startsWith("a1b2c3d4")||h.startsWith("d4c3b2a1")||h.startsWith("a1b23c4d")||h.startsWith("4d3cb2a1");}
        long u(byte[] b,int i){long v=0;for(int j=0;j<4;j++)v=(v<<8)|(b[i+(little?3-j:j)]&255);return v;}
        int s(byte[] b,int i){return little?(b[i]&255)|((b[i+1]&255)<<8):((b[i]&255)<<8)|(b[i+1]&255);}
        void consume(byte[] b,int n){
            if(invalid||(g==24&&!classic))return;
            int i=0;
            if(g<24){int t=Math.min(24-g,n);System.arraycopy(b,0,global,g,t);g+=t;i=t;if(g<24)return;String m=hex(global,4);classic=magic(m);if(!classic)return;little=m.equals("d4c3b2a1")||m.equals("4d3cb2a1");snap=u(global,16);link=u(global,20);if(s(global,4)!=2||s(global,6)!=4||snap<1||snap>LIMIT){invalid=true;return;}}
            while(i<n){
                if(remaining>0){int t=(int)Math.min(n-i,remaining);remaining-=t;i+=t;if(remaining==0)count++;continue;}
                int t=Math.min(16-head,n-i);System.arraycopy(b,i,record,head,t);head+=t;i+=t;if(head==16){head=0;remaining=u(record,8);long original=u(record,12);if(remaining>snap||remaining>original||count>=4_000_000){invalid=true;return;}bytes+=remaining;if(remaining==0)count++;}
            }
        }
        String summary(){if(g<24){return g>=4&&magic(hex(global,4))?"PCAP: incomplete global header.":"";}if(!classic)return "";if(invalid||remaining!=0||head!=0)return "PCAP: malformed or truncated capture. No packet summary reported.";return "PCAP summary (headers only): "+count+" packet records · "+bytes+" captured bytes · snap length "+snap+" · link type "+link+". No packet content inspected.";}
    }
}
