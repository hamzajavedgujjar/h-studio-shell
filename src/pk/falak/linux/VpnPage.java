package pk.falak.linux;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.net.VpnService;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.InputStream;
import java.util.Arrays;
import static pk.falak.linux.Frost.*;

/** Bounded file picker, explicit OS authorization, actual backend state and handshake stats. */
final class VpnPage {
    static final int PAGE=12, PICK=701, PERMISSION=702;
    final Main a;final PrivateVpn vpn;
    TextView status,detail,toggle,importButton,removeButton;
    boolean attached,permissionPending,refreshQueued;
    VpnPage(Main a){this.a=a;vpn=PrivateVpn.get(a);}
    View show(){
        attached=true;
        LinearLayout c=a.col();a.box(c,a.pad(),17);
        a.add(c,a.title("VPN","WIREGUARD · PRIVATE PROFILE"));
        LinearLayout panel=a.card(16,17,true);
        LinearLayout head=a.heading("Connection","shield");a.add(panel,head);
        status=a.txt("VPN off",27,SNOW,true);a.add(panel,status,WRAP,14);
        detail=a.txt("",13,SILVER,false);a.add(panel,detail,WRAP,9);
        toggle=a.button("ON",16,INK,ICE,0,v->toggle());a.add(panel,toggle,52,17);
        a.add(c,panel,WRAP,16);
        a.section(c,"VPN PROFILE",19);
        importButton=a.button("Import WireGuard .conf",14,ICE,TINT,HAIR,v->pick());a.add(c,importButton,48,8);
        a.add(c,a.button("Get a free VPN configuration",14,ICE,TINT,HAIR,v->help()),48,7);
        removeButton=a.button("Forget profile",14,ROSE,TINT,HAIR,v->forget());a.add(c,removeButton,46,7);
        LinearLayout note=a.card(14,13,false);
        a.add(note,a.txt("Your profile is encrypted on this device. No account or key is uploaded by H Studio Shell. Only use configurations and Linux programs you trust. VPN coverage follows your profile; no automatic kill switch is promised.",12,SILVER,false));
        a.add(c,note,WRAP,15);
        render();a.h.removeCallbacks(poll);a.h.post(poll);return a.scrolling(c);
    }
    final Runnable poll=new Runnable(){public void run(){
        if(!attached||a.isDestroyed())return;
        render();
        if(!vpn.busy&&!refreshQueued){
            refreshQueued=true;
            vpn.worker.execute(()->{try{vpn.refresh();if(vpn.hasProfile()&&vpn.snapshot.routes.isEmpty()){
                String r=PrivateVpn.describeRoutes(vpn.read());
                PrivateVpn.Snapshot s=vpn.snapshot;vpn.snapshot=new PrivateVpn.Snapshot(s.up,s.handshake,s.rx,s.tx,r);
            }}catch(Exception|LinkageError ignored){} finally{a.h.post(()->{refreshQueued=false;if(attached)render();});}});
        }
        a.h.postDelayed(this,1500);
    }};
    void pause(){a.h.removeCallbacks(poll);}
    void resume(){if(attached){a.h.removeCallbacks(poll);a.h.post(poll);}}
    void detach(){attached=false;a.h.removeCallbacks(poll);status=null;detail=null;toggle=null;importButton=null;removeButton=null;}
    void render(){
        if(!attached||status==null)return;
        PrivateVpn.Snapshot s=vpn.snapshot;boolean has=vpn.hasProfile(),busy=vpn.busy||permissionPending;
        status.setText(busy?"Please wait…":s.status());
        String text=has?(s.routes.isEmpty()?"Private profile saved":s.routes):"Import your own WireGuard configuration to get started.";
        if(s.up){
            text+="\nReceived "+human(s.rx)+" · Sent "+human(s.tx);
            if(s.handshake>0)text+="\nLast server handshake: "+Math.max(0,(System.currentTimeMillis()-s.handshake)/1000)+"s ago";
            else text+="\nWaiting for a server response. Check the connection before relying on it.";
        }
        if(!vpn.message.isEmpty())text+="\n"+vpn.message;
        detail.setText(text);
        toggle.setText(s.up?"OFF · Disconnect":has?"ON · Connect":"Set up VPN · Import profile");toggle.setEnabled(!busy);
        importButton.setEnabled(!busy&&!s.up);removeButton.setEnabled(!busy&&has);
    }
    static String human(long n){return n>=1048576?fmt("%.1f MB",n/1048576.0):n>=1024?fmt("%.1f KB",n/1024.0):n+" B";}
    void help(){
        a.dialog().setTitle("Open provider instructions?").setMessage("Create a free Proton VPN account, open Downloads → WireGuard configuration and download the .conf. Return here and tap Import. The provider supplies the real VPN server; its separate account and privacy terms apply.").setPositiveButton("Open guide",(d,i)->{
            try{a.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://protonvpn.com/support/wireguard-configurations")));}catch(Exception e){a.note("Browser unavailable.");}
        }).setNegativeButton("Cancel",null).show();
    }
    void pick(){
        if(vpn.busy||vpn.snapshot.up)return;
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE);
        try{a.startActivityForResult(i,PICK);}catch(Exception e){a.note("File picker unavailable.");}
    }
    void toggle(){
        if(vpn.busy||permissionPending)return;
        if(vpn.snapshot.up){run(()->vpn.disconnect(),"Could not disconnect. Open Android VPN settings if necessary.");return;}
        if(!vpn.hasProfile()){pick();return;}
        try{
            Intent consent=VpnService.prepare(a);
            if(consent==null){connect();return;}
            permissionPending=true;render();a.startActivityForResult(consent,PERMISSION);
        }catch(Exception e){permissionPending=false;a.note("Android VPN permission unavailable.");render();}
    }
    void connect(){run(()->vpn.connect(),"VPN could not start. Check your profile, internet connection and Android VPN permission.");}
    void forget(){
        a.dialog().setTitle("Forget VPN profile?").setMessage("Disconnect and remove the saved encrypted configuration. Your provider account will not be changed.")
            .setPositiveButton("Forget",(d,i)->run(()->vpn.remove(),"Could not remove profile. Try disconnecting first.")).setNegativeButton("Cancel",null).show();
    }
    interface Job{void execute()throws Exception;}
    void run(Job job,String error){
        if(vpn.busy)return;vpn.busy=true;vpn.message="";render();
        vpn.worker.execute(()->{try{job.execute();}catch(Exception|LinkageError e){vpn.message=error;}
            finally{try{vpn.refresh();}catch(Exception|LinkageError ignored){}vpn.busy=false;a.h.post(()->{if(attached)render();});}});
    }
    boolean result(int request,int result,Intent data){
        if(request==PERMISSION){permissionPending=false;if(result==Activity.RESULT_OK)connect();else{vpn.message="VPN permission cancelled.";render();}return true;}
        if(request!=PICK)return false;
        if(result==Activity.RESULT_OK&&data!=null&&data.getData()!=null){
            final Uri uri=data.getData();
            run(()->{
                if(vpn.snapshot.up)throw new IllegalStateException("Disconnect first");
                byte[] raw;
                try(InputStream in=a.getContentResolver().openInputStream(uri)){if(in==null)throw new java.io.IOException();raw=PrivateVpn.boundedRead(in,PrivateVpn.MAX_PROFILE);}
                try{vpn.save(raw);vpn.message="Profile imported. Tap ON to connect.";}finally{Arrays.fill(raw,(byte)0);}
            },"Import failed. Choose a valid WireGuard .conf file under 64 KB.");
        }
        return true;
    }
}
