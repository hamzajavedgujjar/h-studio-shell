package pk.falak.linux;
import android.content.Context;
import android.graphics.*;
import android.util.LruCache;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;

/** Official Kali menu artwork, bundled offline with original SVGs and license.
 * Only PNGs and a name mapping are read. Never reads or executes desktop files. */
final class MenuIconPack {
    final Context context;boolean loaded;
    final Map<String,String> mapping=new HashMap<>();
    final Map<String,byte[]> pngs=new HashMap<>();
    final LruCache<String,Bitmap> cache=new LruCache<>(96);
    final LruCache<String,Bitmap> badges=new LruCache<>(128);
    MenuIconPack(Context c){context=c;}
    void load(){
        if(loaded)return;loaded=true;
        try(ZipInputStream in=new ZipInputStream(context.getResources().openRawResource(R.raw.kali_icon_pack))){
            ZipEntry e;byte[] buf=new byte[4096];long total=0;
            while((e=in.getNextEntry())!=null){
                String name=e.getName();
                if(name.equals("mapping.tsv")||name.matches("png/kali-[a-z0-9+._-]+\\.png")){
                    ByteArrayOutputStream out=new ByteArrayOutputStream();int n;
                    while((n=in.read(buf))>0){total+=n;if(total>16*1024*1024||out.size()+n>262144)throw new IOException("Icon pack too large.");out.write(buf,0,n);}
                    if(name.equals("mapping.tsv")){
                        for(String line:new String(out.toByteArray(),StandardCharsets.UTF_8).split("\\n")){
                            String[] x=line.split("\\t",2);if(x.length==2&&x[0].matches("[a-z0-9][a-z0-9+._-]{0,120}")&&x[1].matches("kali-[a-z0-9+._-]+"))mapping.put(x[0],x[1]);
                        }
                    }else pngs.put(name.substring(4,name.length()-4),out.toByteArray());
                }
                in.closeEntry();
            }
        }catch(IOException|RuntimeException e){android.util.Log.w("KaliLinux","Tool icon pack unavailable",e);mapping.clear();pngs.clear();}
    }
    String[] catalogNames(KaliCatalog.Entry entry){
        ArrayList<String> names=new ArrayList<>();names.add(entry.name);names.add(entry.project);
        names.addAll(entry.packages);return names.toArray(new String[0]);
    }
    Bitmap official(KaliCatalog.Entry entry){return find(catalogNames(entry));}
    Bitmap catalog(KaliCatalog.Entry entry){
        Bitmap actual=official(entry);return actual!=null?actual:badge(entry.name);
    }
    /** A deliberately generic, name-derived app badge, never represented as an upstream logo. */
    Bitmap badge(String name){
        Bitmap cached=badges.get(name);if(cached!=null)return cached;
        final int seed=name.hashCode();
        int accent=Color.HSVToColor(new float[]{Math.floorMod(seed,360),.48f,.96f});
        Bitmap b=Bitmap.createBitmap(80,80,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(b);
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);RectF frame=new RectF(2,2,78,78);
        p.setColor(0xff142638);c.drawRoundRect(frame,16,16,p);
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2);p.setColor(accent);c.drawRoundRect(frame,16,16,p);
        p.setStyle(Paint.Style.FILL);p.setColor(accent);p.setAlpha(45);
        c.drawRoundRect(new RectF(6,6,74,74),13,13,p);p.setAlpha(255);
        String initials=name.replaceAll("[^A-Za-z0-9]","").toUpperCase(Locale.ROOT);
        if(initials.isEmpty())initials="?";if(initials.length()>3)initials=initials.substring(0,3);
        p.setTypeface(Typeface.create("sans-serif-condensed",Typeface.BOLD));p.setTextSize(26);
        p.setTextAlign(Paint.Align.CENTER);p.setColor(0xffeff8ff);c.drawText(initials,40,45,p);
        // Stable name-specific grid. A visual identifier, not brand artwork.
        p.setColor(accent);int h=seed^0x69b1a3d7;
        for(int i=0;i<9;i++)if(((h >>> i)&1)!=0)c.drawRoundRect(new RectF(15+i*5.7f,58,19+i*5.7f,64),1.2f,1.2f,p);
        badges.put(name,b);return b;
    }
    Bitmap find(String... names){
        load();
        for(String n:names){
            if(n==null)continue;String key=mapping.get(n.toLowerCase(Locale.ROOT));if(key==null)continue;
            Bitmap b=cache.get(key);if(b!=null)return b;byte[] data=pngs.get(key);if(data==null)continue;
            b=BitmapFactory.decodeByteArray(data,0,data.length);if(b!=null){cache.put(key,b);return b;}
        }
        return null;
    }
}
