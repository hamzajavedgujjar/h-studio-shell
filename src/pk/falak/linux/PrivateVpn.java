package pk.falak.linux;

import android.content.Context;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.AtomicFile;
import com.wireguard.android.backend.GoBackend;
import com.wireguard.android.backend.Statistics;
import com.wireguard.android.backend.Tunnel;
import com.wireguard.config.Config;
import com.wireguard.config.Peer;
import com.wireguard.config.InetNetwork;
import com.wireguard.crypto.Key;
import java.io.*;
import java.security.KeyStore;
import java.util.Arrays;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** Only the standard userspace WireGuard backend. No proxy, shared account or server credentials. */
final class PrivateVpn {
    static final int MAX_PROFILE=65536;
    static final String KEY_ALIAS="hamza.kali.vpn.profile.v1";
    static final byte[] MAGIC={'K','V','P','1'};
    private static PrivateVpn instance;
    final Context context;
    final AtomicFile profile;
    final ExecutorService worker=Executors.newSingleThreadExecutor();
    private GoBackend backend;
    volatile boolean busy;
    volatile String message="";
    volatile Snapshot snapshot=new Snapshot(false,0,0,0,"");
    final Tunnel tunnel=new Tunnel(){
        @Override public String getName(){return "KaliVPN";}
        @Override public void onStateChange(Tunnel.State state){
            if(state==Tunnel.State.DOWN)snapshot=new Snapshot(false,0,0,0,snapshot.routes);
            else snapshot=new Snapshot(true,0,0,0,snapshot.routes);
        }
    };
    static synchronized PrivateVpn get(Context c){
        if(instance==null)instance=new PrivateVpn(c.getApplicationContext());
        return instance;
    }
    private PrivateVpn(Context c){
        context=c;profile=new AtomicFile(new File(c.getNoBackupFilesDir(),"wireguard-profile.enc"));
    }
    static class Snapshot {
        final boolean up;
        final long handshake,rx,tx;
        final String routes;
        Snapshot(boolean up,long hs,long rx,long tx,String routes){this.up=up;this.handshake=hs;this.rx=rx;this.tx=tx;this.routes=routes;}
        String status(){
            if(!up)return "VPN off";
            if(handshake<=0)return "Tunnel active · awaiting handshake";
            return "VPN on · handshake received";
        }
    }
    static byte[] boundedRead(InputStream in,int limit)throws IOException{
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        byte[] buf=new byte[4096];int n;
        while((n=in.read(buf))!=-1){if(out.size()+n>limit)throw new IOException("Profile too large");out.write(buf,0,n);}
        return out.toByteArray();
    }
    static Config parse(byte[] raw)throws Exception{
        if(raw.length==0||raw.length>MAX_PROFILE)throw new IOException("Invalid profile size");
        Config config=Config.parse(new ByteArrayInputStream(raw));
        if(config.getInterface().getAddresses().isEmpty()||config.getPeers().isEmpty())throw new IOException("Missing interface address or peer");
        for(Peer peer:config.getPeers())if(!peer.getEndpoint().isPresent()||peer.getAllowedIps().isEmpty())throw new IOException("Missing endpoint or routes");
        return config;
    }
    static String describeRoutes(Config config){
        boolean v4=false,v6=false;
        for(Peer p:config.getPeers())for(InetNetwork n:p.getAllowedIps()){
            if(n.getMask()==0){if(n.getAddress().getAddress().length==4)v4=true;else if(n.getAddress().getAddress().length==16)v6=true;}
        }
        boolean appLimited=!config.getInterface().getExcludedApplications().isEmpty()||!config.getInterface().getIncludedApplications().isEmpty();
        if(appLimited)return "Selected apps only · profile routes apply";
        if(v4&&v6)return "Full IPv4 + IPv6 routes";
        if(v4)return "IPv4 default route only · review IPv6";
        if(v6)return "IPv6 default route only · review IPv4";
        return "Split tunnel · only profile routes";
    }
    boolean hasProfile(){return profile.getBaseFile().isFile();}
    private KeyStore keyStore()throws Exception{KeyStore k=KeyStore.getInstance("AndroidKeyStore");k.load(null);return k;}
    private SecretKey key(boolean create)throws Exception{
        KeyStore k=keyStore();
        if(k.containsAlias(KEY_ALIAS))return (SecretKey)k.getKey(KEY_ALIAS,null);
        if(!create)throw new IOException("Missing profile key");
        KeyGenerator kg=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
        kg.init(new KeyGenParameterSpec.Builder(KEY_ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
           .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
           .setKeySize(256).setRandomizedEncryptionRequired(true).build());
        return kg.generateKey();
    }
    void save(byte[] raw)throws Exception{
        Config c=parse(raw);
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE,key(true));cipher.updateAAD(MAGIC);
        byte[] iv=cipher.getIV(),encrypted=cipher.doFinal(raw);
        if(iv.length!=12)throw new IOException("Unexpected cipher IV");
        FileOutputStream file=null;
        try{file=profile.startWrite();file.write(MAGIC);file.write(iv);file.write(encrypted);profile.finishWrite(file);}
        catch(Exception e){if(file!=null)profile.failWrite(file);throw e;}
        finally{Arrays.fill(encrypted,(byte)0);}
        snapshot=new Snapshot(false,0,0,0,describeRoutes(c));
    }
    Config read()throws Exception{
        byte[] raw;
        try(InputStream in=profile.openRead()){raw=boundedRead(in,MAX_PROFILE+32);}
        if(raw.length<32||!Arrays.equals(Arrays.copyOfRange(raw,0,4),MAGIC))throw new IOException("Invalid encrypted profile");
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE,key(false),new GCMParameterSpec(128,raw,4,12));cipher.updateAAD(MAGIC);
        byte[] plain=cipher.doFinal(raw,16,raw.length-16);
        try{return parse(plain);}finally{Arrays.fill(plain,(byte)0);Arrays.fill(raw,(byte)0);}
    }
    private GoBackend backend(){
        if(backend==null)backend=new GoBackend(context);
        return backend;
    }
    void refresh(){
        if(backend==null){snapshot=new Snapshot(false,0,0,0,snapshot.routes);return;}
        boolean up=backend.getState(tunnel)==Tunnel.State.UP;
        if(!up){snapshot=new Snapshot(false,0,0,0,snapshot.routes);return;}
        long latest=0,rx=0,tx=0;
        try{
            Statistics stats=backend.getStatistics(tunnel);rx=stats.totalRx();tx=stats.totalTx();
            for(Key p:stats.peers()){Statistics.PeerStats stat=stats.peer(p);if(stat!=null)latest=Math.max(latest,stat.latestHandshakeEpochMillis());}
        }catch(Exception ignored){}
        snapshot=new Snapshot(true,latest,rx,tx,snapshot.routes);
    }
    void connect()throws Exception{
        if(android.net.VpnService.prepare(context)!=null)throw new IOException("VPN permission required");
        Config c=read();snapshot=new Snapshot(false,0,0,0,describeRoutes(c));
        if(backend().setState(tunnel,Tunnel.State.UP,c)!=Tunnel.State.UP)throw new IOException("Tunnel did not start");
        refresh();
    }
    void disconnect()throws Exception{
        if(backend!=null&&backend.getState(tunnel)==Tunnel.State.UP){
            if(backend.setState(tunnel,Tunnel.State.DOWN,null)!=Tunnel.State.DOWN)throw new IOException("Tunnel did not stop");
        }
        refresh();
    }
    void remove()throws Exception{
        disconnect();profile.delete();keyStore().deleteEntry(KEY_ALIAS);snapshot=new Snapshot(false,0,0,0,"");
    }
}
