package pk.falak.linux;
final class SystemWorkbenchRules {
    static final int LOG_LIMIT=24000;
    static boolean packageName(String value){
        return value!=null && value.length()<=128 && value.matches("[a-z0-9][a-z0-9+.-]{1,127}(?::(?:armhf|arm64|all))?");
    }
    static void append(StringBuilder b,String s){
        b.append(s);
        if(b.length()>LOG_LIMIT)b.delete(0,b.length()-LOG_LIMIT);
    }
    static String metadata(String text){
        StringBuilder b=new StringBuilder();
        for(String line:text.split("\\r?\\n")){
            if(line.matches("^(Package|Version|Architecture|Installed-Size|Size|Depends|Pre-Depends|Recommends|Description):.*"))append(b,line+"\n");
        }
        return b.length()==0?"No metadata in local signed package lists.":b.toString();
    }
}
