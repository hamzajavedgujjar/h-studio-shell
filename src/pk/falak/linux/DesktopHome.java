package pk.falak.linux;

import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import static pk.falak.linux.Frost.*;

/** Native phone-sized Kali-inspired workspace, not a remote desktop. */
final class DesktopHome {
    static final String[] THEMES={"Polar Glass","Aqua Trace","Obsidian Grid","Silver Mist","Violet Grid","Crimson Eclipse","Indigo Circuit","Night Grid"};
    static final int[] WALLPAPERS={R.drawable.desktop_cubes,R.drawable.desktop_waves,R.drawable.desktop_metal,R.drawable.desktop_light,R.drawable.desktop_purple,R.drawable.desktop_backtrack,R.drawable.desktop_sticker,R.drawable.desktop_classic};
    final Main a;final DesktopStyle style;
    DesktopHome(Main a){this.a=a;style=DesktopStyle.current(a);}
    static SharedPreferences prefs(Main a){return a.getSharedPreferences("desktop_appearance",0);}
    static int selected(Main a){return Math.max(0,Math.min(WALLPAPERS.length-1,prefs(a).getInt("wallpaper",0)));}
    static void preferences(Main a){
        a.dialog().setTitle("Preferences")
            .setItems(new String[]{"Appearance (Dark / Light)","Mobile wallpaper","Appearance styles"},(d,i)->{
                if(i==0)DesktopStyle.choose(a);else if(i==1)chooseWallpaper(a);else IconStyle.choose(a);
            }).setNegativeButton("Cancel",null).show();
    }
    // Android's floating context menu appears at the held part of the wallpaper.
    // A normal tap deliberately does nothing; shortcut views retain their own taps.
    View holdArea(){
        View blank=new View(a);
        blank.setContentDescription("Desktop background. Touch and hold for Preferences.");
        blank.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        blank.setFocusable(true);
        final float[] point={0f,0f};
        blank.setOnTouchListener((v,event)->{
            if(event.getActionMasked()==MotionEvent.ACTION_DOWN){point[0]=event.getX();point[1]=event.getY();}
            return false;
        });
        blank.setOnCreateContextMenuListener((menu,v,info)->{
            menu.setHeaderTitle("Desktop");
            menu.add("Preferences").setOnMenuItemClickListener(item->{preferences(a);return true;});
        });
        blank.setOnLongClickListener(v->{
            float x=point[0],y=point[1];
            if(x==0&&y==0){x=v.getWidth()/2f;y=v.getHeight()/2f;}
            if(!v.showContextMenu(x,y))preferences(a);
            return true;
        });
        return blank;
    }
    static void chooseWallpaper(Main a){
        int current=selected(a);
        a.dialog().setTitle("Mobile wallpaper")
          .setSingleChoiceItems(THEMES,current,(dialog,i)->{
              prefs(a).edit().putInt("wallpaper",i).apply();dialog.dismiss();a.refreshAppearance();a.go(a.tab<0?0:a.tab);
          }).setNegativeButton("Cancel",null).show();
    }
    View show(){
        FrameLayout stage=new FrameLayout(a);
        ImageView wallpaper=new ImageView(a);wallpaper.setImageResource(WALLPAPERS[selected(a)]);
        wallpaper.setScaleType(ImageView.ScaleType.CENTER_CROP);wallpaper.setContentDescription("Workspace wallpaper");
        stage.addView(wallpaper,MATCH,MATCH);
        View veil=new View(a);veil.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{0x6607101f,0x10071624,0x99101925}));
        stage.addView(veil,MATCH,MATCH);
        LinearLayout body=a.col();a.box(body,Math.min(24,a.pad()),14);
        stage.addView(body,MATCH,MATCH);
        // Small desktop icons. Tap once to open the real underlying native workspace.
        LinearLayout grid=a.row();grid.setGravity(Gravity.TOP);
        shortcut(grid,"Terminal","term",()->a.go(1),0);
        shortcut(grid,"Files","folder",()->a.go(7),4);
        shortcut(grid,"Applications","tools",()->a.openMenu(null),4);
        shortcut(grid,"AI Agent","send",()->a.go(5),4);
        a.add(body,grid,WRAP,0);
        // Flexible wallpaper canvas leaves the desktop artwork visible.
        a.fill(body,holdArea(),0);
        LinearLayout dock=a.row();dock.setGravity(Gravity.CENTER);dock.setBackground(a.bg(style.panel,13,style.edge));a.box(dock,5,4);
        dockButton(dock,"menu","Applications",v->a.openMenu(v));
        dockButton(dock,"term","Terminal",v->a.go(1));
        dockButton(dock,"folder","File manager",v->a.go(7));
        dockButton(dock,"layers","Package manager",v->a.go(8));
        dockButton(dock,"cpu","System monitor",v->a.go(10));
        dockButton(dock,"info","Settings",v->a.go(3));
        a.add(body,dock,WRAP,8);
        update();return stage;
    }
    void shortcut(LinearLayout row,String label,String glyph,Runnable open,int left){
        LinearLayout tile=a.col();tile.setGravity(Gravity.CENTER);a.box(tile,2,5);
        Image icon=IconStyle.image(a,glyph,42,false);a.add(tile,icon,42,42,0,0,0);
        TextView text=a.txt(label,10,Color.WHITE,true);text.setGravity(Gravity.CENTER);text.setSingleLine(true);
        text.setShadowLayer(a.dp(2),0,a.dp(1),Color.BLACK);a.add(tile,text,WRAP,5);
        tile.setContentDescription("Open "+label);tile.setMinimumHeight(a.dp(64));a.tap(tile,v->open.run());a.grow(row,tile,WRAP,left);
    }
    void dockButton(LinearLayout row,String glyph,String label,View.OnClickListener action){
        Image icon=IconStyle.image(a,glyph,42,true);icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);icon.setContentDescription(label);a.tap(icon,action);
        a.grow(row,icon,42,3);
    }
    void update(){/* Desktop remains clear; live system data is in System Monitor. */}
}
