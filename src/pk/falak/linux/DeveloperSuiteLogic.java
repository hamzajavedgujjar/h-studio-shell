package pk.falak.linux;

import java.io.*;
import java.util.*;

final class DeveloperSuiteLogic {
    static File resolve(File root,String supplied,boolean exists)throws IOException {
        if(supplied==null)throw new IOException("Enter a guest-home path.");
        String s=supplied.trim();if(s.startsWith("/root/"))s=s.substring(6);
        if(s.isEmpty()||s.startsWith("/")||s.indexOf('\0')>=0||s.length()>4096)throw new IOException("Use a path inside /root.");
        File base=root.getCanonicalFile(),f=base;
        for(String part:s.split("/",-1)){if(part.isEmpty()||part.equals(".")||part.equals("..")||part.startsWith("."))throw new IOException("Hidden, empty and parent path components are not accepted.");f=new File(f,part);if(!f.getAbsoluteFile().equals(f.getCanonicalFile()))throw new IOException("Symlinks are not accepted.");}
        if(!f.getPath().startsWith(base.getPath()+File.separator))throw new IOException("Path is outside guest home.");
        if(exists&&!f.exists())throw new IOException("Path not found.");
        return f;
    }
    static void validateJson(String input)throws IOException{
        if(input.length()>262144)throw new IOException("JSON is too large.");
        StrictJson j=new StrictJson(input);j.value(0);j.ws();if(j.i!=input.length())throw j.error();
    }
    private static final class StrictJson{
        final String s;int i;
        StrictJson(String s){this.s=s;}
        IOException error(){return new IOException("Invalid JSON at character "+(i+1));}
        void ws(){while(i<s.length()&&" \r\n\t".indexOf(s.charAt(i))>=0)i++;}
        boolean take(char c){ws();if(i<s.length()&&s.charAt(i)==c){i++;return true;}return false;}
        void expect(char c)throws IOException{if(!take(c))throw error();}
        void value(int depth)throws IOException{
            if(depth>100)throw new IOException("JSON nesting too deep.");
            ws();if(i>=s.length())throw error();char c=s.charAt(i);
            if(c=='"'){string();return;}
            if(c=='{'){i++;if(take('}'))return;do{ws();string();expect(':');value(depth+1);}while(take(','));expect('}');return;}
            if(c=='['){i++;if(take(']'))return;do{value(depth+1);}while(take(','));expect(']');return;}
            if(c=='t'||c=='f'||c=='n'){String v=c=='t'?"true":c=='f'?"false":"null";if(!s.startsWith(v,i))throw error();i+=v.length();return;}
            number();
        }
        void string()throws IOException{
            if(i>=s.length()||s.charAt(i++)!='"')throw error();
            while(i<s.length()){
                char c=s.charAt(i++);if(c=='"')return;if(c<32)throw error();
                if(c=='\\'){if(i==s.length())throw error();char e=s.charAt(i++);if(e=='u'){for(int z=0;z<4;z++){if(i==s.length()||Character.digit(s.charAt(i++),16)<0)throw error();}}else if("\"\\/bfnrt".indexOf(e)<0)throw error();}
            }throw error();
        }
        boolean digit(){return i<s.length()&&s.charAt(i)>='0'&&s.charAt(i)<='9';}
        void number()throws IOException{
            if(i<s.length()&&s.charAt(i)=='-')i++;
            if(!digit())throw error();
            if(s.charAt(i)=='0')i++;else while(digit())i++;
            if(i<s.length()&&s.charAt(i)=='.'){i++;if(!digit())throw error();while(digit())i++;}
            if(i<s.length()&&(s.charAt(i)=='e'||s.charAt(i)=='E')){i++;if(i<s.length()&&(s.charAt(i)=='+'||s.charAt(i)=='-'))i++;if(!digit())throw error();while(digit())i++;}
        }
    }
    static String diff(String old,String now)throws IOException {
        if(old.equals(now))return "No differences.";
        String[] a=old.split("\\R",-1),b=now.split("\\R",-1);
        if(a.length>1200||b.length>1200)throw new IOException("Compare up to 1,200 lines per version.");
        int[][] lcs=new int[a.length+1][b.length+1];
        for(int i=a.length-1;i>=0;i--)for(int j=b.length-1;j>=0;j--)lcs[i][j]=a[i].equals(b[j])?1+lcs[i+1][j+1]:Math.max(lcs[i+1][j],lcs[i][j+1]);
        StringBuilder out=new StringBuilder();int i=0,j=0,changes=0;
        while(i<a.length||j<b.length){
            if(i<a.length&&j<b.length&&a[i].equals(b[j])){i++;j++;continue;}
            if(j==b.length||i<a.length&&lcs[i+1][j]>=lcs[i][j+1]){out.append("- ").append(i+1).append(": ").append(a[i++]).append('\n');}
            else{out.append("+ ").append(j+1).append(": ").append(b[j++]).append('\n');}
            changes++;if(out.length()>32000){out.setLength(32000);out.append("\n[Output limited]");break;}
        }
        return changes+" changed lines shown\n"+out;
    }
}
