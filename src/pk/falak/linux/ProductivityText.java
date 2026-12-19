package pk.falak.linux;

import java.util.ArrayList;
import java.util.Locale;

/** Bounded, side-effect-free text handling for local desk data and reports. */
final class ProductivityText {
    static final int ITEM_MAX=4096, TRANSCRIPT_MAX=120000, MATCH_MAX=80;
    static String cap(String s,int n) {return s==null?"":s.substring(0,Math.min(n,s.length()));}
    static String tail(String s,int n) {return s==null?"":s.substring(Math.max(0,s.length()-n));}
    static String sanitize(String s) {
        StringBuilder b=new StringBuilder(s.length());
        for(int i=0;i<s.length();i++){char c=s.charAt(i);if(c=='\t'||c=='\n'||c=='\r'||!Character.isISOControl(c))b.append(c);}
        return b.toString();
    }
    static String matches(String text,String query){
        String q=query.trim().toLowerCase(Locale.ROOT);
        if(q.isEmpty())return "Enter a search term.";
        StringBuilder b=new StringBuilder();int n=0;String[] lines=text.split("\n",-1);
        for(int i=0;i<lines.length;i++){
            if(!lines[i].toLowerCase(Locale.ROOT).contains(q))continue;
            if(n++>=MATCH_MAX){b.append("\nMore matches not shown.");break;}
            b.append(i+1).append(": ").append(cap(lines[i],500)).append("\n");
        }
        return n==0?"No matches.":b.toString();
    }
    static ArrayList<String> wrap(String input,int columns) {
        ArrayList<String> out=new ArrayList<>();
        for(String line:sanitize(input).replace("\r","").replace("\t","    ").split("\n",-1)){
            if(line.length()==0){out.add("");continue;}
            for(int i=0;i<line.length();){
                int j=Math.min(line.length(),i+columns);
                if(j<line.length()&&Character.isHighSurrogate(line.charAt(j-1)))j--;
                if(j<=i)j=Math.min(line.length(),i+2);
                out.add(line.substring(i,j));i=j;
            }
        }
        return out;
    }
}
