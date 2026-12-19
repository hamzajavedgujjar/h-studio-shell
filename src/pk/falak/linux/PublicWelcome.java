package pk.falak.linux;

import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputFilter;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import static pk.falak.linux.Frost.*;

/** Public onboarding only: no authentication or authorization. */
final class PublicWelcome {
    private final Main a;
    private final SharedPreferences prefs;
    private boolean done,disposed;
    private final Runnable showName=()->ready();
    private AccessScanView scan;
    private LinearLayout nameArea;
    private TextView start,status;
    private EditText name;
    PublicWelcome(Main a){this.a=a;prefs=a.getSharedPreferences("public_display",0);}
    boolean completed(){return done&&!disposed;}
    private TextView text(String value,int sp,int color){
        TextView t=new TextView(a);
        t.setText(value);t.setTextSize(sp);t.setTextColor(color);t.setTypeface(Typeface.MONOSPACE);
        return t;
    }
    private GradientDrawable edge(){
        GradientDrawable d=new GradientDrawable();d.setColor(0xff121212);
        d.setStroke(a.dp(1),0xff777777);d.setCornerRadius(a.dp(4));return d;
    }
    private TextView button(String label,View.OnClickListener action){
        TextView t=text(label,14,0xfff4f4f4);
        t.setGravity(Gravity.CENTER);t.setMinHeight(a.dp(48));a.box(t,10,8);
        t.setBackground(edge());t.setFocusable(true);t.setOnClickListener(action);
        t.setFilterTouchesWhenObscured(true);
        t.setAccessibilityDelegate(new View.AccessibilityDelegate(){
            @Override public void onInitializeAccessibilityNodeInfo(View host,android.view.accessibility.AccessibilityNodeInfo info){
                super.onInitializeAccessibilityNodeInfo(host,info);info.setClassName("android.widget.Button");
            }
        });
        return t;
    }
    void show(){
        LinearLayout page=a.col();a.box(page,16,18);page.setBackgroundColor(0xff000000);
        page.setFocusableInTouchMode(true);
        LinearLayout head=a.row();head.setGravity(Gravity.CENTER_VERTICAL);
        TextView title=text("H Studio Shell",17,0xfff4f4f4);
        head.addView(title,new LinearLayout.LayoutParams(0,WRAP,1f));
        start=button("Start",v->start());head.addView(start,new LinearLayout.LayoutParams(WRAP,WRAP));
        a.add(page,head);
        View rule=new View(a);rule.setBackgroundColor(0xff444444);a.add(page,rule,1,9);
        scan=new AccessScanView(a,0xfff4f4f4);scan.setVisibility(View.GONE);
        int h=Math.max(238,Math.min(440,(int)(a.getResources().getConfiguration().screenHeightDp*.48f)));
        a.add(page,scan,h,12);
        nameArea=a.col();nameArea.setVisibility(View.GONE);
        a.add(nameArea,text("Your name",15,0xfff4f4f4),WRAP,6);
        name=new EditText(a);name.setTextSize(17);name.setTextColor(0xfff4f4f4);
        name.setHint("Enter your name");name.setHintTextColor(0xffbcbcbc);
        name.setTypeface(Typeface.MONOSPACE);name.setSingleLine(true);
        name.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        name.setFilters(new InputFilter[]{new InputFilter.LengthFilter(40)});
        name.setImeOptions(EditorInfo.IME_ACTION_GO|EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        name.setSaveEnabled(false);name.setSaveFromParentEnabled(false);
        if(android.os.Build.VERSION.SDK_INT>=26)name.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        name.setText(prefs.getString("display_name",""));name.setBackground(edge());a.box(name,12,10);
        name.setMinHeight(a.dp(48));
        name.setOnEditorActionListener((v,action,event)->{if(action==EditorInfo.IME_ACTION_GO){enter();return true;}return false;});
        a.add(nameArea,name,WRAP,7);
        a.add(nameArea,button("Open dashboard",v->enter()),WRAP,8);
        a.add(page,nameArea,WRAP,10);
        status=text("Tap Start to open the console.",12,0xffbdbdbd);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        a.add(page,status,WRAP,10);
        a.setContentView(a.scrolling(page));page.requestFocus();
    }
    private void start(){
        if(disposed||done||!start.isEnabled())return;
        start.setEnabled(false);start.setAlpha(.6f);
        scan.setVisibility(View.VISIBLE);
        scan.scan(AccessScanView.Phase.HANDSHAKE);
        status.setText("Opening console…");
        a.h.postDelayed(showName,1200L);
    }
    private void ready(){
        if(disposed||done||a.isFinishing()||a.isDestroyed())return;
        scan.scan(AccessScanView.Phase.AWAITING);
        nameArea.setVisibility(View.VISIBLE);
        status.setText("Your name stays on this device.");
    }
    private void enter(){
        if(disposed||done||nameArea.getVisibility()!=View.VISIBLE)return;
        String display=PublicDisplayName.clean(name.getText().toString());
        if(display.isEmpty()){name.setError("Enter a name to continue.");return;}
        prefs.edit().putString("display_name",display).apply();
        a.keyboard(name,false);name.clearFocus();done=true;
        a.openWorkspace();a.note("Welcome, "+display);
    }
    void dispose(){disposed=true;a.h.removeCallbacks(showName);}
}
