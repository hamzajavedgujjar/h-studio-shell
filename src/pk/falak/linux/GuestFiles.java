package pk.falak.linux;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.charset.CodingErrorAction;
import java.security.MessageDigest;
import java.util.Arrays;

/** Reads the real private Linux filesystem. Never follows symbolic links to
 * other paths; changes are restricted to the user's guest home directory. */
final class GuestFiles {
    static final int TEXT_LIMIT=1024*1024;
    final File root,home;
    GuestFiles(File guest)throws IOException{root=guest.getCanonicalFile();home=new File(root,"root");if(!root.isDirectory())throw new IOException("Linux workspace unavailable.");}
    File checked(File file)throws IOException{
        File p=file.getAbsoluteFile(),real=p.getCanonicalFile();
        if(!p.equals(real)||!(p.equals(root)||p.getPath().startsWith(root.getPath()+File.separator)))throw new IOException("Linked or external paths cannot be opened.");
        return p;
    }
    boolean writable(File file){
        try{File p=checked(file);return p.equals(home)||p.getPath().startsWith(home.getPath()+File.separator);}catch(IOException e){return false;}
    }
    String label(File f)throws IOException{String p=checked(f).getPath().substring(root.getPath().length());return p.isEmpty()?"/":p;}
    File child(File parent,String name)throws IOException{
        if(name==null||name.isEmpty()||name.length()>180||name.equals(".")||name.equals("..")||name.indexOf('/')>=0||name.indexOf('\\')>=0||name.indexOf('\0')>=0)throw new IOException("Use a single valid file name.");
        File dir=checked(parent);if(!writable(dir)||!dir.isDirectory())throw new IOException("Changes are available inside /root only.");
        return checked(new File(dir,name));
    }
    File create(File parent,String name,boolean directory)throws IOException{
        File f=child(parent,name);if(f.exists())throw new IOException("That name already exists.");
        if(!(directory?f.mkdir():f.createNewFile()))throw new IOException("Could not create the file.");return f;
    }
    File rename(File f,String name)throws IOException{
        File source=checked(f);if(!writable(source)||source.equals(home)||!source.exists())throw new IOException("This file cannot be renamed.");
        File dest=child(source.getParentFile(),name);if(dest.exists()||!source.renameTo(dest))throw new IOException("Name already exists or rename failed.");return dest;
    }
    void delete(File f)throws IOException{
        File p=checked(f);if(!writable(p)||p.equals(home)||!p.exists())throw new IOException("This file cannot be deleted.");
        // Never recursively erase a directory.
        if(!p.delete())throw new IOException("Could not delete the file. Folders must be empty.");
    }
    byte[] read(File f)throws IOException{
        File p=checked(f);if(!p.isFile()||p.length()>TEXT_LIMIT)throw new IOException("Only text files up to 1 MB can be opened.");
        try(InputStream in=new FileInputStream(p);ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[8192];int n;while((n=in.read(b))>0){if(out.size()+n>TEXT_LIMIT)throw new IOException("Text file is too large.");out.write(b,0,n);}return out.toByteArray();}
    }
    static String text(byte[] data)throws IOException{
        for(byte b:data)if(b==0)throw new IOException("Binary files are not text documents.");
        return StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(data)).toString();
    }
    void save(File f,byte[] original,String value)throws IOException{
        File p=checked(f);if(!writable(p)||!p.isFile())throw new IOException("This document is read-only.");
        byte[] bytes=value.getBytes(StandardCharsets.UTF_8);if(bytes.length>TEXT_LIMIT)throw new IOException("Text file is too large.");
        if(!Arrays.equals(original,read(p)))throw new IOException("File changed on disk. Reopen it before saving.");
        // Write atomically and preserve Unix permissions (Android 7+).
        File temp=File.createTempFile(".editor-", ".tmp",p.getParentFile());
        try{
            try(FileOutputStream out=new FileOutputStream(temp)){out.write(bytes);out.getFD().sync();}
            android.system.Os.chmod(temp.getPath(), android.system.Os.stat(p.getPath()).st_mode&0777);
            if(!Arrays.equals(original,read(p)))throw new IOException("File changed on disk.");
            android.system.Os.rename(temp.getPath(),p.getPath());
        }catch(android.system.ErrnoException e){throw new IOException("Unable to save document.",e);}
        finally{temp.delete();}
    }
}
