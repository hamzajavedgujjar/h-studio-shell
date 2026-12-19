package pk.falak.linux;
import android.content.res.Configuration;
import android.view.View;
import android.widget.LinearLayout;
import static pk.falak.linux.Frost.*;

/** Both views remain in the same Activity. No agent auto-execution or transcript upload. */
final class SplitWorkspace {
    static final int PAGE=20;
    final Main a;
    SplitWorkspace(Main a){this.a=a;}
    View show(){
        LinearLayout base=a.col();a.box(base,5,5);
        LinearLayout top=a.row();
        a.grow(top,a.button("Terminal",12,ICE,TINT,HAIR,v->a.go(1)),37,0);
        a.grow(top,a.button("Agent",12,ICE,TINT,HAIR,v->a.go(5)),37,4);
        a.grow(top,a.button("Switch session",11,ICE,TINT,HAIR,v->a.shell.switchSession()),37,4);
        a.add(base,top);
        boolean wide=a.getResources().getConfiguration().orientation==Configuration.ORIENTATION_LANDSCAPE&&a.width()>=580;
        LinearLayout panes=wide?a.row():a.col();
        View terminal=a.shell.show(true),chat=a.agent.show(true);
        if(wide){
            a.add(panes,terminal,0,MATCH,0,0,1);
            a.add(panes,chat,0,MATCH,4,0,1);
        }else{
            a.add(panes,terminal,MATCH,0,0,0,.45f);
            a.add(panes,chat,MATCH,0,0,4,.55f);
        }
        a.fill(base,panes,4);return base;
    }
}
