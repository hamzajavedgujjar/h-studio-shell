package pk.falak.linux;

import android.app.AlertDialog;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.Typeface;
import android.text.*;
import android.text.style.ForegroundColorSpan;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.*;
import org.json.*;
import static pk.falak.linux.Frost.*;

final class DeveloperSuite {
    private final Main a;
    private LinearLayout body;
    private WebView preview;
    private volatile Process running;
    private volatile int generation;
    private final ThreadLocal<Integer> taskGeneration=new ThreadLocal<>();
    private String source="", path="", scratch="", other="";
    private static final int LIMIT=262144, OUTPUT=32768;
    private static final Pattern TOKEN=Pattern.compile("(?m)#[^\\n]*|//[^\\n]*|/\\*[\\s\\S]*?\\*/|\"(?:\\\\.|[^\"\\\\])*\"|'(?:\\\\.|[^'\\\\])*'|\\b(?:class|def|function|import|from|return|const|let|var|if|else|for|while|try|catch|public|private|static|void|new|true|false|null|None|async|await|SELECT|FROM|WHERE)\\b|\\b\\d+(?:\\.\\d+)?\\b");
    DeveloperSuite(Main a){this.a=a;}
    View show(){
        LinearLayout root=a.col(); a.box(root,16,12);
        a.add(root,a.txt("Developer suite",26,SNOW,true));
        a.add(root,a.txt("Local workspace · code and data utilities",13,SILVER,false),WRAP,5);
        LinearLayout tabs=a.row();
        String[] labels={"Editor","JSON","Diff","HTML","SQLite","Git","Checks","Snippets"};
        for(int i=0;i<labels.length;i++){final int n=i;a.add(tabs,btn(labels[i],()->open(n)),90,42,i==0?0:6,0,0);}
        a.add(root,a.strip(tabs),46,10);
        body=a.col();a.add(root,a.scrolling(body),MATCH,0,0,8,1);open(0);return root;
    }
    void detach(){generation++; Process p=running;if(p!=null)p.destroy(); if(preview!=null){preview.stopLoading();preview.destroy();preview=null;}body=null;}
    private TextView btn(String title,Runnable action){return a.button(title,13,ICE,TINT,HAIR,v->action.run());}
    private void open(int page){if(body==null)return;generation++;Process p=running;if(p!=null)p.destroy();if(preview!=null){preview.destroy();preview=null;}body.removeAllViews();
        switch(page){case 0:editor();break;case 1:json();break;case 2:diff();break;case 3:html();break;case 4:sqlite();break;case 5:git();break;case 6:checks();break;case 7:snippets();break;}
    }
    private void label(String text){a.add(body,a.txt(text,14,SILVER,false),WRAP,8);}
    private EditText field(String hint,String value,boolean multiline){
        EditText e=a.editorField();e.setHint(hint);e.setText(value);e.setTextSize(14);e.setTypeface(Typeface.MONOSPACE);
        e.setSingleLine(!multiline);if(multiline){e.setGravity(Gravity.TOP|Gravity.LEFT);e.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE|android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);}
        e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(LIMIT)});a.add(body,e,multiline?220:54,6);return e;
    }
    private String str(EditText e){return e.getText().toString();}
    private void action(String name,Runnable run){a.add(body,btn(name,run),46,7);}
    private TextView output(){TextView o=a.mono("",13,SNOW);o.setTextIsSelectable(true);a.box(o,12,12);o.setBackground(a.glass(12,false));a.add(body,o,WRAP,10);return o;}
    private void result(TextView o,String s){o.setText(s);}
    private void watch(EditText e,java.util.function.Consumer<String> update,boolean color){
        e.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int st,int c,int af){}
            public void onTextChanged(CharSequence s,int st,int b,int c){}
            public void afterTextChanged(Editable x){update.accept(x.toString()); if(color)highlight(x);}
        });if(color)highlight(e.getText());
    }
    private static final class SyntaxColor extends ForegroundColorSpan{SyntaxColor(int c){super(c);}}
    private void highlight(Editable x){for(SyntaxColor c:x.getSpans(0,x.length(),SyntaxColor.class))x.removeSpan(c);
        if(x.length()>LIMIT)return;
        Matcher m=TOKEN.matcher(x);int count=0;while(m.find()&&count++<4000){
            String s=m.group();int col=s.startsWith("#")||s.startsWith("//")||s.startsWith("/*")?0xff7ba58a:s.startsWith("\"")||s.startsWith("'")?0xffdeac63:Character.isDigit(s.charAt(0))?0xffcf8bea:a.skin().accent;
            x.setSpan(new SyntaxColor(col),m.start(),m.end(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
    }
    private File home() throws IOException{return new File(a.kit.linux,"root").getCanonicalFile();}
    private File file(String input,boolean mustExist)throws IOException{return DeveloperSuiteLogic.resolve(home(),input,mustExist);}
    private String guest(File f)throws IOException{return "/root/"+home().toPath().relativize(f.toPath()).toString().replace(File.separatorChar,'/');}
    private String read(File f)throws IOException{if(!f.isFile()||f.length()>LIMIT)throw new IOException("Select a regular text file up to 256 KiB.");try(InputStream in=new FileInputStream(f)){ByteArrayOutputStream b=new ByteArrayOutputStream();byte[] x=new byte[8192];int n;while((n=in.read(x))!=-1){if(b.size()+n>LIMIT)throw new IOException("File too large");b.write(x,0,n);}byte[] bytes=b.toByteArray();for(byte v:bytes)if(v==0)throw new IOException("Binary file is not text.");return new String(bytes,StandardCharsets.UTF_8);}}
    private void editor(){label("Edit regular non-hidden files inside your Linux home. Syntax highlighting does not alter file contents.");
        EditText p=field("Path in /root, e.g. project/main.py",path,false), e=field("Code",source,true);watch(p,s->path=s,false);watch(e,s->source=s,true);
        TextView o=output();
        action("Open local file",()->{try{e.setText(read(file(str(p),true)));result(o,"Opened.");}catch(Exception x){result(o,x.getMessage());}});
        action("Save file",()->{try{File f=file(str(p),false);if(f.exists())a.sheet("Overwrite file?","Replace the selected guest-home file with editor contents?","Save",false,()->save(p,e,o));else save(p,e,o);}catch(Exception x){result(o,x.getMessage());}});
    }
    private void save(EditText p,EditText e,TextView o){try{File f=file(str(p),false);if(f.exists()&&!f.isFile())throw new IOException("Not a regular file.");File parent=f.getParentFile();if(!parent.isDirectory())throw new IOException("Parent folder does not exist.");byte[] b=str(e).getBytes(StandardCharsets.UTF_8);if(b.length>LIMIT)throw new IOException("File too large.");
        File tmp=File.createTempFile(".devsuite-",".tmp",parent);try{try(FileOutputStream out=new FileOutputStream(tmp)){out.write(b);out.getFD().sync();}if(!tmp.renameTo(f))throw new IOException("Save failed.");}finally{tmp.delete();}result(o,"Saved "+guest(f));}catch(Exception x){result(o,x.getMessage());}}
    private void json(){label("Format or validate JSON locally. Nothing is uploaded.");
        EditText e=field("JSON",source,true);TextView o=output();
        action("Validate",()->{try{parse(str(e));result(o,"Valid JSON.");}catch(Exception x){result(o,"Invalid JSON: "+x.getMessage());}});
        action("Format",()->{try{Object v=parse(str(e));e.setText(v instanceof JSONObject?((JSONObject)v).toString(2):v instanceof JSONArray?((JSONArray)v).toString(2):v instanceof String?JSONObject.quote((String)v):String.valueOf(v));result(o,"Formatted.");}catch(Exception x){result(o,x.getMessage());}});
    }
    private Object parse(String s)throws JSONException,IOException{DeveloperSuiteLogic.validateJson(s); JSONTokener t=new JSONTokener(s);Object v=t.nextValue();if(t.nextClean()!=0)throw new JSONException("Unexpected trailing content.");return v;}
    private void diff(){label("Compare two text versions line by line.");
        EditText x=field("Original",source,true), y=field("Modified",other,true);watch(y,s->other=s,false);TextView o=output();action("Compare",()->{try{result(o,DeveloperSuiteLogic.diff(str(x),str(y)));}catch(Exception ex){result(o,ex.getMessage());}});
    }
    private void html(){label("Static HTML preview. Scripts, network links, and access to local files are disabled.");EditText e=field("HTML",source,true);
        action("Preview",()->{if(preview!=null){body.removeView(preview);preview.destroy();}preview=new WebView(a);WebSettings s=preview.getSettings();s.setJavaScriptEnabled(false);s.setAllowFileAccess(false);s.setAllowContentAccess(false);s.setBlockNetworkLoads(true);s.setDomStorageEnabled(false);s.setAllowFileAccessFromFileURLs(false);s.setAllowUniversalAccessFromFileURLs(false);preview.setWebViewClient(new WebViewClient(){public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){return true;}public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest r){return new WebResourceResponse("text/plain","UTF-8",new ByteArrayInputStream(new byte[0]));}});a.add(body,preview,350,10);preview.loadDataWithBaseURL(null,str(e),"text/html","UTF-8",null);});
    }
    private void sqlite(){label("Inspect a local SQLite database read-only. Up to 30 rows, 12 columns, no custom SQL.");EditText p=field("Database in /root, e.g. notes.db","",false), table=field("Table name","",false);TextView o=output();
        action("List tables",()->{String selected=str(p);async(o,()->db(selected,null));});
        action("Read table",()->{String selected=str(p),name=str(table);async(o,()->db(selected,name));});
    }
    private String db(String p,String t)throws Exception{File f=file(p,true);if(!f.isFile())throw new IOException("Select a database file.");
        try(SQLiteDatabase db=SQLiteDatabase.openDatabase(f.toString(),null,SQLiteDatabase.OPEN_READONLY)){StringBuilder b=new StringBuilder();if(t==null){try(Cursor c=db.rawQuery("SELECT name FROM sqlite_master WHERE type='table' ORDER BY name LIMIT 100",null)){while(c.moveToNext())b.append(c.getString(0)).append('\n');}return b.length()==0?"No tables.":b.toString();}
            try(Cursor m=db.rawQuery("SELECT name FROM sqlite_master WHERE type='table' AND name=?",new String[]{t})){if(!m.moveToFirst())throw new IOException("Table not found.");}
            String safe=t.replace("\"","\"\"");try(Cursor c=db.rawQuery("SELECT * FROM \""+safe+"\" LIMIT 30",null)){int n=Math.min(12,c.getColumnCount());for(int i=0;i<n;i++)b.append(c.getColumnName(i)).append(" | ");b.append('\n');while(c.moveToNext()){for(int i=0;i<n;i++){String v=c.getType(i)==Cursor.FIELD_TYPE_BLOB?"[BLOB]":c.isNull(i)?"NULL":c.getString(i);b.append(v.substring(0,Math.min(v.length(),160)).replace('\n',' ')).append(" | ");}b.append('\n');if(b.length()>OUTPUT)break;}}return b.toString();}
    }
    private void git(){label("Inspect your own guest-home Git checkout. No fetch, commit, hooks, or external diff.");EditText p=field("Repository directory","project",false);TextView o=output();
        action("Git status",()->gitRun(o,str(p),false));action("Git diff",()->gitRun(o,str(p),true));}
    private void gitRun(TextView o,String path,boolean diff){async(o,()->{File dir=file(path,true);File meta=new File(dir,".git");if(!dir.isDirectory()||!meta.isDirectory()||!meta.getCanonicalFile().equals(meta.getAbsoluteFile()))throw new IOException("Select a local repository with its own .git directory.");if(!tool("usr/bin/git"))throw new IOException("Git is not installed in this workspace.");
        ArrayList<String> cmd=new ArrayList<>(Arrays.asList("/usr/bin/env","GIT_CONFIG_NOSYSTEM=1","GIT_CONFIG_GLOBAL=/dev/null","GIT_OPTIONAL_LOCKS=0","/usr/bin/git","--no-pager","-C",guest(dir),"-c","core.hooksPath=/dev/null","-c","core.fsmonitor=false","-c","core.untrackedCache=false"));
        // Ignore arbitrary repository configuration, which could define filters or executable helpers.
        File config=new File(meta,"config");if(config.exists()&&(!config.isFile()||config.length()>65536||!config.getCanonicalFile().equals(config.getAbsoluteFile())))throw new IOException("Repository configuration is not supported safely.");
        if(config.isFile()){String c=read(config).toLowerCase(Locale.ROOT);if(c.contains("[include")||c.contains("[filter")||c.contains("[diff")||c.contains("[core")&&(c.contains("worktree")||c.contains("fsmonitor")||c.contains("attributesfile"))||c.contains("[submodule")||c.contains("[extensions"))throw new IOException("Repository custom configuration needs review before inspection.");}
        if(diff)Collections.addAll(cmd,"diff","--no-ext-diff","--no-textconv","--no-color","--ignore-submodules=all","--");else Collections.addAll(cmd,"status","--short","--untracked-files=normal","--ignore-submodules=all");return exec(cmd.toArray(new String[0]));});}
    private void checks(){label("Syntax checks use installed tools without executing your script. Select a file in your guest home.");EditText p=field("Local .py or .sh file",path,false);TextView o=output();
        action("Python syntax (AST)",()->{String selected=str(p);async(o,()->{File f=file(selected,true);if(!f.isFile()||!f.getName().endsWith(".py"))throw new IOException("Select a Python file.");if(!tool("usr/bin/python3"))throw new IOException("Python 3 is not installed.");return exec("/usr/bin/python3","-I","-c","import ast, pathlib, sys; ast.parse(pathlib.Path(sys.argv[1]).read_text(encoding='utf-8')); print('Python syntax OK')",guest(f));});});
        action("Bash syntax",()->{String selected=str(p);async(o,()->{File f=file(selected,true);if(!f.isFile()||!f.getName().endsWith(".sh"))throw new IOException("Select a shell script.");if(!tool("bin/bash")&&!tool("usr/bin/bash"))throw new IOException("Bash not installed.");return exec("/bin/bash","--noprofile","--norc","-n","--",guest(f));});});
        action("Run trusted Python test file",()->{String selected=str(p);a.sheet("Run local test code?","This executes your selected Python test file inside the Linux guest. Only continue for code you wrote or explicitly trust.","Run test",false,()->async(o,()->{File f=file(selected,true);if(!f.isFile()||!f.getName().endsWith(".py"))throw new IOException("Select a Python test file.");if(!tool("usr/bin/python3"))throw new IOException("Python 3 is not installed.");return exec("/usr/bin/python3","-I",guest(f));}));});
    }
    private void snippets(){label("Private local scratchpad. Save reusable snippets; no automatic execution.");
        android.content.SharedPreferences prefs=a.getSharedPreferences("developer_suite",0);if(scratch.isEmpty())scratch=prefs.getString("scratch","");EditText e=field("Snippet or notes",scratch,true);watch(e,s->scratch=s,false);action("Save snippets",()->{prefs.edit().putString("scratch",str(e)).apply();a.note("Saved locally.");});
    }
    private boolean tool(String rel){return new File(a.kit.linux,rel).exists();}
    private interface Job{String run()throws Exception;}
    private void async(TextView o,Job job){int g=++generation;Process p=running;if(p!=null)p.destroy();result(o,"Working…");new Thread(()->{String s;taskGeneration.set(g);try{if(g!=generation)return;s=job.run();}catch(Exception x){s="Error: "+x.getMessage();}final String value=s;a.runOnUiThread(()->{if(g==generation&&body!=null)result(o,value);});},"developer-work").start();}
    private String exec(String... cmd)throws Exception{Integer token=taskGeneration.get();if(token!=null&&token!=generation)throw new IOException("Cancelled.");RuntimeKit k=a.kit;ProcessBuilder pb=new ProcessBuilder(k.args(cmd));pb.directory(k.base);pb.redirectErrorStream(true);pb.environment().clear();for(String s:k.environment()){int i=s.indexOf('=');pb.environment().put(s.substring(0,i),s.substring(i+1));}
        Process p=pb.start();running=p;if(token!=null&&token!=generation){p.destroy();if(running==p)running=null;throw new IOException("Cancelled.");}try{p.getOutputStream().close();ByteArrayOutputStream b=new ByteArrayOutputStream();Thread reader=new Thread(()->{try(InputStream in=p.getInputStream()){byte[] x=new byte[2048];int n;while((n=in.read(x))!=-1){int size=Math.min(n,OUTPUT-b.size());if(size>0)b.write(x,0,size);}}catch(IOException ignored){}});reader.start();
        if(!p.waitFor(25,java.util.concurrent.TimeUnit.SECONDS)){p.destroyForcibly();reader.join(1500);return "Timed out. Output:\n"+b.toString("UTF-8");}
        reader.join(1500);return "Exit "+p.exitValue()+"\n"+b.toString("UTF-8")+(b.size()>=OUTPUT?"\n[Output limited]":"");
        }finally{if(running==p)running=null;p.destroy();}
    }
}
