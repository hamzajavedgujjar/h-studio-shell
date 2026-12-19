package pk.falak.linux;

import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import static pk.falak.linux.Frost.*;

/** Native appearance styles, shared with AppSkin across app pages. Authentic
 * package artwork and independent wallpaper selection are retained. No bitmap downloads or runtime scripts. */
final class IconStyle {
    static final String[] NAMES={"Kali Glass","Neon Edge","Aurora Prism","Soft Pastel","Carbon Metal","Mono Outline","Retro Pixel"};
    static final String[] DETAILS={"Original clean glass tiles","Bright strokes on a dark panel","Jewel gradients with ivory glyphs","Color-coded soft circular tiles","Brushed graphite and silver","Crisp monochrome outlines","Squared green terminal aesthetic"};
    static final class Spec {
        final int fg,top,bottom,edge,radius,stroke;
        Spec(int f,int t,int b,int e,int r,int s){fg=f;top=t;bottom=b;edge=e;radius=r;stroke=s;}
    }
    static int normalize(int n){return n>=0&&n<NAMES.length?n:0;}
    static int index(Main a){return normalize(DesktopHome.prefs(a).getInt("shortcut_icon_style",0));}
    static String current(Main a){return NAMES[index(a)];}
    static int family(String glyph){
        if("term".equals(glyph))return 0;
        if("folder".equals(glyph))return 1;
        if("send".equals(glyph))return 2;
        if("tools".equals(glyph)||"menu".equals(glyph)||"dash".equals(glyph))return 3;
        if("cpu".equals(glyph)||"wave".equals(glyph)||"layers".equals(glyph))return 4;
        return 5;
    }
    static Spec spec(int preset,boolean light,String glyph,boolean dock){
        int k=family(glyph);int mode=normalize(preset);DesktopStyle base=DesktopStyle.STYLES[light?1:0];
        int[] vivid={0xff8af4bc,0xffffd07b,0xffdaafff,0xff83cef9,0xff76e5ef,0xffd3def6};
        int[] darkJewel={0xff114b3a,0xff684514,0xff452577,0xff12497e,0xff125463,0xff3b466b};
        int[] deepJewel={0xff082c22,0xff3c260b,0xff291845,0xff0b294e,0xff082e37,0xff202637};
        int[] dreamy={0xffd5f3e1,0xffffe8bd,0xffefe0ff,0xffdbecff,0xffc9f3f5,0xffe6ebf8};
        int[] ink={0xff124b31,0xff66420a,0xff48226b,0xff124675,0xff07525b,0xff354666};
        switch(mode){
          case 1:return new Spec(vivid[k],0xff101827,0xff080d17,vivid[k],12,2);
          case 2:return new Spec(0xfff9fbff,darkJewel[k],deepJewel[k],vivid[k],13,1);
          case 3:return new Spec(ink[k],dreamy[k],dreamy[k],0xffaabacb,24,1);
          case 4:return light?new Spec(0xff253342,0xfff9fafc,0xffbcc6d1,0xff8493a4,8,1):new Spec(0xfffafbff,0xff536273,0xff233040,0xff8294a5,8,1);
          case 5:return light?new Spec(0xff151c27,0xfff8fafd,0xfff8fafd,0xff35465a,10,2):new Spec(0xfff2f5fa,0xff10141d,0xff10141d,0xffd1d7e2,10,2);
          case 6:return new Spec(0xff9af5aa,0xff132a19,0xff07140b,0xff5bc476,2,2);
          default:return new Spec(dock?base.text:base.accent,base.surface,base.surface,base.edge,dock?9:12,1);
        }
    }
    static Frost.Image image(Main a,String glyph,int size,boolean dock,int preset){
        Spec s=spec(preset,a.lightUi(),glyph,dock);
        Frost.Image icon=new Frost.Image(a,glyph,s.fg,Math.max(5,Math.round(size*.19f)));
        GradientDrawable fill=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{s.top,s.bottom});
        fill.setCornerRadius(a.dp(Math.min(s.radius,size/2)));
        fill.setStroke(Math.max(1,a.dp(s.stroke)),s.edge);
        icon.setBackground(fill);
        if(preset==1||preset==2||preset==4)icon.setElevation(a.dp(size>=40?2:1));
        icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return icon;
    }
    static Frost.Image image(Main a,String glyph,int size,boolean dock){return image(a,glyph,size,dock,index(a));}
    static void choose(Main a){
        LinearLayout list=a.col();a.box(list,8,6);
        int current=index(a);
        for(int i=0;i<NAMES.length;i++){
            final int mode=i;LinearLayout card=a.row();a.box(card,7,9);
            DesktopStyle p=DesktopStyle.current(a);card.setBackground(a.bg(p.surface,13,i==current?p.accent:p.edge));
            LinearLayout preview=a.row();
            for(String glyph:new String[]{"term","folder","send"})a.add(preview,image(a,glyph,30,false,mode),30,30,3,0,0);
            a.add(card,preview,WRAP,WRAP,0,0,0);
            LinearLayout name=a.col();a.add(name,a.txt(NAMES[i],14,p.text,true));TextView details=a.txt(DETAILS[i],11,p.muted,false);details.setMaxLines(2);a.add(name,details,WRAP,4);
            a.grow(card,name,WRAP,9);if(i==current)a.add(card,a.txt("✓",18,p.accent,true),WRAP,WRAP,3,0,0);
            card.setMinimumHeight(a.dp(56));a.add(list,card,WRAP,6);
        }
        AlertDialog d=a.dialog().setTitle("Appearance styles").setView(a.scrolling(list)).setNegativeButton("Cancel",null).create();
        for(int i=0;i<NAMES.length;i++){final int mode=i;a.tap(list.getChildAt(i),v->{DesktopHome.prefs(a).edit().putInt("shortcut_icon_style",mode).apply();d.dismiss();a.shell.applyTheme();a.refreshAppearance();if(a.tab>=0)a.go(a.tab);else a.setup();});}
        d.show();if(d.getWindow()!=null)d.getWindow().setLayout(a.dp(Math.min(a.width()-12,450)),WRAP);
    }
}
