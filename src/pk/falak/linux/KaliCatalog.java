package pk.falak.linux;
import android.content.Context;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Reviewed utilities with a real installer; each visible row is an exact binary package. */
final class KaliCatalog {
    static final String ALL="Installable tools";
    // Fixed, reviewed terminal entry points. Install and launch commands never take names
    // from search, mutable guest metadata, or unreviewed catalog entries.
    private static final Map<String,String> OPEN_COMMANDS=new LinkedHashMap<>();
    static {
        OPEN_COMMANDS.put("7zip","7z --help");OPEN_COMMANDS.put("cabextract","cabextract --help");
        OPEN_COMMANDS.put("binwalk","binwalk --help");OPEN_COMMANDS.put("hashdeep","hashdeep -h");OPEN_COMMANDS.put("hashrat","hashrat --help");
        OPEN_COMMANDS.put("yara","yara --version");OPEN_COMMANDS.put("clamav","clamscan --version");OPEN_COMMANDS.put("testdisk","testdisk /version");
        OPEN_COMMANDS.put("libimage-exiftool-perl","exiftool -ver");OPEN_COMMANDS.put("file","file --version");
        OPEN_COMMANDS.put("tree","tree --help");OPEN_COMMANDS.put("jq","jq --help");OPEN_COMMANDS.put("nano","nano");
        OPEN_COMMANDS.put("curl","curl --help");OPEN_COMMANDS.put("wget","wget --help");OPEN_COMMANDS.put("git","git --help");
        OPEN_COMMANDS.put("python3","python3");OPEN_COMMANDS.put("make","make --help");OPEN_COMMANDS.put("zip","zip -h");
        OPEN_COMMANDS.put("unzip","unzip -h");OPEN_COMMANDS.put("htop","htop");OPEN_COMMANDS.put("openssl","openssl version");
        OPEN_COMMANDS.put("ccrypt","ccrypt --help");OPEN_COMMANDS.put("sleuthkit","fsstat -V");
        OPEN_COMMANDS.put("gddrescue","ddrescue --version");
        OPEN_COMMANDS.put("sqlite3","sqlite3 -version");OPEN_COMMANDS.put("xxd","xxd -v");OPEN_COMMANDS.put("vim","vim --version");
        OPEN_COMMANDS.put("tmux","tmux -V");OPEN_COMMANDS.put("apktool","apktool --version");
        OPEN_COMMANDS.put("unhide","unhide -h");OPEN_COMMANDS.put("chkrootkit","chkrootkit -V");OPEN_COMMANDS.put("rkhunter","rkhunter --version");
        OPEN_COMMANDS.put("tshark","tshark --version");
        // General network diagnostics, with passive version/help entry points.
        OPEN_COMMANDS.put("nmap","nmap --version");OPEN_COMMANDS.put("fping","fping --version");
        OPEN_COMMANDS.put("traceroute","traceroute --version");
        OPEN_COMMANDS.put("bind9-dnsutils","dig -v");OPEN_COMMANDS.put("bind9-host","host -V");
        // Package names verified in both signed Kali ARM package indexes; passive entry points only.
        OPEN_COMMANDS.put("afflib-tools","dpkg-query -W afflib-tools");
        OPEN_COMMANDS.put("foremost","foremost -V");
        OPEN_COMMANDS.put("scalpel","dpkg-query -W scalpel");
        OPEN_COMMANDS.put("exifprobe","exifprobe -h");
        OPEN_COMMANDS.put("gdb","gdb --version");
        OPEN_COMMANDS.put("lsof","lsof -v");
        OPEN_COMMANDS.put("procps","ps --version");
        OPEN_COMMANDS.put("ncurses-hexedit","dpkg-query -W ncurses-hexedit");
        OPEN_COMMANDS.put("pdf-parser","pdf-parser --help");
        OPEN_COMMANDS.put("pdfid","pdfid --help");
        OPEN_COMMANDS.put("binutils","objdump --version");
        OPEN_COMMANDS.put("diffutils","diff --version");
        OPEN_COMMANDS.put("ripgrep","rg --version");
        OPEN_COMMANDS.put("rsync","rsync --version");
        OPEN_COMMANDS.put("less","less --version");
        OPEN_COMMANDS.put("gzip","gzip --version");
        OPEN_COMMANDS.put("bzip2","bzip2 --help");
        OPEN_COMMANDS.put("xz-utils","xz --version");
        OPEN_COMMANDS.put("zstd","zstd --version");
        OPEN_COMMANDS.put("lz4","lz4 --version");
        OPEN_COMMANDS.put("shellcheck","shellcheck --version");
        OPEN_COMMANDS.put("openssh-client","ssh -V");
        OPEN_COMMANDS.put("gawk","gawk --version");
        OPEN_COMMANDS.put("coreutils","ls --version");
        OPEN_COMMANDS.put("findutils","find --version");
        OPEN_COMMANDS.put("python3-pip","python3 -m pip --version");
        OPEN_COMMANDS.put("python3-venv","python3 -m venv --help");
        OPEN_COMMANDS.put("perl","perl -v");
        OPEN_COMMANDS.put("ruby","ruby --version");
        OPEN_COMMANDS.put("gcc","gcc --version");
        OPEN_COMMANDS.put("clang","clang --version");
        OPEN_COMMANDS.put("gitleaks","gitleaks version");
        OPEN_COMMANDS.put("patch","patch --version");
        OPEN_COMMANDS.put("util-linux","lsblk --version");
        OPEN_COMMANDS.put("graphviz","dot -V");
        OPEN_COMMANDS.put("net-tools","ifconfig --version");
        OPEN_COMMANDS.put("iproute2","ip -V");
        OPEN_COMMANDS.put("iputils-ping","ping -V");
    }
    static String openCommand(String pkg){return OPEN_COMMANDS.get(pkg);}
    static final class Entry {
        final String group,name,project;
        final List<String> packages;
        Entry(String g,String n,String p,String[] names){group=g;name=n;project=p;packages=Arrays.asList(names);}
        String supportedInstall(){return OPEN_COMMANDS.containsKey(name)&&packages.contains(name)?name:null;}
        boolean installed(Map<String,PackageInventory.Entry> present){for(String p:packages)if(present.containsKey(p))return true;return false;}
    }
    final LinkedHashMap<String,List<Entry>> groups;
    KaliCatalog(Context context){
        LinkedHashMap<String,List<Entry>> parsed;
        try(BufferedReader in=new BufferedReader(new InputStreamReader(context.getResources().openRawResource(R.raw.kali_catalog),StandardCharsets.UTF_8))){
            parsed=readReviewed(in);
        }catch(IOException e){android.util.Log.w("KaliLinux","Reviewed catalog unavailable",e);parsed=readFallback();}
        groups=parsed;
    }
    static LinkedHashMap<String,List<Entry>> readFallback(){
        LinkedHashMap<String,List<Entry>> out=new LinkedHashMap<>();
        ArrayList<Entry> all=new ArrayList<>();
        for(String pkg:new TreeSet<>(OPEN_COMMANDS.keySet()))all.add(new Entry(ALL,pkg,pkg,new String[]{pkg}));
        out.put(ALL,all);return out;
    }
    static LinkedHashMap<String,List<Entry>> readReviewed(BufferedReader in)throws IOException{
        LinkedHashMap<String,List<Entry>> out=readFallback();
        HashMap<String,Entry> all=new HashMap<>();
        for(Entry e:out.get(ALL))all.put(e.name,e);
        String line;while((line=in.readLine())!=null){
            String[] f=line.split("\t",4);
            if(f.length!=4||!f[1].equals(f[3])||!OPEN_COMMANDS.containsKey(f[1])||!f[2].matches("[a-z0-9][a-z0-9+._-]{0,120}"))continue;
            Entry e=new Entry(f[0],f[1],f[2],new String[]{f[1]});
            if(ALL.equals(f[0])){all.put(e.name,e);continue;}
            List<Entry> bucket=out.get(f[0]);
            if(bucket==null){bucket=new ArrayList<>();out.put(f[0],bucket);}
            boolean duplicate=false;for(Entry existing:bucket)if(existing.name.equals(e.name)){duplicate=true;break;}
            if(!duplicate)bucket.add(e);
        }
        ArrayList<Entry> full=new ArrayList<>(all.values());full.sort(Comparator.comparing(e->e.name));out.put(ALL,full);
        return out;
    }
    List<String> names(){return new ArrayList<>(groups.keySet());}
    List<Entry> entries(String group){List<Entry> items=groups.get(group);return items==null?Collections.emptyList():items;}
    int count(){return entries(ALL).size();}
}
