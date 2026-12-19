package pk.falak.linux;

import android.graphics.*;
import android.text.*;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import java.util.*;
import static pk.falak.linux.Frost.*;

/** Local read-only utilities. User search is never passed to the shell. */
final class Catalog {
    static final String[] filters={"ALL","SYSTEM","NETWORK","PROCESS","TRAFFIC","CRYPTO"};
    static final class Entry {
        int category;String name,symbol,summary,command,id;
        Entry(int c,String id,String name,String icon,String desc,String command){
            category=c;this.id=id;this.name=name;symbol=icon;summary=desc;this.command=command;
        }
    }
    static final Entry[] items={
        new Entry(1,"release","OS release","layers","Read the local Kali edition and version.","cat /etc/os-release"),
        new Entry(5,"sha256","SHA-256","hash","Hash the OS release file on this device.","sha256sum /etc/os-release"),
        new Entry(2,"link","Link status","wifi","See the active Android connection type.",null),
        new Entry(4,"bytes","Traffic totals","wave","Show device totals without packet data.",null),
        new Entry(1,"arch","Architecture","cpu","Check the guest and kernel architectures.","dpkg --print-architecture && uname -m"),
        new Entry(3,"policy","Process policy","shield","Read local process protection flags.","grep -E '^(NoNewPrivs|Seccomp):' /proc/self/status || echo 'Flags unavailable'"),
        new Entry(5,"crypto","OpenSSL","key","Check the local crypto library version.","openssl version"),
        new Entry(1,"storage","Storage","disk","Check available space for Linux files.","df -h /root"),
        new Entry(1,"python","Python","term","Check the Python interpreter version.","python3 --version"),
        new Entry(1,"time","System clock","target","Print the current local and UTC times.","date && date -u")
    };
    final Main a;int filter;String query="";LinearLayout grid;EditText search;TextView total,clear;
    final TextView[] chips=new TextView[filters.length];ScrollView scroll;
    Catalog(Main a){this.a=a;}
    void detach(){grid=null;search=null;total=null;clear=null;scroll=null;Arrays.fill(chips,null);}
    boolean resetSearch(){
        if(query.isEmpty()&&filter==0)return false;
        filter=0;if(search!=null)search.setText("");refresh();return true;
    }
    View show(){
        LinearLayout parent=a.col();parent.setPadding(a.dp(a.pad()),a.dp(15),a.dp(a.pad()),0);
        LinearLayout title=a.title("Tools","LOCAL UTILITIES");
        total=a.pill("",ICE,TINT);a.add(title,total,WRAP,WRAP,0,0,0);a.add(parent,title);
        a.add(parent,a.button("Linux Commands · Reference guide",14,ICE,TINT,HAIR,v->a.go(11)),42,12);
        a.add(parent,a.button("Package manager · Install utilities",14,ICE,TINT,HAIR,v->a.go(8)),42,6);
        LinearLayout bar=a.row();bar.setBackground(a.glass(15,false));a.box(bar,12,1);
        a.icon(bar,"search",ICE,20);search=a.editorField();search.setHint("Search tools");search.setHintTextColor(a.uiText(MUTED));
        search.setBackground(null);search.setSingleLine();search.setTextSize(15);search.setTextColor(a.uiText(SNOW));search.setPadding(0,0,0,0);
        search.setText(query);search.setSelection(query.length());search.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        search.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        a.grow(bar,search,44,11);clear=a.button("×",21,SILVER,0,0,v->{if(search!=null)search.setText("");});
        clear.setContentDescription("Clear search");a.add(bar,clear,36,38,0,0,0);a.add(parent,bar,WRAP,14);
        search.setOnEditorActionListener((v,action,event)->{a.keyboard(v,false);return true;});
        search.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int st,int n,int after){}
            public void onTextChanged(CharSequence s,int st,int before,int n){}
            public void afterTextChanged(Editable v){if(search==null)return;query=v.toString();refresh();}
        });
        LinearLayout strip=a.row();
        for(int i=0;i<filters.length;i++){
            final int index=i;
            TextView b=a.button(filters[i],11,SILVER,0,0,v->{filter=index;a.keyboard(v,false);refresh();});
            b.setLetterSpacing(.04f);a.box(b,13,0);chips[i]=b;a.add(strip,b,WRAP,34,i==0?0:7,0,0);
        }
        HorizontalScrollView viewport=a.strip(strip);a.add(parent,viewport,37,11);
        if(filter>0)viewport.post(()->{if(chips[filter]!=null)viewport.scrollTo(Math.max(0,chips[filter].getLeft()-a.dp(30)),0);});
        grid=a.col();grid.setPadding(0,0,0,a.dp(16));scroll=a.scrolling(grid);a.fill(parent,scroll,3);
        refresh();return parent;
    }
    void refresh(){
        if(grid==null)return;
        for(int j=0;j<chips.length;j++){
            TextView b=chips[j];boolean active=filter==j;
            b.setSelected(active);b.setBackground(a.bg(active?ICE:0x901e3044,18,active?0:HAIR));b.setTextColor(a.uiButtonText(active?INK:SILVER,active?ICE:0x901e3044));
        }
        clear.setVisibility(query.isEmpty()?View.GONE:View.VISIBLE);
        String text=query.trim().toLowerCase(Locale.ROOT);grid.removeAllViews();int n=0;LinearLayout r=null;
        for(Entry e:items){
            if(filter!=0&&e.category!=filter)continue;
            if(!(e.name+" "+e.id+" "+e.summary+" "+filters[e.category]).toLowerCase(Locale.ROOT).contains(text))continue;
            if(n%2==0){r=a.row();r.setBaselineAligned(false);a.add(grid,r,WRAP,10);}
            a.grow(r,card(e),MATCH,n%2==1?10:0);n++;
        }
        if(n%2!=0)a.grow(r,new Space(a),1,10);
        total.setText(n+(n==1?" TOOL":" TOOLS"));
        if(n==0){
            LinearLayout empty=a.card(16,19,false);a.add(empty,a.txt("No matches",18,SNOW,true));
            a.add(empty,a.txt("Try another name or category.",14,SILVER,false),WRAP,8);
            a.add(empty,a.button("Clear filters",13,INK,ICE,0,v->resetSearch()),41,13);a.add(grid,empty,WRAP,14);
        }
        scroll.scrollTo(0,0);
    }
    View card(Entry e){
        LinearLayout c=a.card(a.theme(12,9),12,false);
        LinearLayout top=a.row();
        int col=e.category==5?VIOLET:ICE;
        Image icon=a.ico(e.symbol,col,6);icon.setBackground(a.bg(e.category==5?0x1fba9cff:TINT,10,0));
        a.add(top,icon,31,31,0,0,0);
        TextView tag=a.one(a.txt(filters[e.category],a.theme(10,9),col,true));tag.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);tag.setLetterSpacing(.06f);
        a.grow(top,tag,WRAP,4);a.add(c,top);
        TextView name=a.txt(e.name,a.theme(16,14),SNOW,true);a.add(c,name,WRAP,11);
        TextView desc=a.txt(e.summary,12,SILVER,false);desc.setMinLines(2);desc.setLineSpacing(a.dp(1),1);
        a.add(c,desc,MATCH,WRAP,0,5,1);
        TextView start=a.button("[ LAUNCH ]",12,ICE,0x1400f0ff,0x6400f0ff,v->run(e));
        start.setTypeface(Typeface.MONOSPACE);start.setContentDescription("Launch "+e.name);a.add(c,start,40,9);return c;
    }
    // Fixed, ordinary development/admin packages only. No search text or
    // clipboard input is ever interpolated into a command.
    private static final String[] PACKAGES={"nano","git","curl","wget","jq","make","tree","zip","unzip","htop","python3"};
    void packageManager(){
        String[] labels=new String[PACKAGES.length+2];
        labels[0]="Refresh signed package lists";labels[1]="Check package manager and network";
        for(int i=0;i<PACKAGES.length;i++)labels[i+2]="Install / update "+PACKAGES[i];
        new android.app.AlertDialog.Builder(a).setTitle("Package manager").setItems(labels,(d,i)->{
            if(i==0){a.shell.launch("APT refresh","apt-get -o APT::Update::Error-Mode=any update");return;}
            if(i==1){a.shell.launch("APT diagnostics","dpkg --print-architecture; df -h /root; getent hosts http.kali.org; apt-cache policy; dpkg --audit");return;}
            if(i>=2&&i<labels.length){
                final String pkg=PACKAGES[i-2];
                a.sheet("Install "+pkg+"?","Uses the official signed Kali repository. Downloads packages and dependencies; review the APT prompt before continuing.","Continue",false,
                  ()->a.shell.launch("Install "+pkg,"apt-get -o APT::Update::Error-Mode=any update && apt-get install "+pkg));
            }
        }).setNegativeButton("Cancel",null).show();
    }
    void run(Entry e){
        String cmd=e.command;
        if("link".equals(e.id)){
            // Telemetry resolves transport to a closed set of names, never SSIDs.
            String link=a.data.now.link;
            if(!Arrays.asList("Wi-Fi","Mobile","VPN","Ethernet","Online","Offline").contains(link))link="Unavailable";
            cmd="echo 'Active connection   "+link+"'";
        }else if("bytes".equals(e.id)){
            Telemetry.Reading r=a.data.now;
            cmd=r.rx<0||r.tx<0?"echo 'Counters unavailable'":fmt("echo 'Received   %d bytes'; echo 'Sent       %d bytes'",r.rx,r.tx);
        }
        if(cmd!=null)a.shell.launch(e.id,cmd);
    }
}
