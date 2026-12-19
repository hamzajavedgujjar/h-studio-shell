package pk.falak.linux;

import android.app.Activity;
import android.content.*;
import android.graphics.*;
import android.graphics.pdf.PdfDocument;
import android.os.*;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.json.*;
import static pk.falak.linux.Frost.*;

/** Local-only workbench. No background export, execution, or credential capture. */
final class ProductivityDesk {
    private static final int EXPORT=840, MAX_ITEMS=40;
    final Main a; final SharedPreferences prefs;
    private LinearLayout root, body;
    private int tab=0;
    private String snapshot="",pending;
    private boolean pendingPdf,exporting;
    private final Handler statusTimer=new Handler(Looper.getMainLooper());
    private TextView statusText;
    private final Runnable statusTick=new Runnable(){public void run(){if(body!=null&&tab==4&&statusText!=null){statusText.setText(statusSummary());statusTimer.postDelayed(this,2000);}}};
    private final String[] tabs={"Workspace","Notes & snippets","Terminal history","Guide search","Task status"};
    private final int[] pages={1,5,7,8,9,10,11,6,12,13,14,15,16,17,18,20,21,22,23};
    private final String[] shortcuts={"Terminal","AI Agent","Files","Applications","Text Editor","System Monitor","Linux Commands","Software update","VPN","Wi-Fi Diagnostics","Projects & Files","Developer Suite","Network Workbench","System Workbench","Local Security Lab","Split Workspace","Local GUI","Offline AI","Local Services"};
    ProductivityDesk(Main a){this.a=a;prefs=a.getSharedPreferences("productivity_desk",Context.MODE_PRIVATE);}
    View show(){
        root=a.col();a.box(root,a.width()>700?20:12,12);a.add(root,a.title("Productivity Desk","LOCAL WORKSPACE"));
        a.add(root,a.txt("Organize your work, search terminal history and switch between tools. Nothing runs automatically.",12,SILVER,false),WRAP,5);
        LinearLayout strip=a.row();
        for(int i=0;i<tabs.length;i++){final int index=i;a.add(strip,a.button(tabs[i],12,ICE,TINT,HAIR,v->{tab=index;render();}),WRAP,42,4,0,0);}
        a.add(root,a.strip(strip),45,10);
        body=a.col();a.fill(root,a.scrolling(body),6);render();return root;
    }
    void detach(){statusTimer.removeCallbacks(statusTick);statusText=null;root=null;body=null;snapshot="";}
    private void render(){
        if(body==null)return;
        statusTimer.removeCallbacks(statusTick);statusText=null;body.removeAllViews();
        switch(tab){case 1:showNotes();break;case 2:showHistory();break;case 3:showGuide();break;case 4:showStatus();break;default:showWorkspace();}
    }
    private void headline(LinearLayout c,String title,String detail){a.add(c,a.txt(title,17,SNOW,true));a.add(c,a.txt(detail,12,SILVER,false),WRAP,5);}
    private TextView act(String title,Runnable r){return a.button(title,13,ICE,TINT,HAIR,v->r.run());}
    private void action(LinearLayout c,String title,Runnable r){a.add(c,act(title,r),42,8);}
    private void group(LinearLayout target,LinearLayout left,LinearLayout right){
        if(a.width()>=700){LinearLayout row=a.row();row.setGravity(Gravity.TOP);a.grow(row,left,WRAP,0);a.grow(row,right,WRAP,10);a.add(target,row,WRAP,8);}
        else{a.add(target,left,WRAP,8);a.add(target,right,WRAP,8);}
    }
    private int lookup(int p){for(int i=0;i<pages.length;i++)if(pages[i]==p)return i;return -1;}
    private Set<String> pins(){return new HashSet<>(prefs.getStringSet("pins",Collections.emptySet()));}
    private void open(int page){
        JSONArray arr=array("recent");JSONArray updated=new JSONArray();updated.put(page);
        for(int i=0;i<arr.length()&&updated.length()<5;i++)if(arr.optInt(i)!=page&&lookup(arr.optInt(i))>=0)updated.put(arr.optInt(i));
        prefs.edit().putString("recent",updated.toString()).apply();a.go(page);
    }
    private void shortcut(LinearLayout parent,int i,boolean pinned){
        LinearLayout r=a.row();a.grow(r,act(shortcuts[i],()->open(pages[i])),42,0);
        a.add(r,a.button(pinned?"★":"☆",20,ICE,TINT,HAIR,v->{Set<String>s=pins();String k=""+pages[i];if(s.contains(k))s.remove(k);else s.add(k);prefs.edit().putStringSet("pins",s).apply();render();}),46,42,5,0,0);
        a.add(parent,r,WRAP,5);
    }
    private void utilityRow(LinearLayout parent,LauncherMenu.Tool tool,boolean pinned){
        LinearLayout r=a.row();a.grow(r,act(tool.name,()->a.sheet(tool.name,tool.desc+"\n\n"+tool.command,"Copy command",false,()->copy(tool.command))),42,0);
        a.add(r,a.button(pinned?"★":"☆",20,ICE,TINT,HAIR,v->{Set<String>s=pins();String k=tool.id();if(s.contains(k))s.remove(k);else s.add(k);prefs.edit().putStringSet("pins",s).apply();render();}),46,42,5,0,0);
        a.add(parent,r,WRAP,5);
    }
    private void showWorkspace(){
        LinearLayout switcher=a.card(14,14,true);
        headline(switcher,"Terminal + AI quick switch","Switch between live terminal sessions and the existing online AI Agent. Open the split workspace for both panes.");
        LinearLayout r=a.row();a.grow(r,act("Terminal",()->open(1)),42,0);a.grow(r,act("AI Agent",()->open(5)),42,6);a.add(switcher,r,WRAP,10);action(switcher,"Split workspace",()->a.go(20));
        LinearLayout favorites=a.card(12,12,false);headline(favorites,"Favorite shortcuts","Tap the star to pin or unpin shortcuts.");
        Set<String> set=pins();boolean any=false;
        for(int i=0;i<pages.length;i++)if(set.contains(""+pages[i])){shortcut(favorites,i,true);any=true;}
        for(LauncherMenu.Tool tool:LauncherMenu.TOOLS)if(tool.utility()&&set.contains(tool.id())){utilityRow(favorites,tool,true);any=true;}
        if(!any)a.add(favorites,a.txt("No favorites yet.",12,MUTED,false),WRAP,7);
        group(body,switcher,favorites);
        LinearLayout recent=a.card(12,12,false);headline(recent,"Recent workspace shortcuts","Pages opened from this desk.");
        JSONArray arr=array("recent");for(int i=0;i<arr.length();i++){int idx=lookup(arr.optInt(i));if(idx>=0)action(recent,shortcuts[idx],()->open(pages[idx]));}
        if(a.launcher!=null){
            a.add(recent,a.cap("RECENT APPLICATIONS",ICE),WRAP,9);
            int listed=0;for(String id:a.launcher.recent())for(LauncherMenu.Tool tool:LauncherMenu.TOOLS)if(tool.utility()&&id.equals(tool.id())){
                if(listed++<5)utilityRow(recent,tool,set.contains(tool.id()));
            }
            if(listed==0)a.add(recent,a.txt("No recent utilities.",12,MUTED,false),WRAP,5);
        }
        if(arr.length()==0)a.add(recent,a.txt("Nothing opened yet.",12,MUTED,false),WRAP,7);
        LinearLayout all=a.card(12,12,false);headline(all,"Workspace shortcuts","Your existing application pages.");
        for(int i=0;i<pages.length;i++)shortcut(all,i,set.contains(""+pages[i]));
        group(body,recent,all);
        LinearLayout utilities=a.card(12,12,false);headline(utilities,"Favorite local utilities","Pin common tools; tap to preview and copy the existing utility command without running it.");
        for(LauncherMenu.Tool tool:LauncherMenu.TOOLS)if(tool.utility())utilityRow(utilities,tool,set.contains(tool.id()));
        a.add(body,utilities,WRAP,8);
        LinearLayout help=a.card(12,12,false);
        headline(help,"Keyboard and mouse","Tap the terminal to open the keyboard. Long-press to select/copy text. CTRL and ALT modify the next key; ESC, TAB and Ctrl+C are available in Extra keys. Use the terminal menu to switch sessions, change font size or enter fullscreen. Android hardware keyboards and standard touch controls use the existing terminal input.");
        action(help,"Open Linux Commands",()->open(11));a.add(body,help,WRAP,8);
        a.add(body,a.txt("Offline AI: no local model has been installed or verified. The AI Agent uses its existing online service.",12,MUTED,false),WRAP,12);
    }
    private JSONArray array(String key){try{return new JSONArray(prefs.getString(key,"[]"));}catch(JSONException e){return new JSONArray();}}
    private void showNotes(){
        LinearLayout top=a.card(12,12,true);headline(top,"Notes, bookmarks and snippets","Keep personal notes, URLs, file references or command text. Everything stays in private app storage; snippets can only be copied.");
        action(top,"New note / bookmark / snippet",()->editItem(-1,null));a.add(body,top,WRAP,5);
        JSONArray arr=array("items");
        if(arr.length()==0)a.add(body,a.txt("No saved items.",13,MUTED,false),WRAP,10);
        for(int i=0;i<arr.length();i++){
            JSONObject item=arr.optJSONObject(i);if(item==null)continue;
            final int n=i;LinearLayout c=a.card(12,10,false);
            a.add(c,a.cap(item.optString("kind","Note"),ICE));a.add(c,a.txt(item.optString("name"),16,SNOW,true),WRAP,5);
            TextView preview=a.txt(item.optString("text"),13,SILVER,false);preview.setMaxLines(4);a.add(c,preview,WRAP,5);
            LinearLayout r=a.row();a.grow(r,act("Edit",()->editItem(n,item)),40,0);a.grow(r,act("Copy",()->copy(item.optString("text"))),40,4);a.grow(r,act("Delete",()->a.sheet("Delete item?","This permanently removes the local item.","Delete",true,()->deleteItem(n))),40,4);a.add(c,r,WRAP,7);a.add(body,c,WRAP,7);
        }
        if(arr.length()>0){LinearLayout exports=a.row();a.grow(exports,act("Export text",()->requestExport(notesText(),false)),42,0);a.grow(exports,act("Export PDF",()->requestExport(notesText(),true)),42,6);a.add(body,exports,WRAP,10);}
    }
    private String notesText(){JSONArray arr=array("items");StringBuilder b=new StringBuilder("Productivity Desk – Saved items\n\n");for(int i=0;i<arr.length();i++){JSONObject o=arr.optJSONObject(i);if(o!=null)b.append(o.optString("kind")).append(": ").append(o.optString("name")).append("\n").append(o.optString("text")).append("\n\n");}return b.toString();}
    private void editItem(int index,JSONObject item){
        if(index<0&&array("items").length()>=MAX_ITEMS){a.note("Desk is full (40 items). Delete an unused item first.");return;}
        LinearLayout form=a.col();a.box(form,18,10);
        String[] kinds={"Note","Bookmark","Snippet"};
        Spinner select=new Spinner(a);ArrayAdapter<String> adapter=new ArrayAdapter<>(a,android.R.layout.simple_spinner_item,kinds);adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);select.setAdapter(adapter);
        if(item!=null)for(int i=0;i<kinds.length;i++)if(kinds[i].equals(item.optString("kind")))select.setSelection(i);
        a.add(form,select,45,0);
        EditText name=a.editorField();name.setHint("Title");name.setSingleLine();name.setFilters(new InputFilter[]{new InputFilter.LengthFilter(90)});
        EditText content=a.editorField();content.setHint("Text, bookmark URL or command");content.setMinLines(4);content.setGravity(Gravity.TOP);content.setFilters(new InputFilter[]{new InputFilter.LengthFilter(ProductivityText.ITEM_MAX)});
        if(item!=null){name.setText(item.optString("name"));content.setText(item.optString("text"));}
        a.add(form,name,WRAP,5);a.add(form,content,WRAP,5);
        a.dialog().setTitle(index<0?"Save a local item":"Edit item").setView(form).setNegativeButton("Cancel",null).setPositiveButton("Save",(d,w)->{
            String n=name.getText().toString().trim(),t=content.getText().toString();if(n.isEmpty()||t.trim().isEmpty()){a.note("Title and text cannot be empty.");return;}
            JSONArray arr=array("items");if(index>=arr.length()||index<0&&arr.length()>=MAX_ITEMS)return;
            try{JSONObject o=new JSONObject().put("kind",kinds[select.getSelectedItemPosition()]).put("name",n).put("text",t);if(index<0)arr.put(o);else arr.put(index,o);prefs.edit().putString("items",arr.toString()).apply();render();}catch(JSONException ignored){a.note("Could not save item.");}
        }).show();
    }
    private void deleteItem(int index){JSONArray arr=array("items");arr.remove(index);prefs.edit().putString("items",arr.toString()).apply();render();}
    private void copy(String s){android.content.ClipboardManager c=(android.content.ClipboardManager)a.getSystemService(Context.CLIPBOARD_SERVICE);if(c!=null){c.setPrimaryClip(ClipData.newPlainText("Productivity Desk",s));a.note("Copied. Nothing was executed.");}}
    private void showHistory(){
        LinearLayout c=a.card(12,12,true);headline(c,"Current terminal snapshot","Explicitly capture the selected session's available scrollback (up to 120,000 characters). Secrets may appear in terminal output. This stays in memory until you leave this desk.");
        action(c,"Capture selected session",()->a.sheet("Capture terminal history?","The selected session may contain private messages, file paths or credentials. Capture it only if you want to inspect it here.","Capture",false,()->{
            if(a.shell==null||a.shell.session==null||a.shell.session.getEmulator()==null){a.note("Open a terminal session first.");return;}
            snapshot=ProductivityText.sanitize(ProductivityText.tail(a.shell.session.getEmulator().getScreen().getTranscriptText(),ProductivityText.TRANSCRIPT_MAX));render();a.note("Terminal snapshot captured.");
        }));a.add(body,c,WRAP,6);
        if(snapshot.isEmpty()){a.add(body,a.txt("No terminal snapshot available.",13,MUTED,false),WRAP,10);return;}
        EditText q=a.editorField();q.setSingleLine();q.setHint("Find text in snapshot");q.setFilters(new InputFilter[]{new InputFilter.LengthFilter(200)});a.add(body,q,WRAP,8);
        TextView result=a.mono("Enter a search term.",12,SILVER);result.setTextIsSelectable(true);LinearLayout pane=a.card(10,10,false);a.add(pane,result);a.add(body,pane,WRAP,8);
        q.addTextChangedListener(watch(s->result.setText(ProductivityText.matches(snapshot,s))));
        LinearLayout r=a.row();a.grow(r,act("Export text",()->requestExport(snapshot,false)),42,0);a.grow(r,act("Export PDF",()->requestExport(snapshot,true)),42,6);a.add(body,r,WRAP,8);
        action(body,"Clear snapshot",()->{snapshot="";render();});
    }
    private interface Change{void apply(String t);}
    private TextWatcher watch(Change f){return new TextWatcher(){public void beforeTextChanged(CharSequence x,int s,int c,int n){}public void onTextChanged(CharSequence x,int s,int b,int c){f.apply(x.toString());}public void afterTextChanged(Editable e){}};}
    private void showGuide(){
        CommandGuide guide=new CommandGuide(a);
        LinearLayout c=a.card(12,12,true);headline(c,"Quick command search","Search the existing offline command handbook. Examples are educational text only.");
        action(c,"Open complete handbook",()->open(11));a.add(body,c,WRAP,5);
        EditText q=a.editorField();q.setSingleLine();q.setHint("Command or purpose");q.setFilters(new InputFilter[]{new InputFilter.LengthFilter(120)});a.add(body,q,WRAP,5);
        LinearLayout matches=a.col();a.add(body,matches,WRAP,5);
        Change filter=s->{matches.removeAllViews();String term=s.trim().toLowerCase(Locale.ROOT);int count=0;
            if(term.isEmpty()){a.add(matches,a.txt("Type a search term.",13,MUTED,false));return;}
            for(CommandGuide.Entry e:guide.entries)if(e.searchText().contains(term)){
                if(count++>=20)continue;LinearLayout item=a.card(10,10,false);a.add(item,a.txt(e.name,15,SNOW,true));a.add(item,a.txt(e.use,12,SILVER,false),WRAP,5);a.add(item,a.mono(e.example,12,ICE),WRAP,5);action(item,"Copy example",()->copy(e.example));a.add(matches,item,WRAP,6);
            }if(count==0)a.add(matches,a.txt("No matching commands.",13,MUTED,false));if(count>20)a.add(matches,a.txt("Showing 20 of "+count+" matches.",12,MUTED,false),WRAP,8);
        };q.addTextChangedListener(watch(filter));filter.apply("");
    }
    private String statusSummary(){
        StringBuilder b=new StringBuilder("Running terminal sessions: "+(a.shell==null?0:a.shell.count()));
        if(a.updater!=null)b.append("\n\nSoftware update: ").append(a.updater.downloading?"Downloading · "+a.updater.progress+"%":a.updater.checking?"Checking":a.updater.hasUpdate()?"Available":"Idle");
        if(a.packages!=null)b.append("\n\nPackage manager: ").append(a.packages.busy?"Operation in progress":"Idle");
        if(a.agent!=null)b.append("\n\nAI Agent: ").append(a.agent.busy?"Waiting for reply":"Idle");
        return b.toString();
    }
    private void showStatus(){
        LinearLayout c=a.card(12,12,true);headline(c,"Status center","Live state of existing in-app operations. Refreshes while this page is visible. No new operation is started here.");
        statusText=a.txt(statusSummary(),14,SNOW,false);a.add(c,statusText,WRAP,12);statusTimer.postDelayed(statusTick,2000);
        action(c,"Refresh status",()->statusText.setText(statusSummary()));a.add(body,c,WRAP,8);
        action(body,"Open software update",()->open(6));action(body,"Open package manager",()->open(8));action(body,"System monitor",()->open(10));
    }
    private void requestExport(String content,boolean pdf){
        if(pending!=null||exporting){a.note("An export is already in progress.");return;}
        a.sheet("Export local "+(pdf?"PDF":"text")+"?","Choose where to save this copy. It may contain private information; select a trusted local destination.","Choose file",false,()->{
            if(pending!=null||exporting)return;
            pending=ProductivityText.sanitize(ProductivityText.cap(content,190000));pendingPdf=pdf;
            try{Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType(pdf?"application/pdf":"text/plain");i.putExtra(Intent.EXTRA_TITLE,"Kali-workspace-"+System.currentTimeMillis()+(pdf?".pdf":".txt"));a.startActivityForResult(i,EXPORT);}
            catch(RuntimeException e){pending=null;a.note("No file saver available.");}
        });
    }
    boolean result(int request,int result,Intent data){
        if(request!=EXPORT)return false;
        final String content=pending;final boolean pdf=pendingPdf;pending=null;
        if(result!=Activity.RESULT_OK||data==null||data.getData()==null||content==null)return true;
        final android.net.Uri uri=data.getData();exporting=true;
        new Thread(()->{
            boolean ok=false;
            try(OutputStream out=a.getContentResolver().openOutputStream(uri,"wt")){if(out!=null){if(pdf)writePdf(content,out);else out.write(content.getBytes(StandardCharsets.UTF_8));ok=true;}}
            catch(Exception ignored){}
            final boolean done=ok;a.runOnUiThread(()->{exporting=false;if(!a.isDestroyed())a.note(done?"Export saved.":"Export failed.");});
        },"desk-export").start();return true;
    }
    static void writePdf(String text,OutputStream out)throws IOException{
        PdfDocument doc=new PdfDocument();
        try{
            Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setTypeface(Typeface.MONOSPACE);p.setTextSize(10);p.setColor(Color.BLACK);
            ArrayList<String> lines=ProductivityText.wrap(text,82);
            int page=1;
            for(int offset=0;offset<lines.size();offset+=48){
                if(page>500)throw new IOException("Report too long.");
                PdfDocument.Page sheet=doc.startPage(new PdfDocument.PageInfo.Builder(595,842,page++).create());
                Canvas canvas=sheet.getCanvas();canvas.drawColor(Color.WHITE);canvas.drawText("H Studio Shell · Local workspace export",40,38,p);canvas.drawText("Page "+(page-1),490,38,p);
                for(int j=offset;j<Math.min(offset+48,lines.size());j++)canvas.drawText(lines.get(j),40,70+15*(j-offset),p);
                doc.finishPage(sheet);
            }doc.writeTo(out);
        }finally{doc.close();}
    }
}
