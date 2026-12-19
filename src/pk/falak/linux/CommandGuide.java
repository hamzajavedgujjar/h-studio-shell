package pk.falak.linux;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static pk.falak.linux.Frost.*;

/** Offline command handbook. Guide text is never executed by the app. */
final class CommandGuide {
    private static final Set<String> GUIDE_PACKAGES = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
        "whois","ipcalc","netmask","ncdu","mdbtools","mat2","httpie","gpg","lynis","tar","screen","unrar-free","oletools","jadx","trivy"
    )));
    private static boolean reviewed(String pkg){return KaliCatalog.openCommand(pkg)!=null||GUIDE_PACKAGES.contains(pkg);}
    static final class Entry {
        final String category,name,pkg,use,example;
        Entry(String[] f){category=f[0];name=f[1];pkg=f[2];use=f[3];example=f[4];}
        boolean installable(){return !"—".equals(pkg)&&reviewed(pkg);}
        String installText(){return installable()?"apt-get install "+pkg:"";}
        String searchText(){return (category+" "+name+" "+pkg+" "+use+" "+example).toLowerCase(Locale.ROOT);}
    }
    static List<Entry> readGuide(BufferedReader in)throws IOException{
        ArrayList<Entry> out=new ArrayList<>();String line;
        while((line=in.readLine())!=null){
            String[] f=line.split("\t",-1);
            if(f.length!=5||f[0].isEmpty()||f[1].isEmpty()||f[3].isEmpty()||f[4].isEmpty())continue;
            if(!"—".equals(f[2])&&!reviewed(f[2]))continue;
            out.add(new Entry(f));
        }
        return out;
    }
    final Main a;final List<Entry> entries;String query="",category="All";int limit=30;
    LinearLayout results;TextView count;EditText search;
    CommandGuide(Main a){
        this.a=a;List<Entry> parsed;
        try(BufferedReader in=new BufferedReader(new InputStreamReader(a.getResources().openRawResource(R.raw.command_guide),StandardCharsets.UTF_8))){
            parsed=readGuide(in);
        }catch(IOException e){parsed=Collections.emptyList();}
        entries=parsed;
    }
    View show(){
        DesktopStyle style=DesktopStyle.current(a);
        LinearLayout page=a.col();a.box(page,a.pad(),12);
        a.add(page,a.title("Linux Commands","OFFLINE HANDBOOK"));
        a.add(page,a.txt("Learn what commands do, view safe examples and copy them for your own workspace. Commands are not executed from this guide.",12,SILVER,false),WRAP,6);
        LinearLayout bar=a.row();bar.setBackground(a.glass(13,false));a.box(bar,10,0);
        a.icon(bar,"search",ICE,17);search=a.editorField();search.setSingleLine();search.setTextColor(a.uiText(SNOW));search.setHintTextColor(a.uiText(MUTED));
        search.setHint("Search commands or uses");search.setTextSize(14);search.setBackground(null);
        search.setPadding(a.dp(6),0,0,0);search.setText(query);a.grow(bar,search,42,6);
        a.add(bar,a.button("×",18,SILVER,0,0,v->search.setText("")),32,38,4,0,0);a.add(page,bar,WRAP,10);
        LinkedHashSet<String> categories=new LinkedHashSet<>();categories.add("All");for(Entry e:entries)categories.add(e.category);
        LinearLayout chips=a.row();for(String c:categories){
            TextView b=a.button(c,11,SILVER,TINT,HAIR,v->{category=c;limit=30;render();});b.setContentDescription("Show "+c+" commands");a.add(chips,b,WRAP,34,5,0,0);
        }
        a.add(page,a.strip(chips),36,9);
        count=a.cap("",ICE);a.add(page,count,WRAP,10);
        results=a.col();a.fill(page,a.scrolling(results),3);
        search.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence v,int s,int c,int n){}
            public void onTextChanged(CharSequence v,int s,int before,int c){query=v.toString();limit=30;render();}
            public void afterTextChanged(Editable e){}
        });
        render();return page;
    }
    void render(){
        if(results==null)return;
        results.removeAllViews();int total=0;String term=query.trim().toLowerCase(Locale.ROOT);
        for(Entry e:entries){
            if(!"All".equals(category)&&!category.equals(e.category))continue;
            if(!e.searchText().contains(term))continue;
            if(total++<limit)a.add(results,card(e),WRAP,7);
        }
        count.setText(category+" · "+total+(total==1?" command":" commands"));
        if(total==0)a.add(results,a.txt("No matching commands.",13,MUTED,false),WRAP,12);
        if(total>limit)a.add(results,a.button("Show more ("+total+" matches)",13,ICE,TINT,HAIR,v->{limit+=30;render();}),40,10);
    }
    View card(Entry e){
        LinearLayout c=a.card(12,12,false);
        LinearLayout head=a.row();a.grow(head,a.txt(e.name,16,SNOW,true),WRAP,0);a.add(head,a.pill(e.category,ICE,TINT),WRAP,WRAP,3,0,0);a.add(c,head);
        a.add(c,a.txt(e.use,13,SILVER,false),WRAP,6);
        if(e.installable()){
            a.add(c,a.cap("INSTALL",MUTED),WRAP,9);
            code(c,e.installText());
        }
        a.add(c,a.cap("EXAMPLE",ICE),WRAP,9);code(c,e.example);
        return c;
    }
    void code(LinearLayout parent,String command){
        LinearLayout row=a.row();row.setBackground(a.bg(0xff101c2b,7,HAIR));a.box(row,7,4);
        TextView code=a.mono(command,12,SNOW);code.setTextIsSelectable(true);a.grow(row,code,WRAP,0);
        a.add(row,a.button("Copy",11,ICE,TINT,HAIR,v->copy(command)),51,34,5,0,0);a.add(parent,row,WRAP,4);
    }
    void copy(String command){
        ClipboardManager clipboard=(ClipboardManager)a.getSystemService(Context.CLIPBOARD_SERVICE);
        clipboard.setPrimaryClip(ClipData.newPlainText("Linux command",command));a.note("Command copied");
    }
}
