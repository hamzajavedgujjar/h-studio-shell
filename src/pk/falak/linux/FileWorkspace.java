package pk.falak.linux;

import android.app.AlertDialog;
import android.graphics.Typeface;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import static pk.falak.linux.Frost.*;

final class FileWorkspace {
    final Main a;
    GuestFiles fs; File current; int limit=100;
    FileWorkspace(Main a){this.a=a;}
    boolean init(){try{if(fs==null)fs=new GuestFiles(a.kit.linux);if(current==null)current=fs.home;if(!current.isDirectory())current=fs.home;return true;}catch(IOException e){return false;}}
    View filePage(){
        LinearLayout p=a.col();a.box(p,a.pad(),12);a.add(p,a.title("Files","LINUX FILE MANAGER"));
        if(!init()){a.add(p,a.txt("Linux workspace unavailable.",14,ROSE,false));return a.scrolling(p);}
        try{fs.checked(current);}catch(IOException e){current=fs.home;}
        LinearLayout bar=a.row();
        a.grow(bar,a.button("Home",13,ICE,TINT,HAIR,v->{current=fs.home;limit=100;a.go(7);}),42,0);
        a.grow(bar,a.button("Up",13,ICE,TINT,HAIR,v->{if(!current.equals(fs.root)){current=current.getParentFile();limit=100;a.go(7);}}),42,6);
        a.grow(bar,a.button("Refresh",13,SILVER,TINT,HAIR,v->a.go(7)),42,6);a.add(p,bar,WRAP,12);
        try{a.add(p,a.mono(fs.label(current),13,ICE),WRAP,10);}catch(IOException ignored){}
        if(fs.writable(current)){LinearLayout actions=a.row();a.grow(actions,a.button("+ Folder",12,ICE,TINT,HAIR,v->newItem(true,false)),38,0);a.grow(actions,a.button("+ File",12,ICE,TINT,HAIR,v->newItem(false,false)),38,6);a.add(p,actions,WRAP,8);}
        else a.add(p,a.txt("System files are read-only in this manager.",12,MUTED,false),WRAP,8);
        File[] list=current.listFiles();if(list==null){a.add(p,a.txt("Cannot read this directory.",13,ROSE,false));return a.scrolling(p);}
        Arrays.sort(list,Comparator.comparing((File f)->!f.isDirectory()).thenComparing(f->f.getName().toLowerCase(Locale.ROOT)));
        a.add(p,a.cap(list.length+" ITEMS",MUTED),WRAP,12);
        for(int i=0;i<Math.min(list.length,limit);i++)a.add(p,fileRow(list[i]),WRAP,5);
        if(list.length>limit)a.add(p,a.button("Show more",13,ICE,TINT,HAIR,v->{limit+=100;a.go(7);}),42,8);
        if(list.length==0)a.add(p,a.txt("This folder is empty.",14,MUTED,false),WRAP,10);
        return a.scrolling(p);
    }
    View fileRow(File f){
        LinearLayout row=a.card(10,8,false),line=a.row();
        boolean linked;try{fs.checked(f);linked=false;}catch(IOException e){linked=true;}
        final boolean isLink=linked;
        a.icon(line,isLink?"link":f.isDirectory()?"folder":"layers",ICE,22);
        LinearLayout words=a.col();a.add(words,a.one(a.txt(f.getName(),15,SNOW,true)));a.add(words,a.one(a.txt(isLink?"Symbolic link · not opened":f.isDirectory()?"Folder":fmt("%,d bytes",f.length()),11,MUTED,false)),WRAP,4);
        a.grow(line,words,WRAP,9);
        Image options=a.control("menu","File options",v->options(f));a.add(line,options,36,36,4,0,0);a.add(row,line);
        a.tap(words,v->{if(isLink){a.note("Symbolic links are not followed.");return;}if(f.isDirectory()){current=f;limit=100;a.go(7);}else edit(f);});
        a.tap(row,v->{if(isLink){a.note("Symbolic links are not followed.");return;}if(f.isDirectory()){current=f;limit=100;a.go(7);}else edit(f);});
        return row;
    }
    void options(File f){
        boolean canWrite=fs.writable(f);
        String[] labels=canWrite?new String[]{"Details","Open","Rename","Delete"}:new String[]{"Details","Open"};
        a.dialog().setTitle(f.getName()).setItems(labels,(d,i)->{
            if(i==0){try{a.info("File details",fs.label(f)+"\n"+(f.isDirectory()?"Directory":fmt("%,d bytes",f.length()))+"\n"+new java.util.Date(f.lastModified()));}catch(IOException e){a.note(e.getMessage());}}
            if(i==1){try{fs.checked(f);if(f.isDirectory()){current=f;limit=100;a.go(7);}else edit(f);}catch(IOException e){a.note(e.getMessage());}}
            if(i==2)nameDialog("Rename",f.getName(),name->{fs.rename(f,name);a.go(7);});
            if(i==3)a.sheet("Delete "+f.getName()+"?","Deletes this file or empty folder from the Linux workspace. This cannot be undone.","Delete",true,()->{try{fs.delete(f);a.go(7);}catch(IOException e){a.note(e.getMessage());}});
        }).show();
    }
    interface NamedAction{void run(String name)throws IOException;}
    void nameDialog(String title,String initial,NamedAction action){
        EditText name=a.editorField();name.setSingleLine();name.setText(initial);name.setTextColor(a.uiText(SNOW));name.setHint("File name");name.setHintTextColor(a.uiText(MUTED));name.setSelectAllOnFocus(true);
        AlertDialog d=a.dialog().setTitle(title).setView(name).setNegativeButton("Cancel",null).setPositiveButton("Save",null).create();
        d.setOnShowListener(v->d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(b->{try{action.run(name.getText().toString().trim());d.dismiss();}catch(IOException e){name.setError(e.getMessage());}}));d.show();
    }
    void newItem(boolean folder,boolean open){
        if(!init())return;
        File parent=open?fs.home:current;
        nameDialog(folder?"New folder":"New document",folder?"":open?"note.txt":"",name->{File created=fs.create(parent,name,folder);if(open)edit(created);else a.go(7);});
    }
    View editorPage(){
        LinearLayout p=a.col();a.box(p,a.pad(),14);a.add(p,a.title("Text Editor","NATIVE DOCUMENT WORKSPACE"));
        a.add(p,a.txt("Open and save UTF-8 text files directly in your Kali home folder. No terminal commands are needed.",14,SILVER,false),WRAP,14);
        a.add(p,a.button("New document",15,INK,ICE,0,v->newItem(false,true)),48,15);
        a.add(p,a.button("Open existing file",14,ICE,TINT,HAIR,v->{if(init())current=fs.home;a.go(7);}),46,8);
        return a.scrolling(p);
    }
    void edit(File f){
        try{
            final byte[] original=fs.read(f);final String value=GuestFiles.text(original);final boolean writable=fs.writable(f);
            LinearLayout box=a.col();a.box(box,12,6);a.add(box,a.mono(fs.label(f),12,ICE),WRAP,3);
            EditText editor=a.editorField();editor.setText(value);editor.setTextColor(a.uiText(SNOW));editor.setTypeface(Typeface.MONOSPACE);editor.setTextSize(13);editor.setGravity(Gravity.TOP|Gravity.START);editor.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);editor.setHorizontallyScrolling(false);editor.setEnabled(writable);editor.setBackground(a.bg(0xff101c2b,8,HAIR));a.box(editor,8,8);a.add(box,editor,Math.min(300,Math.max(150,a.getResources().getConfiguration().screenHeightDp/2)),8);
            AlertDialog d=a.dialog().setTitle(f.getName()).setView(box).setNegativeButton("Close",null).setPositiveButton(writable?"Save":"Done",null).create();
            d.setOnShowListener(v->{d.getButton(AlertDialog.BUTTON_NEGATIVE).setOnClickListener(btn->{if(!writable||editor.getText().toString().equals(value)){d.dismiss();return;}a.dialog().setTitle("Discard unsaved changes?").setNegativeButton("Keep editing",null).setPositiveButton("Discard",(x,y)->d.dismiss()).show();});d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(btn->{if(!writable){d.dismiss();return;}try{fs.save(f,original,editor.getText().toString());d.dismiss();a.note("Saved "+f.getName());if(a.tab==7)a.go(7);}catch(IOException e){editor.setError(e.getMessage());}});});
            d.setCancelable(false);d.show();
        }catch(IOException e){a.info("Cannot open file",e.getMessage()==null?"Not a supported UTF-8 text document.":e.getMessage());}
    }
}
