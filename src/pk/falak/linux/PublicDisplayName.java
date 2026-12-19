package pk.falak.linux;

/** Local UI display text only. Never used as a shell argument, URL, account, or identifier. */
final class PublicDisplayName {
    private PublicDisplayName(){}
    static String clean(String s){
        if(s==null)return "";
        StringBuilder r=new StringBuilder();
        for(int i=0;i<s.length()&&r.length()<40;){
            int cp=s.codePointAt(i);i+=Character.charCount(cp);
            int type=Character.getType(cp);
            if(Character.isISOControl(cp)||type==Character.FORMAT||type==Character.SURROGATE)continue;
            if(r.length()+Character.charCount(cp)>40)break;
            r.appendCodePoint(Character.isSpaceChar(cp)?' ':cp);
        }
        return r.toString().trim();
    }
}
