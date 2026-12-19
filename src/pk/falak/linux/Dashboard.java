package pk.falak.linux;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import static pk.falak.linux.Frost.*;

final class Dashboard {
    final Main a;boolean compact;
    TextView transport,down,up,runText,vncText;
    Plots.Wave graph;Plots.Gauge temperature,load;Plots.Toggle running,vnc;
    LinearLayout runRow,deskRow;
    Dashboard(Main a){this.a=a;}
    View show(){
        compact=a.getResources().getConfiguration().screenHeightDp<690;
        LinearLayout l=a.col();int px=a.dp(a.pad());l.setPadding(px,a.dp(compact?8:14),px,a.dp(compact?7:16));
        LinearLayout r=a.row();
        LinearLayout head=a.col();a.add(head,a.cap("SYSTEM OVERVIEW",ICE));a.add(head,a.txt("System Monitor",28,SNOW,true),WRAP,5);a.add(head,a.txt("Rootless Linux · Local workspace",13,SILVER,false),WRAP,5);
        a.grow(r,head,WRAP,0);
        transport=a.pill("•••",ICE,TINT);a.add(r,transport,WRAP,29,3,0,0);a.tap(transport,v->a.about());
        a.add(l,r);
        boolean shortScreen=a.getResources().getConfiguration().screenHeightDp<690;
        LinearLayout net=a.card(15,compact?8:12,true);LinearLayout bar=a.heading("Network","wave");
        a.add(bar,a.pill("●  LIVE",ICE,0x1900f0ff),WRAP,WRAP,0,0,0);a.add(net,bar);
        graph=new Plots.Wave(a);a.add(net,graph,shortScreen?72:112,compact?6:10);
        LinearLayout speeds=a.row();down=speed(speeds,"down",ICE);up=speed(speeds,"up",VIOLET);
        a.add(net,speeds,22,compact?3:6);a.add(l,net,WRAP,compact?9:14);
        a.tap(net,v->a.info("Network","Download and upload speeds use Android aggregate network byte counters. Samples are collected every 1.25 seconds. An empty graph means data is unavailable."));
        LinearLayout gauges=a.row();
        temperature=new Plots.Gauge(a,true);load=new Plots.Gauge(a,false);
        gauge(gauges,"System Temp","therm",temperature,0,shortScreen);
        gauge(gauges,"Core Load","cpu",load,11,shortScreen);
        a.add(l,gauges,WRAP,compact?8:11);
        a.section(l,"WORKSPACE STATUS",compact?9:16);
        LinearLayout summary=a.card(14,12,true);
        a.add(summary,a.txt("Linux workspace",16,SNOW,true));
        runText=a.txt("Loading status…",13,SILVER,false);a.add(summary,runText,WRAP,6);
        a.add(summary,a.txt("Files, Applications, Text Editor and system settings are available in the menu.",12,MUTED,false),WRAP,8);
        a.add(l,summary,WRAP,9);
        return a.scrolling(l);
    }
    View controls(){
        compact=a.getResources().getConfiguration().screenHeightDp<690;
        LinearLayout l=a.col();int px=a.dp(a.pad());l.setPadding(px,a.dp(12),px,a.dp(16));
        a.add(l,a.title("System controls","LOCAL WORKSPACE"));
        a.section(l,"SYSTEM CONTROLS",16);
        LinearLayout switches=a.card(13,2,false);
        running=new Plots.Toggle(a,false,true);vnc=new Plots.Toggle(a,false,a.shell.canDesktop());
        runText=a.txt("PRoot",11,MUTED,false);vncText=a.txt("",11,MUTED,false);
        runRow=toggle(switches,"layers","Kali Chroot Running",runText,running,v->{
            if(a.shell.any())a.confirmStop(false);
            else {a.shell.startInBackground();update();}
        });
        a.divider(switches);
        deskRow=toggle(switches,"desktop","VNC / KeX Desktop",vncText,vnc,v->a.shell.desktop());
        a.divider(switches);
        toggle(switches,"shield","Tor Cryo-Proxy",a.txt("Unavailable",11,MUTED,false),new Plots.Toggle(a,false,false),
            v->a.info("Tor Cryo-Proxy","This edition does not include a Tor proxy service. No proxy has been applied to your traffic."));
        a.divider(switches);
        toggle(switches,"wifi","Stealth RF Mask",a.txt("Unavailable",11,MUTED,false),new Plots.Toggle(a,false,false),
            v->a.info("Stealth RF Mask","This is a disabled preview label. The app does not change your phone radio or identity."));
        a.add(l,switches,WRAP,compact?5:7);
        return a.scrolling(l);
    }
    TextView speed(LinearLayout parent,String type,int color){
        LinearLayout r=a.row();a.icon(r,type,color,16);
        TextView v=a.one(a.mono("—",13,SNOW));a.grow(r,v,WRAP,5);a.grow(parent,r,WRAP,0);return v;
    }
    void gauge(LinearLayout parent,String name,String glyph,Plots.Gauge dial,int left,boolean compact){
        LinearLayout p=a.card(8,compact?6:8,false);LinearLayout title=a.row();title.setGravity(Gravity.CENTER);
        a.icon(title,glyph,ICE,15);a.add(title,a.txt(name,a.theme(13,12),SILVER,true),WRAP,WRAP,6,0,0);
        a.add(p,title,20,1);a.add(p,dial,compact?85:105,3);
        a.tap(p,v->a.info(name,dial==temperature?"CPU temperature is preferred. If unavailable, battery temperature is shown with its source label. If neither is available, no estimate is displayed.":"All cores shows device CPU load. If Android does not expose that data, App · 1 core shows only this app’s CPU usage."));
        a.grow(parent,p,WRAP,left);
    }
    LinearLayout toggle(LinearLayout list,String icon,String label,TextView detail,Plots.Toggle s,View.OnClickListener cb){
        LinearLayout row=a.row();
        Image view=a.ico(icon,s.enabled?ICE:SILVER,7);
        view.setBackground(a.bg(s.enabled?TINT:0x12cbd5e1,10,0));a.add(row,view,33,33,0,0,0);
        LinearLayout pair=a.col();a.add(pair,a.txt(label,a.theme(14,13),SNOW,true));a.add(pair,detail,WRAP,2);
        a.grow(row,pair,WRAP,10);a.add(row,s,43,38,3,0,0);
        a.tap(row,cb);row.setMinimumHeight(a.dp(compact?46:52));a.box(row,0,compact?3:5);a.add(list,row);
        return row;
    }
    void update(){
        Telemetry.Reading v=a.data.now;
        if(transport!=null){
            transport.setText("●  "+v.link);transport.setTextColor(a.uiText("Offline".equals(v.link)?MUTED:ICE));
            down.setText(Telemetry.value(v.down));up.setText(Telemetry.value(v.up));
            down.setContentDescription("Download "+down.getText());up.setContentDescription("Upload "+up.getText());
            graph.invalidate();temperature.invalidate();load.invalidate();
        }
        boolean on=a.shell.any();int n=a.shell.count();
        if(running!=null){running.on=on;running.invalidate();}
        runText.setText(on?"PRoot  ·  "+n+(n>1?" sessions":" session"):"PRoot  ·  Stopped");runText.setTextColor(a.uiText(on?ICE:MUTED));
        if(runRow==null)return;
        runRow.setContentDescription("Kali Chroot Running, PRoot "+(on?"on":"off"));
        vnc.on=a.shell.hasDesktop();vnc.invalidate();
        vncText.setText(vnc.on?"Local session":"".equals(a.shell.desktopIssue())?"Local only":"Not configured");
        deskRow.setContentDescription("VNC / KeX Desktop, "+vncText.getText());
    }
}
