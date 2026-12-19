package pk.falak.linux;

import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.text.*;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.io.*;
import java.util.*;
import static pk.falak.linux.Frost.*;

/** Kali-inspired native launcher: category navigation, live package inventory,
 * explicit installation, and fixed command presets for ordinary local utilities.
 * Search and package database text are never interpreted as shell commands. */
final class LauncherMenu {
    private static final String[] CATS={"Favorites","Recently Used","All Applications","Usual Applications","System","Development","Network diagnostics","Cryptography","Files & archives"};
    private static final String[] ICONS={"key","wave","dash","layers","cpu","term","wifi","lock","folder"};
    static final class Tool {
        final int cat,page;final String name,icon,desc,pkg,command;
        Tool(int c,String n,String i,String d,int p,String k,String x){cat=c;name=n;icon=i;desc=d;page=p;pkg=k;command=x;}
        boolean utility(){return pkg!=null;}
        String id(){return utility()?"package:"+pkg+":"+name:"page:"+page;}
    }
    static Tool page(int c,String n,String icon,String desc,int p){return new Tool(c,n,icon,desc,p,null,null);}
    static Tool tool(int c,String n,String icon,String desc,String pkg,String cmd){return new Tool(c,n,icon,desc,-1,pkg,cmd);}
    static final Tool[] TOOLS={
      page(3,"Desktop","desktop","Return to the workspace",0),
      page(3,"System Monitor","cpu","Live system overview",10),
      page(3,"Linux Commands","layers","Search commands, purposes and examples",11),
      page(3,"Terminal Emulator","term","Open your Linux terminal",1),
      page(3,"File Manager","folder","Browse real Kali files",7),
      page(3,"Text Editor","layers","Create and edit documents",9),
      page(3,"Applications","tools","Installed packages and native package manager",8),
      page(3,"AI Agent","send","Linux learning and troubleshooting",5),
      page(3,"VPN","shield","Connect a private WireGuard profile",12),
      page(3,"Wi-Fi Diagnostics","wifi","Read-only Android network status and signal",13),
      page(3,"Projects & Files","folder","Advanced file management, import, backup and restore",14),
      page(5,"Developer Suite","term","Code, JSON, diff, SQLite and Git",15),
      page(6,"Network Workbench","wifi","DNS, TLS, IPv4 and own-server connections",16),
      page(4,"System Workbench","cpu","Runtime, package, process and permissions",17),
      page(7,"Local Security Lab","shield","Local file integrity and defensive analysis",18),
      page(3,"Productivity Desk","layers","Notes, shortcuts, history and task status",19),
      page(3,"Split Workspace","dash","Terminal and AI together",20),
      page(3,"Local GUI","desktop","Optional Xfce desktop viewer",21),
      page(5,"Offline AI","send","Conditional local model inference",22),
      page(5,"Local Services","link","Private static site preview and service status",23),
      page(4,"Settings","info","App preferences",3),
      page(4,"System controls","cpu","Runtime and device information",4),
      page(4,"Software update","down","Signed app updates",6),
      page(4,"Local tools","tools","Local system utilities",2),
      tool(4,"htop","wave","Local process monitor","htop","htop"),
      tool(4,"Architecture","cpu","Show installed guest architecture","dpkg","dpkg --print-architecture"),
      tool(4,"Storage","disk","Local filesystem usage","coreutils","df -h /root"),
      tool(4,"System clock","target","Current date and time","coreutils","date"),
      tool(5,"Python","term","Interactive programming interpreter","python3","python3"),
      tool(5,"Git","link","Version control help","git","git --help"),
      tool(5,"Nano","layers","Terminal text editor","nano","nano"),
      tool(5,"Make","tools","Build tool help","make","make --help"),
      tool(5,"jq","hash","JSON processor help","jq","jq --help"),
      tool(6,"cURL","link","HTTP client help","curl","curl --help"),
      tool(6,"Wget","down","Download utility help","wget","wget --help"),
      tool(6,"Local hostname","wifi","Show local hostname resolution","libc-bin","getent hosts localhost"),
      tool(7,"OpenSSL","lock","Local crypto library version","openssl","openssl version"),
      tool(7,"SHA-256","hash","Checksum utility help","coreutils","sha256sum --help"),
      tool(8,"Tree","folder","Directory viewer help","tree","tree --help"),
      tool(8,"Zip","layers","Archive utility help","zip","zip -h"),
      tool(8,"Unzip","layers","Extract utility help","unzip","unzip -h")
    };
    final Main a;final SharedPreferences prefs;final MenuIconPack logos;final KaliCatalog official;final List<String> officialGroups;
    DesktopStyle style;AlertDialog dialog;LinearLayout categories,items;EditText search;TextView footer;
    int category=0,limit=45;String query="";boolean loaded;
    List<PackageInventory.Entry> inventory=new ArrayList<>();
    final Map<String,PackageInventory.Entry> installed=new HashMap<>();
    LauncherMenu(Main a){this.a=a;prefs=a.getSharedPreferences("launcher",0);official=new KaliCatalog(a);officialGroups=official.names();logos=new MenuIconPack(a);}
    void close(){if(dialog!=null)dialog.dismiss();dialog=null;}
    void show(){
        if(dialog!=null&&dialog.isShowing())return;
        style=DesktopStyle.current(a);category=0;query="";limit=45;loaded=false;installed.clear();inventory.clear();
        LinearLayout root=a.col();root.setBackground(a.bg(style.panel,8,style.edge));a.box(root,9,9);
        LinearLayout searchBar=a.row();searchBar.setBackground(a.bg(style.field,7,style.edge));a.box(searchBar,8,0);a.icon(searchBar,"search",style.accent,18);
        search=a.editorField();search.setSingleLine();search.setTextColor(style.text);search.setHintTextColor(style.muted);search.setHint("Search applications");search.setTextSize(13);search.setBackground(null);search.setPadding(a.dp(7),0,0,0);a.grow(searchBar,search,40,0);
        TextView x=a.button("×",19,style.muted,0,0,v->close());x.setContentDescription("Close application menu");a.add(searchBar,x,32,36,2,0,0);a.add(root,searchBar);
        LinearLayout panels=a.row();panels.setGravity(Gravity.TOP);
        categories=a.col();categories.setBackground(a.bg(style.surface,6,style.edge));ScrollView left=a.scrolling(categories);
        int leftWidth=Math.min(165,Math.max(115,(a.width()-36)*42/100));
        a.add(panels,left,leftWidth,MATCH,0,0,0);
        items=a.col();ScrollView right=a.scrolling(items);a.grow(panels,right,MATCH,6);
        int height=Math.max(220,Math.min(610,a.getResources().getConfiguration().screenHeightDp-150));
        a.add(root,panels,height,8);
        footer=a.txt("H STUDIO SHELL · Local workspace",11,style.muted,false);a.add(root,footer,WRAP,8);
        search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int n){}public void onTextChanged(CharSequence s,int st,int before,int count){query=s.toString();limit=45;render();}public void afterTextChanged(Editable e){}});
        dialog=a.dialog().setView(root).create();dialog.setOnDismissListener(d->{if(dialog==d)dialog=null;});
        dialog.show();if(dialog.getWindow()!=null){dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);dialog.getWindow().setLayout(a.dp(a.width()-12),WRAP);dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN|WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);}
        root.setFocusableInTouchMode(true);root.requestFocus();render();
        new Thread(()->{try{List<PackageInventory.Entry> list=PackageInventory.read(a.kit.linux);a.h.post(()->{if(a.isDestroyed()||dialog==null)return;inventory=list;installed.clear();for(PackageInventory.Entry e:list)installed.put(e.name,e);loaded=true;render();});}catch(IOException e){a.h.post(()->{if(dialog!=null){footer.setText("Installed package status unavailable.");}});}},"launcher-inventory").start();
    }
    void render(){
        if(dialog==null||categories==null||items==null)return;
        categories.removeAllViews();items.removeAllViews();String q=query.trim().toLowerCase(Locale.ROOT);
        ArrayList<Integer> order=new ArrayList<>();for(int i=0;i<4;i++)order.add(i);
        for(int i=0;i<officialGroups.size();i++)order.add(CATS.length+i);
        for(int i=4;i<CATS.length;i++)order.add(i);
        for(int i:order){
            final int ix=i;boolean catalog=i>=CATS.length;
            String categoryName=catalog?officialGroups.get(i-CATS.length):CATS[i];
            LinearLayout row=a.row();a.box(row,5,4);a.icon(row,catalog?"layers":ICONS[i],i==category?style.accent:style.muted,15);
            TextView name=a.txt(categoryName,a.theme(12,11),i==category?style.accent:style.text,true);a.grow(row,name,WRAP,5);row.setMinimumHeight(a.dp(34));if(i==category)row.setBackground(a.bg(style.selected,5,0));a.tap(row,v->{category=ix;limit=45;if(search!=null&&!query.isEmpty())search.setText("");render();});a.add(categories,row);
        }
        ArrayList<Tool> candidates=new ArrayList<>();
        for(Tool t:TOOLS){
            if(category>=CATS.length)continue;
            boolean match=!q.isEmpty()?(t.name+" "+t.desc+" "+(t.pkg==null?"":t.pkg)).toLowerCase(Locale.ROOT).contains(q):
             category==0?Arrays.asList("page:1","page:7","page:9","page:8","page:3","page:0","page:10","page:11","page:12","page:13","page:14","page:15","page:16","page:17","page:18","page:19","page:20").contains(t.id()):
             category==1?recent().contains(t.id()):category==2||category==t.cat;
            if(match)candidates.add(t);
        }
        if(category==1&&q.isEmpty()){List<String> r=recent();candidates.sort(Comparator.comparingInt(t->r.indexOf(t.id())));}
        for(Tool t:candidates)a.add(items,toolRow(t),WRAP,3);
        if(a.inShell&&(category==0||category==2||category==3)&&q.isEmpty())a.add(items,quick("Terminal options","menu","Session controls",v->{close();a.shell.menu();}),WRAP,3);
        if(category>=CATS.length||!q.isEmpty()||category==2){
            String group=category>=CATS.length?officialGroups.get(category-CATS.length):KaliCatalog.ALL;
            int found=0;
            for(KaliCatalog.Entry e:official.entries(group)){
                if(!q.isEmpty()&&!(e.name+" "+e.project+" "+android.text.TextUtils.join(" ",e.packages)).toLowerCase(Locale.ROOT).contains(q))continue;
                if(found++>=limit)continue;
                String packageName=e.supportedInstall();
                if(packageName==null)continue;
                String label=!loaded?"Checking installed status":installed.containsKey(packageName)?"Open · Installed":"Install · Not installed";
                a.add(items,quickLogo(e.name,"tools",label,v->catalogDetail(e),logos.catalog(e)),WRAP,3);
            }
            if(found>limit)a.add(items,a.button("Show more · "+found+" results",12,style.accent,style.surface,style.edge,v->{limit+=45;render();}),38,5);
        }
        if(items.getChildCount()==0)a.add(items,a.txt(loaded?"No matching applications.":"Loading package status…",13,style.muted,false),WRAP,10);
        footer.setText(official.count()+" installable utilities · "+(loaded?inventory.size()+" installed packages":"checking installed status"));
    }
    static String installCommand(String pkg){
        // Only called with a reviewed fixed package from the utility tables.
        boolean reviewed=KaliCatalog.openCommand(pkg)!=null;
        for(Tool t:TOOLS)if(t.utility()&&t.pkg.equals(pkg))reviewed=true;
        if(!reviewed||!pkg.matches("[a-z0-9][a-z0-9+.-]*"))throw new IllegalArgumentException("Invalid package");
        return "apt-get -o APT::Update::Error-Mode=any update && apt-get --no-install-recommends --assume-yes install "+pkg+
            "\nresult=$?; printf '\\nAPT exit status: %s\\n' \"$result\"";
    }
    void catalogDetail(KaliCatalog.Entry e){
        final String pkg=e.supportedInstall();final String command=pkg==null?null:KaliCatalog.openCommand(pkg);
        if(pkg==null||command==null)return; // No reference-only entries.
        if(!loaded){a.note("Wait for installed package status.");return;}
        final android.graphics.Bitmap actual=logos.official(e);
        final String provenance=actual!=null?"Official Kali menu artwork.":"App-generated tool badge.";
        final android.graphics.drawable.BitmapDrawable art=new android.graphics.drawable.BitmapDrawable(a.getResources(),actual!=null?actual:logos.catalog(e));
        final boolean present=installed.containsKey(pkg);
        final String action=present?command:installCommand(pkg);
        String explanation=present?"Open this utility in Terminal?":"Install "+pkg+" from the signed Kali repository? Terminal will show real APT progress and errors.";
        // Preview the exact fixed command before explicit install/open consent.
        a.dialog().setTitle(e.name).setIcon(art).setMessage(explanation+"\n\nCommand:\n"+action+"\n\n"+provenance)
          .setNegativeButton("Cancel",null).setPositiveButton(present?"Open":"Install",(d,i)->{close();a.shell.launch(e.name,action);}).show();
    }
    LinearLayout quick(String name,String icon,String desc,View.OnClickListener click){return quickLogo(name,icon,desc,click,null);}
    LinearLayout quickLogo(String name,String icon,String desc,View.OnClickListener click,android.graphics.Bitmap bitmap){
        LinearLayout row=a.row();a.box(row,6,6);row.setMinimumHeight(a.dp(46));
        if(bitmap!=null){
            ImageView logo=new ImageView(a);logo.setImageBitmap(bitmap);logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
            logo.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);a.add(row,logo,30,30,0,0,0);
        }else if("tools".equals(icon)){
            // Unbranded letter tile, not a fabricated vendor logo.
            String initials=name.replaceAll("[^A-Za-z0-9]","").toUpperCase(Locale.ROOT);
            if(initials.length()>2)initials=initials.substring(0,2);
            int[] colors={0xff87d8fa,0xfff6cb79,0xffa5dfab,0xffc3afff,0xfff2a4b6};
            int color=colors[Math.floorMod(name.hashCode(),colors.length)];
            TextView tile=a.txt(initials,11,style.accent,true);tile.setGravity(Gravity.CENTER);tile.setBackground(a.bg(style.surface,7,style.edge));tile.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);a.add(row,tile,30,30,0,0,0);
        }else{Image glyph=IconStyle.image(a,icon,29,false);a.add(row,glyph,29,29,0,0,0);}
        LinearLayout col=a.col();a.add(col,a.txt(name,a.theme(13,12),style.text,true));TextView note=a.txt(desc,10,style.muted,false);note.setMaxLines(2);a.add(col,note,WRAP,2);a.grow(row,col,WRAP,6);a.tap(row,click);return row;
    }
    View toolRow(Tool t){
        String label=t.desc;
        if(t.utility())label=(loaded?(installed.containsKey(t.pkg)?"Open · Installed":"Install · Not installed"):"Checking status…")+"\n"+t.desc;
        return quickLogo(t.name,t.icon,label,v->select(t),t.utility()?logos.find(t.pkg,t.name):null);
    }
    List<String> recent(){return new ArrayList<>(Arrays.asList(prefs.getString("recent","").split(",",-1)));}
    void remember(Tool t){List<String> r=recent();r.remove(t.id());r.remove("");r.add(0,t.id());if(r.size()>12)r=r.subList(0,12);prefs.edit().putString("recent",android.text.TextUtils.join(",",r)).apply();}
    void select(Tool t){
        if(!t.utility()){remember(t);close();a.go(t.page);return;}
        if(!loaded){a.note("Wait for the installed status check.");return;}
        final boolean present=installed.containsKey(t.pkg);
        final String action=present?t.command:installCommand(t.pkg);
        String explanation=present?"Open this utility in Terminal?":"Install "+t.pkg+" from the signed Kali repository? Terminal will show APT progress and errors.";
        a.dialog().setTitle(t.name).setMessage(explanation+"\n\nCommand:\n"+action)
            .setNegativeButton("Cancel",null).setPositiveButton(present?"Open":"Install",(d,i)->{
                remember(t);close();a.shell.launch(t.name,action);
            }).show();
    }
}
