package pk.falak.linux;

/** Single Day/Night mode. Wallpaper is an independent preference. */
final class Appearance {
    static final int NIGHT=0,DAY=1;
    static int normalize(int mode){return mode==DAY?DAY:NIGHT;}
    static int legacyTerminal(int mode){return mode==1||mode==4?DAY:NIGHT;}
    static int legacyInterface(int mode){return mode==1||mode==3?DAY:NIGHT;}
    static int next(int mode){return normalize(mode)==DAY?NIGHT:DAY;}
    static String icon(int mode){return normalize(mode)==DAY?"sun":"moon";}
    static String name(int mode){return normalize(mode)==DAY?"Day / Light":"Night / Dark";}
    static int text(int c,boolean light){
        if(!light)return c;
        switch(c){
        case 0xfff2f8ff:return 0xff10243c;
        case 0xffcbd5e1:return 0xff3d536d;
        case 0xff9aafc3:case 0xff849ab3:return 0xff52667a;
        case 0xff00f0ff:return 0xff075da6;
        case 0xffbba7ff:return 0xff6346a8;
        case 0xffff96ad:return 0xffa91935;
        default:return c;
        }
    }
    static int surface(int c,boolean light){
        if(!light)return c;
        switch(c){
        case 0xff08121f:return 0xfff1f5fa;
        case 0xff1e293b:case 0x901e3044:return 0xffe2e9f4;
        case 0xff101c2b:return 0xfff8fafc;
        case 0xff00f0ff:return 0xff075da6;
        case 0xffff96ad:return 0xffffcfda;
        case 0x1800f0ff:return 0xffe1edf9;
        case 0x23cbd5e1:case 0x354fa4bf:return 0xffc0cbd7;
        case 0x15cbd5e1:case 0x12cbd5e1:case 0x14ffffff:return 0xffe8edf3;
        case 0xb32f6275:return 0xffd9ecff;
        case 0xc442263c:return 0xffffe1e7;
        case 0xd0213549:return 0xfff0f4f9;
        default:return c;
        }
    }
    static int buttonText(int fg,int bg,boolean light){
        if(light&&fg==0xff08121f&&bg==0xff00f0ff)return 0xffffffff;
        return text(fg,light);
    }
}
