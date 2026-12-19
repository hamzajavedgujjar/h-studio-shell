package pk.falak.linux;

import android.app.*;
import android.content.*;
import android.database.Cursor;
import android.graphics.*;
import android.graphics.pdf.PdfRenderer;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

final class AdvancedFiles {
    static final int IMPORT=801, EXPORT=802, BACKUP=803, RESTORE=804, PREVIEW=805;
    final Main a;
    final ExecutorService worker=Executors.newSingleThreadExecutor();
    LinearLayout screen, body;
    File base, current, pending;
    String restoreName;
    boolean active, busy;
    AdvancedFiles(Main a){this.a=a;}
    View show(){
        active=true;
        screen=a.col();body=a.col();a.box(body,12,10);
        a.add(screen,a.scrolling(body),Frost.MATCH,0);
        try{
            GuestFiles guest=new GuestFiles(a.kit.linux);
            File home=guest.checked(guest.home);
            if(!home.isDirectory())throw new IOException("Guest home is unavailable.");
            base=guest.checked(new File(home,"HamzaProjects"));
            if(!base.exists()&&!base.mkdir())throw new IOException("Could not create project workspace.");
            if(!base.isDirectory())throw new IOException("Project location is not a directory.");
            if(current==null||!current.isDirectory())current=base;
            AdvancedFilesSafe.checked(base,current);render();
        }catch(Exception e){a.add(body,a.txt(message(e),15,Frost.SNOW,false));}
        return screen;
    }
    void detach(){active=false;}
    static String lines(List<String> values){StringBuilder text=new StringBuilder();for(String s:values){if(text.length()>0)text.append("\n");text.append(s);}return text.toString();}
    String message(Throwable e){String m=e.getMessage();return m==null?"Operation could not be completed.":m;}
    TextView action(String s,Runnable r){return a.button(s,13,Frost.SNOW,Frost.TINT,Frost.HAIR,v->{if(busy){a.note("Please wait for the current operation.");return;}r.run();});}
    void pair(String s,Runnable one,String t,Runnable two){LinearLayout r=a.row();a.grow(r,action(s,one),42,0);a.grow(r,action(t,two),42,6);a.add(body,r,42,6);}
    void render(){
        if(!active||body==null)return;body.removeAllViews();
        a.add(body,a.txt("Projects & files",24,Frost.SNOW,true));
        a.add(body,a.txt("Local Linux guest workspace · /root/HamzaProjects",12,Frost.SILVER,false),Frost.WRAP,3);
        a.add(body,a.txt(current.equals(base)?"Projects":current.getPath().substring(base.getPath().length()+1),14,Frost.ICE,true),Frost.WRAP,10);
        if(busy){a.add(body,a.txt("Working…",14,Frost.ICE,true));return;}
        if(current.equals(base)){
            pair("New project",()->askName("New project","",n->run("Project created",()->{AdvancedFilesSafe.fresh(base,base,n,true);return null;})),"Restore ZIP",()->askName("Restore as a new project","Restored-project",n->{restoreName=n;picker(RESTORE,false,"application/zip",null);}));
        }else{
            pair("Up",()->{current=current.getParentFile();render();},"New folder",()->askName("New folder","",n->run("Folder created",()->{AdvancedFilesSafe.fresh(base,current,n,true);return null;})));
            pair("New text file",()->askName("New file","notes.txt",n->run("File created",()->{AdvancedFilesSafe.fresh(base,current,n,false);return null;})),"Import document",()->{pending=current;picker(IMPORT,false,"*/*",null);});
            pair("Backup project",()->{try{pending=project();picker(BACKUP,true,"application/zip",pending.getName()+".zip");}catch(Exception e){a.info("Backup",message(e));}},"Search files",()->askName("Search by file name","",q->search(q)));
        }
        pair("Storage usage",()->run("Storage",()->{long bytes=AdvancedFilesSafe.usage(base,current,new AdvancedFilesSafe.Budget());return (bytes/1024)+" KiB in this folder\n"+(base.getUsableSpace()/1024/1024)+" MiB free on device";}),"Preview ZIP",()->picker(PREVIEW,false,"application/zip",null));
        a.add(body,a.txt("Backups exclude hidden and sensitive-named files; review project contents before exporting. Projects remain local unless you choose an export destination.",12,Frost.SILVER,false),Frost.WRAP,10);
        try{
            File[] list=AdvancedFilesSafe.list(base,current);int shown=0;
            for(File f:list){if(current.equals(base)&&!f.isDirectory())continue;if(++shown>500){a.add(body,a.txt("More files exist. Use Search.",13,Frost.SILVER,false));break;}
                LinearLayout r=a.row();TextView t=action((f.isDirectory()?"Folder  ":"File  ")+f.getName(),()->{if(f.isDirectory()){current=f;render();}else fileMenu(f);});
                t.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);a.grow(r,t,48,0);
                a.add(r,action("⋯",()->fileMenu(f)),48,48,6,0,0);a.add(body,r,48,5);
            }
            if(shown==0)a.add(body,a.txt("No visible files yet.",14,Frost.SILVER,false),Frost.WRAP,12);
        }catch(Exception e){a.add(body,a.txt(message(e),14,Frost.SILVER,false));}
    }
    File project()throws IOException{File f=AdvancedFilesSafe.checked(base,current);if(f.equals(base))throw new IOException("Open a project first.");while(!f.getParentFile().equals(base))f=f.getParentFile();return f;}
    interface NameAction{void accept(String n);}
    void askName(String title,String initial,NameAction then){
        EditText e=a.editorField();e.setSingleLine(true);e.setText(initial);
        AlertDialog d=a.dialog().setTitle(title).setView(e).setNegativeButton("Cancel",null).setPositiveButton("OK",(x,y)->then.accept(e.getText().toString().trim())).create();d.show();
    }
    interface Task{String run()throws Exception;}
    void run(String title,Task task){
        if(busy)return;busy=true;render();
        worker.execute(()->{String result=null,error=null;try{result=task.run();}catch(Exception e){error=message(e);}final String answer=result,fail=error;
            a.h.post(()->{busy=false;if(active){render();if(fail!=null)a.info("Could not complete",fail);else if(answer!=null)a.info(title,answer);else a.note(title);}});
        });
    }
    void search(String query){
        if(query.trim().isEmpty()){a.note("Enter a name to search.");return;}
        final File start=current;run("Search results",()->{ArrayList<String> hits=new ArrayList<>();find(start,query.toLowerCase(Locale.ROOT),hits,new AdvancedFilesSafe.Budget());return hits.isEmpty()?"No matches":lines(hits);});
    }
    void find(File dir,String q,List<String> hits,AdvancedFilesSafe.Budget b)throws IOException{
        for(File f:AdvancedFilesSafe.list(base,dir)){b.entry();if(hits.size()>=100)return;
            if(f.getName().toLowerCase(Locale.ROOT).contains(q))hits.add(f.getPath().substring(base.getPath().length()+1));
            if(f.isDirectory())find(f,q,hits,b);
        }
    }
    void fileMenu(File f){
        String[] choices=f.isDirectory()?new String[]{"Open folder","Rename","Copy to folder","Move to folder","Export ZIP"}:new String[]{"Preview","Rename","Copy to folder","Move to folder","Export file"};
        a.dialog().setTitle(f.getName()).setItems(choices,(d,i)->{
            if(i==0){if(f.isDirectory()){current=f;render();}else view(f);}
            else if(i==1)askName("Rename",f.getName(),n->run("Renamed",()->{File dst=AdvancedFilesSafe.child(base,f.getParentFile(),n);if(dst.exists()||!AdvancedFilesSafe.checked(base,f).renameTo(dst))throw new IOException("Destination exists or rename failed.");return null;}));
            else if(i==2||i==3)destination(f,i==3);
            else{pending=f;picker(f.isDirectory()?BACKUP:EXPORT,true,f.isDirectory()?"application/zip":"application/octet-stream",f.getName()+(f.isDirectory()?".zip":""));}
        }).show();
    }
    void destination(File f,boolean move){
        askName((move?"Move":"Copy")+" to project folder (relative path)","",n->run(move?"Moved":"Copied",()->{
            File dir=base;for(String segment:AdvancedFilesSafe.path(n).split("/"))dir=AdvancedFilesSafe.child(base,dir,segment);
            if(!dir.isDirectory())throw new IOException("Destination folder does not exist.");
            File dst=AdvancedFilesSafe.child(base,dir,f.getName());
            if(dst.exists()||dst.equals(f)||dst.getPath().startsWith(f.getPath()+File.separator))throw new IOException("Invalid or existing destination.");
            if(move){if(!AdvancedFilesSafe.checked(base,f).renameTo(dst))throw new IOException("Move failed.");}
            else AdvancedFilesSafe.copy(base,f,dst,new AdvancedFilesSafe.Budget());return null;
        }));
    }
    void picker(int code,boolean create,String mime,String name){
        try{Intent i=new Intent(create?Intent.ACTION_CREATE_DOCUMENT:Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType(mime);if(name!=null)i.putExtra(Intent.EXTRA_TITLE,name);a.startActivityForResult(i,code);}
        catch(Exception e){a.info("Document picker",message(e));}
    }
    boolean result(int request,int result,Intent data){
        if(request<801||request>805)return false;
        if(result!=Activity.RESULT_OK||data==null||data.getData()==null)return true;
        final Uri uri=data.getData();final File file=pending;final String name=restoreName;
        if(request==IMPORT)run("Imported",()->{
            String raw="document";try(Cursor c=a.getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){if(c!=null&&c.moveToFirst())raw=c.getString(0);}
            File dst=AdvancedFilesSafe.fresh(base,file,raw,false);
            try(InputStream in=input(uri);OutputStream out=new FileOutputStream(dst)){AdvancedFilesSafe.transfer(in,out,new AdvancedFilesSafe.Budget(),AdvancedFilesSafe.MAX_FILE);}
            catch(Exception e){dst.delete();throw e;}return null;
        });
        if(request==EXPORT)run("Exported",()->{try(InputStream in=new FileInputStream(AdvancedFilesSafe.checked(base,file));OutputStream out=output(uri)){AdvancedFilesSafe.transfer(in,out,new AdvancedFilesSafe.Budget(),AdvancedFilesSafe.MAX_FILE);}return null;});
        if(request==BACKUP)run("Archive exported",()->{try(OutputStream out=output(uri)){AdvancedFilesSafe.archive(base,file,out);}return null;});
        if(request==PREVIEW)run("ZIP contents",()->lines(AdvancedFilesSafe.unpack(base,null,input(uri))));
        if(request==RESTORE)run("Project restored",()->{
            File folder=AdvancedFilesSafe.fresh(base,base,name,true);
            try{AdvancedFilesSafe.unpack(base,folder,input(uri));}catch(Exception e){AdvancedFilesSafe.erase(base,folder);throw e;}return null;
        });
        return true;
    }
    InputStream input(Uri u)throws IOException{InputStream in=a.getContentResolver().openInputStream(u);if(in==null)throw new IOException("Cannot open document.");return in;}
    OutputStream output(Uri u)throws IOException{OutputStream out=a.getContentResolver().openOutputStream(u,"wt");if(out==null)throw new IOException("Cannot write document.");return out;}
    void view(File f){
        String n=f.getName().toLowerCase(Locale.ROOT);
        if(n.endsWith(".zip")){run("ZIP contents",()->lines(AdvancedFilesSafe.unpack(base,null,new FileInputStream(AdvancedFilesSafe.checked(base,f)))));return;}
        if(n.endsWith(".png")||n.endsWith(".jpg")||n.endsWith(".jpeg")||n.endsWith(".webp")||n.endsWith(".pdf")){
            if(busy)return;busy=true;render();worker.execute(()->{Bitmap bitmap=null;String err=null;
                try{File file=AdvancedFilesSafe.checked(base,f);if(file.length()>AdvancedFilesSafe.MAX_FILE)throw new IOException("File too large.");
                    if(n.endsWith(".pdf")){
                        try(ParcelFileDescriptor fd=ParcelFileDescriptor.open(file,ParcelFileDescriptor.MODE_READ_ONLY);PdfRenderer pdf=new PdfRenderer(fd);PdfRenderer.Page page=pdf.openPage(0)){
                            float scale=Math.min(1600f/page.getWidth(),1600f/page.getHeight());bitmap=Bitmap.createBitmap(Math.max(1,(int)(page.getWidth()*scale)),Math.max(1,(int)(page.getHeight()*scale)),Bitmap.Config.ARGB_8888);bitmap.eraseColor(Color.WHITE);page.render(bitmap,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);}
                    }else{BitmapFactory.Options opts=new BitmapFactory.Options();opts.inJustDecodeBounds=true;BitmapFactory.decodeFile(file.getPath(),opts);int size=Math.max(opts.outWidth,opts.outHeight);if(size<=0)throw new IOException("Image not recognized.");opts.inSampleSize=1;while(size/opts.inSampleSize>1600)opts.inSampleSize*=2;opts.inJustDecodeBounds=false;bitmap=BitmapFactory.decodeFile(file.getPath(),opts);if(bitmap==null)throw new IOException("Could not decode image.");}
                }catch(Exception e){err=message(e);}final Bitmap image=bitmap;final String error=err;
                a.h.post(()->{busy=false;if(active){render();if(error!=null)a.info("Preview",error);else{ImageView v=new ImageView(a);v.setImageBitmap(image);v.setAdjustViewBounds(true);a.dialog().setTitle(f.getName()+(n.endsWith(".pdf")?" · Page 1":"")).setView(v).setPositiveButton("Close",null).show();}}});
            });return;
        }
        run(f.getName(),()->{File file=AdvancedFilesSafe.checked(base,f);if(file.length()>GuestFiles.TEXT_LIMIT)throw new IOException("Text preview supports up to 1 MB.");
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();try(InputStream in=new FileInputStream(file)){AdvancedFilesSafe.transfer(in,bytes,new AdvancedFilesSafe.Budget(),GuestFiles.TEXT_LIMIT);}return GuestFiles.text(bytes.toByteArray());});
    }
}
