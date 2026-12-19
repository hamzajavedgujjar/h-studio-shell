package pk.falak.linux;
import android.os.*;
import android.view.*;
import android.widget.*;
import static pk.falak.linux.Frost.*;

final class Profile {
    final Main a;TextView ip,battery,storage,shell,dns;
    Profile(Main a){this.a=a;}
    View show(){
        LinearLayout c=a.col();int pad=a.dp(a.pad());c.setPadding(pad,a.dp(15),pad,a.dp(19));
        LinearLayout head=a.title("Settings","H STUDIO SHELL");
        a.add(head,a.control("info","App information",v->a.about()),40,40,0,0,0);a.add(c,head);
        LinearLayout card=a.card(14,14,true);LinearLayout r=a.row();
        LinearLayout frame=a.col();a.box(frame,3,3);frame.setBackground(a.bg(TINT,21,0xbb00f0ff));int size=a.theme(80,65);
        a.add(frame,a.dragon(18),size,size,0,0,0);a.add(r,frame,WRAP,WRAP,0,0,0);
        LinearLayout p=a.col();a.add(p,a.txt("OPERATOR_01",a.theme(20,17),SNOW,true));
        TextView guest=a.pill("Root / Superuser",ICE,TINT);a.add(p,guest,WRAP,WRAP,0,6,0);
        a.add(p,a.txt("Linux guest only",11,MUTED,false),WRAP,5);a.grow(r,p,WRAP,14);a.add(card,r);
        a.space(card,11);a.divider(card);
        LinearLayout net=a.row();a.icon(net,"link",ICE,16);a.add(net,a.txt("Local IP",12,SILVER,true),WRAP,WRAP,7,0,0);
        ip=a.mono("—",12,SNOW);ip.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);ip.setTextIsSelectable(true);a.grow(net,ip,WRAP,8);
        a.add(card,net,WRAP,10);a.tap(r,v->a.info("Root / Superuser","Root is the Linux guest identity inside PRoot. On Android this is a regular application with no phone root access."));
        a.add(c,card,WRAP,14);
        a.section(c,"DEVICE SPECS",17);
        LinearLayout specs=a.card(13,3,false);spec(specs,"cpu","Architecture",a.kit.archLabel()+"  ·  "+System.getProperty("os.arch","ARM"));
        a.divider(specs);spec(specs,"layers","App version",a.updater.installedVersion());
        a.divider(specs);String kernel=System.getProperty("os.version","—");spec(specs,"layers","Kernel",kernel);
        a.divider(specs);battery=spec(specs,"battery","Battery","—");a.divider(specs);storage=spec(specs,"disk","Storage","—");
        a.add(c,specs,WRAP,7);
        a.section(c,"APPEARANCE",17);
        a.add(c,a.button( "Appearance · "+DesktopStyle.current(a).name,14,ICE,TINT,HAIR,v->DesktopStyle.choose(a)),46,7);
        a.add(c,a.button("Mobile wallpaper",14,ICE,TINT,HAIR,v->DesktopHome.chooseWallpaper(a)),46,6);
        a.add(c,a.button( "Appearance style · "+IconStyle.current(a),14,ICE,TINT,HAIR,v->IconStyle.choose(a)),46,6);
        a.section(c,"SETTINGS",17);
        a.add(c,a.button("Software update",14,ICE,TINT,HAIR,v->a.go(6)),46,7);
        a.add(c,a.button("Wi-Fi Diagnostics",14,ICE,TINT,HAIR,v->a.go(13)),46,6);
        a.add(c,a.button("VPN · WireGuard",14,ICE,TINT,HAIR,v->a.go(12)),46,6);
        a.add(c,a.button("Security & privacy",14,ICE,TINT,HAIR,v->a.security.settings()),46,6);
        LinearLayout settings=a.card(13,3,false);
        dns=item(settings,"lock","DNS Leak Lock","Status",v->a.info("DNS Leak Lock",
          "Android Private DNS   "+a.data.now.dns+"\n\nDNS Leak Lock is not implemented. Android Private DNS status does not guarantee Linux DNS privacy."));
        a.divider(settings);
        item(settings,"wifi","MAC Address Rotation","Unavailable",v->a.info("MAC Address Rotation","MAC address rotation is not implemented. The app does not alter your network interface address."));
        a.divider(settings);shell=item(settings,"term","Shell Selector",a.shell.preferred(),v->a.shell.selector());
        a.divider(settings);item(settings,"shield","Tor Proxy Tunnel","Unavailable",v->a.info("Tor Proxy Tunnel","This edition does not start a Tor tunnel. No proxy has been applied."));
        a.divider(settings);item(settings,"folder","Chroot Path","PRoot",v->a.info("Chroot Path",a.kit.linux.toString()+"\n\nThe filesystem remains in this app’s private storage. Your Linux terminal home is /root."));
        a.add(c,settings,WRAP,7);
        TextView purge=a.button("Panic Purge",15,ROSE,0x22fe728f,0x88fe728f,v->a.confirmStop(true));a.add(c,purge,49,15);
        TextView desc=a.txt("Closes sessions and clears their on-screen buffers. Saved files stay on this device.",12,SILVER,false);
        desc.setGravity(Gravity.CENTER);a.add(c,desc,WRAP,8);
        return a.scrolling(c);
    }
    TextView spec(LinearLayout c,String id,String label,String value){
        LinearLayout r=a.row();a.icon(r,id,ICE,17);
        a.add(r,a.txt(label,13,SILVER,false),WRAP,WRAP,9,0,0);
        TextView val=a.one(a.mono(value,12,SNOW));val.setGravity(Gravity.CENTER_VERTICAL|Gravity.END);
        a.grow(r,val,WRAP,6);a.add(c,r,41,0);
        if(label.equals("Kernel")||label.equals("Architecture"))a.tap(r,v->a.info(label,value));
        return val;
    }
    TextView item(LinearLayout c,String icon,String name,String value,View.OnClickListener action){
        LinearLayout r=a.row();a.icon(r,icon,ICE,18);a.grow(r,a.txt(name,a.theme(14,13),SNOW,true),WRAP,9);
        TextView v=a.txt(value,11,MUTED,false);a.add(r,v,WRAP,WRAP,4,0,0);a.add(r,a.glyph("chev",MUTED),15,15,6,0,0);
        r.setMinimumHeight(a.dp(48));a.box(r,0,6);a.tap(r,action);a.add(c,r);return v;
    }
    void update(){
        Telemetry.Reading n=a.data.now;
        if(!n.ip.contentEquals(ip.getText()))ip.setText(n.ip);
        battery.setText(n.battery());storage.setText(fmt("%.1f GB free",a.kit.space()/1e9));
        shell.setText(a.shell.preferred());shell.setTextColor(a.uiText(ICE));
        dns.setText("Unavailable");
    }
}
