package pk.falak.linux;

import android.app.AlertDialog;
import android.graphics.Color;
import android.view.*;
import android.widget.*;
import static pk.falak.linux.Frost.*;

/** Phone-native palette variants inspired by Kali desktop appearance, not GTK/Xfce theme engines. */
final class DesktopStyle {
    final String name,description;
    final int panel,surface,field,selected,edge,text,muted,accent,wallpaper;
    DesktopStyle(String n,String d,int p,int s,int f,int sel,int e,int t,int m,int a,int w){
        name=n;description=d;panel=p;surface=s;field=f;selected=sel;edge=e;text=t;muted=m;accent=a;wallpaper=w;
    }
    static final DesktopStyle[] STYLES={
        new DesktopStyle("Night / Dark","Charcoal panels & blue accents",0xff222a35,0xff303d4b,0xff18212c,0xff364c64,0xff53677d,0xffe8f2fd,0xffb8cce0,0xff84c5ff,0),
        new DesktopStyle("Day / Light","Light panels & deep blue accents",0xfff1f4f8,0xffe0e8f2,0xffffffff,0xffc7dfff,0xffb2c3d7,0xff10243c,0xff3d536d,0xff075da6,3)
    };
    static int index(Main a){
        android.content.SharedPreferences p=DesktopHome.prefs(a);
        if(p.contains("appearance_v55"))return Appearance.normalize(p.getInt("appearance_v55",0));
        android.content.SharedPreferences terminal=a.getSharedPreferences("terminal",0);
        int mode=terminal.contains("theme")?Appearance.legacyTerminal(terminal.getInt("theme",0)):Appearance.legacyInterface(p.getInt("theme",0));
        p.edit().putInt("appearance_v55",mode).apply();return mode;
    }
    static DesktopStyle current(Main a){
        int mode=index(a),preset=IconStyle.index(a);DesktopStyle base=STYLES[mode];
        if(preset==0)return base;
        AppSkin skin=AppSkin.of(preset,mode==Appearance.DAY);
        return new DesktopStyle(base.name,IconStyle.NAMES[preset],skin.panel,skin.surface,skin.field,skin.selected,skin.edge,skin.text,skin.muted,skin.accent,base.wallpaper);
    }
    static void persist(Main a,int mode){DesktopHome.prefs(a).edit().putInt("appearance_v55",Appearance.normalize(mode)).apply();}
    static void apply(Main a,int i){
        if(i<0||i>=STYLES.length)throw new IllegalArgumentException("Invalid theme");
        // Theme switches never change the selected portrait wallpaper.
        a.shell.setTheme(i);a.launcher.close();
        if(a.tab>=0)a.go(a.tab);else a.setup();
    }
    static void choose(Main a){
        a.dialog().setTitle("Appearance").setSingleChoiceItems(new String[]{Appearance.name(0),Appearance.name(1)},index(a),(d,i)->{d.dismiss();apply(a,i);}).setNegativeButton("Cancel",null).show();
    }
}
