package pk.falak.linux;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import javax.crypto.Cipher;
import javax.crypto.spec.SecretKeySpec;

/** Minimal bounded RFB 3.8 VNCAuth client for the user's own localhost desktop only.
 * No external hosts, no clipboard sync, no saved passwords, no unauthenticated mode. */
final class LocalRfb implements Closeable {
    static final int MAX_WIDTH=1600,MAX_HEIGHT=1200,MAX_CLIP=65536;
    interface Listener{void frame(int w,int h,int[] pixels);void state(String text);}
    final int port;final Listener listener;
    volatile boolean connected,closed;volatile Socket socket;
    DataInputStream in;DataOutputStream out;int width,height;int[] pixels;
    LocalRfb(int port,Listener listener){if(port<1||port>65535)throw new IllegalArgumentException();this.port=port;this.listener=listener;}
    static byte reverse(byte b){int v=b&255,r=0;for(int i=0;i<8;i++){r=r<<1|(v&1);v>>>=1;}return (byte)r;}
    static byte[] challenge(char[] pwd,byte[] challenge)throws Exception{
        if(challenge.length!=16||pwd.length<1||pwd.length>8)throw new IOException("VNC password must be 1–8 ASCII characters.");
        byte[] k=new byte[8];
        for(int i=0;i<pwd.length;i++){if(pwd[i]<32||pwd[i]>126)throw new IOException("Use ASCII VNC password.");k[i]=reverse((byte)pwd[i]);}
        try{Cipher cipher=Cipher.getInstance("DES/ECB/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,new SecretKeySpec(k,"DES"));return cipher.doFinal(challenge);}
        finally{Arrays.fill(k,(byte)0);}
    }
    static boolean dimensions(int w,int h){return w>0&&h>0&&w<=MAX_WIDTH&&h<=MAX_HEIGHT;}
    void run(char[] password){
        try{
            if(closed)return;
            Socket s=new Socket();socket=s;
            s.connect(new InetSocketAddress(InetAddress.getByAddress(new byte[]{127,0,0,1}),port),2500);
            s.setSoTimeout(10000);s.setTcpNoDelay(true);
            in=new DataInputStream(new BufferedInputStream(s.getInputStream()));out=new DataOutputStream(new BufferedOutputStream(s.getOutputStream()));
            byte[] version=new byte[12];in.readFully(version);
            if(!"RFB 003.008\n".equals(new String(version,StandardCharsets.US_ASCII)))throw new IOException("Server does not support RFB 3.8.");
            out.write(version);out.flush();
            int n=in.readUnsignedByte();if(n==0||n>32)throw new IOException("Server refused connection.");
            boolean auth=false;for(int i=0;i<n;i++)if(in.readUnsignedByte()==2)auth=true;
            if(!auth)throw new IOException("Local VNC password authentication is required.");
            out.writeByte(2);out.flush();
            byte[] nonce=new byte[16];in.readFully(nonce);byte[] response=challenge(password,nonce);Arrays.fill(password,'\0');
            try{out.write(response);out.flush();}finally{Arrays.fill(response,(byte)0);Arrays.fill(nonce,(byte)0);}
            if(in.readInt()!=0)throw new IOException("VNC password not accepted.");
            out.writeByte(1);out.flush();
            width=in.readUnsignedShort();height=in.readUnsignedShort();if(!dimensions(width,height))throw new IOException("Desktop resolution exceeds 1600 × 1200. Change server geometry.");
            byte[] format=new byte[16];in.readFully(format);skip(in,in.readInt(),4096);
            pixels=new int[width*height];
            // RGBA-like little-endian B,G,R,unused true color.
            out.writeByte(0);out.write(new byte[3]);out.writeByte(32);out.writeByte(24);out.writeByte(0);out.writeByte(1);
            out.writeShort(255);out.writeShort(255);out.writeShort(255);out.writeByte(16);out.writeByte(8);out.writeByte(0);out.write(new byte[3]);
            out.writeByte(2);out.writeByte(0);out.writeShort(1);out.writeInt(0);out.flush();
            connected=true;listener.state("Local desktop connected");s.setSoTimeout(0);request(false);
            while(!closed){
                int type=in.readUnsignedByte();
                if(type==0){in.readUnsignedByte();int count=in.readUnsignedShort();if(count>512)throw new IOException("Too many framebuffer rectangles.");
                    for(int r=0;r<count;r++){
                        int x=in.readUnsignedShort(),y=in.readUnsignedShort(),w=in.readUnsignedShort(),h=in.readUnsignedShort(),encoding=in.readInt();
                        if(encoding!=0||w<1||h<1||x+w>width||y+h>height)throw new IOException("Unsupported framebuffer encoding or bounds.");
                        byte[] row=new byte[w*4];
                        for(int yy=y;yy<y+h;yy++){in.readFully(row);for(int xx=0;xx<w;xx++){int p=xx*4;pixels[yy*width+x+xx]=0xff000000|((row[p+2]&255)<<16)|((row[p+1]&255)<<8)|(row[p]&255);}}
                    }
                    listener.frame(width,height,pixels.clone());Thread.sleep(100);request(true);
                }else if(type==2){/* bell ignored */}
                else if(type==3){in.readUnsignedByte();in.readUnsignedShort();skip(in,in.readInt(),MAX_CLIP);}
                else throw new IOException("Unsupported RFB server message.");
            }
        }catch(Exception e){if(!closed)listener.state(e instanceof IOException&&e.getMessage()!=null?e.getMessage():"Local desktop connection ended.");}
        finally{Arrays.fill(password,'\0');close();}
    }
    static void skip(DataInputStream in,int length,int max)throws IOException{
        if(length<0||length>max)throw new IOException("Server message too large.");
        byte[] b=new byte[Math.min(4096,Math.max(1,length))];while(length>0){int n=Math.min(length,b.length);in.readFully(b,0,n);length-=n;}
    }
    synchronized void request(boolean incremental)throws IOException{
        if(closed||out==null)return;out.writeByte(3);out.writeByte(incremental?1:0);out.writeShort(0);out.writeShort(0);out.writeShort(width);out.writeShort(height);out.flush();
    }
    synchronized void pointer(int x,int y,boolean down){
        if(!connected||closed||out==null)return;
        try{out.writeByte(5);out.writeByte(down?1:0);out.writeShort(Math.max(0,Math.min(width-1,x)));out.writeShort(Math.max(0,Math.min(height-1,y)));out.flush();}
        catch(IOException e){close();}
    }
    synchronized void key(int keysym){
        if(!connected||closed||out==null)return;
        try{for(int d=1;d>=0;d--){out.writeByte(4);out.writeByte(d);out.writeShort(0);out.writeInt(keysym);}out.flush();}catch(IOException e){close();}
    }
    @Override public void close(){closed=true;connected=false;Socket s=socket;if(s!=null)try{s.close();}catch(IOException ignored){}}
}
