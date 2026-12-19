package pk.falak.linux;

import android.content.SharedPreferences;
import android.view.WindowManager;
import android.widget.FrameLayout;

/** Public edition: optional local screenshot privacy, no sign-in service. */
final class AppSecurity {
    private final Main a;
    private final SharedPreferences prefs;
    AppSecurity(Main a){this.a=a;prefs=a.getSharedPreferences("security_options",0);}
    void attach(FrameLayout parent){applyPrivacy();}
    private boolean privacy(){return prefs.getBoolean("screen_privacy",false);}
    private void applyPrivacy(){
        if(privacy())a.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        else a.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
    }
    void settings(){
        a.dialog().setTitle("Security & privacy")
            .setItems(new String[]{"Screenshot privacy · "+(privacy()?"On":"Off"),"Security information"},(d,i)->{
                if(i==0){prefs.edit().putBoolean("screen_privacy",!privacy()).apply();applyPrivacy();a.note(privacy()?"Screenshot privacy enabled.":"Screenshot privacy disabled.");}
                else a.info("Security information","The public edition does not require an account or verification code. Your display name is stored only on this phone. Android protects the app's private files and verifies package signatures during installation. PRoot is not an independent security sandbox.");
            }).setNegativeButton("Close",null).show();
    }
    void resume(){applyPrivacy();}
    void pause(){}
    void dispose(){}
    boolean result(int request,int result){return false;}
}
