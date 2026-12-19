package pk.falak.linux;

/** Single app-wide palette derived from the existing icon-style choice.
 * Semantic error / warning colors are preserved; authentic artwork is untouched. */
final class AppSkin {
    final int base,panel,surface,field,selected,edge,text,muted,accent,onAccent,corner,stroke;
    private AppSkin(int base,int panel,int surface,int field,int selected,int edge,int text,int muted,int accent,int onAccent,int corner,int stroke){
        this.base=base;this.panel=panel;this.surface=surface;this.field=field;this.selected=selected;this.edge=edge;this.text=text;this.muted=muted;this.accent=accent;this.onAccent=onAccent;this.corner=corner;this.stroke=stroke;
    }
    static AppSkin of(int preset,boolean light){
        switch(IconStyle.normalize(preset)){
        case 1:return light?new AppSkin(0xfff2f7fc,0xffeef4fa,0xffe6edf6,0xffffffff,0xffd9e7f4,0xff7a9abb,0xff142337,0xff40556c,0xff15568c,0xffffffff,12,2):new AppSkin(0xff080d17,0xff101827,0xff192337,0xff0a1220,0xff243852,0xff83cef9,0xffeef7ff,0xffa9bdd5,0xff83cef9,0xff080d17,12,2);
        case 2:return light?new AppSkin(0xfff3effb,0xffefebf9,0xffe7def7,0xfffcfaff,0xffe0d3f1,0xff9272bc,0xff24163c,0xff514168,0xff65339d,0xffffffff,13,1):new AppSkin(0xff181127,0xff241a39,0xff31234d,0xff1a122b,0xff423061,0xffa78bda,0xfffbf5ff,0xffcdbbe8,0xffdaafff,0xff20132c,13,1);
        case 3:return light?new AppSkin(0xfff5fbfa,0xffedf7f4,0xffdceee9,0xffffffff,0xffd2e9e0,0xff8aaea3,0xff15362f,0xff385c54,0xff245e50,0xffffffff,24,1):new AppSkin(0xff142724,0xff203a35,0xff294940,0xff152f29,0xff36594f,0xff87b9aa,0xffedfcf6,0xffbfdad0,0xffb4efda,0xff142724,24,1);
        case 4:return light?new AppSkin(0xfff1f3f5,0xffe7ebef,0xffd8dfe6,0xfffbfcfd,0xffcdd6df,0xff8796a5,0xff202b37,0xff445361,0xff354658,0xffffffff,8,1):new AppSkin(0xff151b23,0xff26313e,0xff344250,0xff1d2833,0xff455563,0xff8294a5,0xfffafbff,0xffc2ced9,0xffd1dce8,0xff192531,8,1);
        case 5:return light?new AppSkin(0xfff8f9fa,0xfff3f4f6,0xffe8ebef,0xffffffff,0xffe1e5ea,0xff7b8590,0xff18202a,0xff47515d,0xff263540,0xffffffff,10,2):new AppSkin(0xff090b10,0xff10141d,0xff1b2029,0xff10131a,0xff303640,0xffd1d7e2,0xfff2f5fa,0xffb8c1ce,0xfff2f5fa,0xff10141d,10,2);
        case 6:return light?new AppSkin(0xfff0faf0,0xffe9f4e9,0xffd9ebdb,0xfffbfffb,0xffcfe4d1,0xff74a878,0xff17331b,0xff416147,0xff205d2b,0xffffffff,2,2):new AppSkin(0xff07140b,0xff132a19,0xff1c3823,0xff0b1d10,0xff294b30,0xff5bc476,0xffe8f9e9,0xffa9d6b0,0xff9af5aa,0xff07140b,2,2);
        default:return light?new AppSkin(0xfff1f5fa,0xfff1f4f8,0xffe0e8f2,0xfff8fafc,0xffc7dfff,0xffb2c3d7,0xff10243c,0xff3d536d,0xff075da6,0xffffffff,12,1):new AppSkin(0xff08121f,0xff222a35,0xff303d4b,0xff101c2b,0xff364c64,0xff53677d,0xfff2f8ff,0xffcbd5e1,0xff00f0ff,0xff08121f,12,1);
        }
    }
    static AppSkin current(Main a){return of(IconStyle.index(a),a.lightUi());}
    static int text(int c,boolean light,int preset){
        if(preset==0)return Appearance.text(c,light);
        AppSkin s=of(preset,light);
        switch(c){
        case Frost.SNOW:return s.text;
        case Frost.SILVER:case Frost.MUTED:case Frost.DIM:return s.muted;
        case Frost.ICE:return s.accent;
        case Frost.VIOLET:return s.muted;
        case Frost.INK:return s.base;
        default:return Appearance.text(c,light);
        }
    }
    static int surface(int c,boolean light,int preset){
        if(preset==0)return Appearance.surface(c,light);
        AppSkin s=of(preset,light);
        switch(c){
        case Frost.INK:return s.base;
        case Frost.SLATE:case 0x901e3044:return s.panel;
        case 0xff101c2b:return s.field;
        case Frost.ICE:return s.accent;
        case Frost.TINT:case 0x1900f0ff:case 0x1400f0ff:case 0x1fba9cff:case 0xb32f6275:return s.selected;
        case Frost.HAIR:case Frost.EDGE:case 0x6400f0ff:case 0x7090e9f3:return s.edge;
        case 0x15cbd5e1:case 0x12cbd5e1:case 0x14ffffff:case 0xd0213549:return s.surface;
        default:
            // Transparent semantic cyan highlights use the selected accent.
            if((c&0x00ffffff)==0x00f0ff)return (c&0xff000000)|(s.accent&0xffffff);
            return Appearance.surface(c,light);
        }
    }
    static int buttonText(int fg,int bg,boolean light,int preset){
        if(preset==0)return Appearance.buttonText(fg,bg,light);
        if(fg==Frost.INK&&bg==Frost.ICE)return of(preset,light).onAccent;
        if(fg==Frost.INK&&bg==Frost.ROSE)return 0xff2a0e15;
        return text(fg,light,preset);
    }
    static int opacity(int c,int alpha){return (alpha<<24)|(c&0xffffff);}
}
