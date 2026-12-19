package pk.falak.linux;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Source of truth is the guest dpkg status database, not a demo catalog. */
final class PackageInventory {
    static final class Entry {
        final String name,version,arch,description;
        Entry(String n,String v,String a,String d){name=n;version=v;arch=a;description=d;}
    }
    static List<Entry> parse(Reader reader)throws IOException {
        ArrayList<Entry> out=new ArrayList<>();Map<String,String> fields=new HashMap<>();
        BufferedReader in=new BufferedReader(reader);String line;int chars=0;
        while((line=in.readLine())!=null){
            chars+=line.length()+1;if(chars>16*1024*1024)throw new IOException("Package database is too large.");
            if(line.isEmpty()){append(out,fields);fields.clear();continue;}
            if(Character.isWhitespace(line.charAt(0)))continue;
            int colon=line.indexOf(':');if(colon>0){String key=line.substring(0,colon);if(Arrays.asList("Package","Status","Version","Architecture","Description").contains(key))fields.put(key,line.substring(colon+1).trim());}
        }
        append(out,fields);out.sort(Comparator.comparing(x->x.name));return out;
    }
    static void append(List<Entry> out,Map<String,String> f){
        String name=f.get("Package");if(name!=null&&"install ok installed".equals(f.get("Status")))out.add(new Entry(name,f.getOrDefault("Version",""),f.getOrDefault("Architecture",""),f.getOrDefault("Description","")));
    }
    static List<Entry> read(File root)throws IOException {
        File canonical=root.getCanonicalFile(),status=new File(canonical,"var/lib/dpkg/status");
        if(!status.getCanonicalFile().equals(status)||!status.isFile())throw new IOException("Package database not available.");
        try(Reader reader=new InputStreamReader(new FileInputStream(status),StandardCharsets.UTF_8)){return parse(reader);}
    }
}
