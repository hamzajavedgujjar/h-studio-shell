package pk.falak.linux;

import android.view.View;
import android.widget.LinearLayout;
import static pk.falak.linux.Frost.*;

/** The public edition never fetches or installs APKs itself. */
final class UpdateChecker {
    private final Main a;
    final boolean checking=false,downloading=false;
    final int progress=0;
    UpdateChecker(Main a){this.a=a;}
    String installedVersion(){
        try{return a.getPackageManager().getPackageInfo(a.getPackageName(),0).versionName;}
        catch(Exception e){return "Unknown";}
    }
    boolean hasUpdate(){return false;}
    void check(boolean manual){if(manual)a.note("Use the source where you installed this edition.");}
    void detach(){}
    void result(int request,int result){}
    View show(){
        LinearLayout page=a.col();a.box(page,a.pad(),14);
        a.add(page,a.title("Software update","H STUDIO SHELL"));
        a.add(page,a.txt("Version "+installedVersion(),24,SNOW,true),WRAP,14);
        a.add(page,a.txt("Updates come from the source where you installed this edition. The public app does not download replacement APKs.",14,SILVER,false),WRAP,10);
        return a.scrolling(page);
    }
}
