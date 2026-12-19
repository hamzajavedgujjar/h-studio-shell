package pk.falak.linux;

import android.Manifest;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.location.LocationManager;
import android.net.wifi.*;
import android.os.Build;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.*;
import static pk.falak.linux.Frost.*;

/** Read-only native Android connectivity diagnostics. No monitor mode, packet capture,
 * password access, injection, connection attempts, background scans, uploads or logging. */
final class WifiDiagnostics {
    static final int PAGE=13, PERMISSION=713;
    final Main a;final WifiManager wifi;
    TextView connection,status,refresh,section;
    LinearLayout results;
    boolean attached,registered,scanning;
    static final int MAX_ROWS=50;
    final BroadcastReceiver receiver=new BroadcastReceiver(){
        @Override public void onReceive(Context context,Intent intent){
            if(!attached||!scanning||!WifiManager.SCAN_RESULTS_AVAILABLE_ACTION.equals(intent.getAction()))return;
            a.h.removeCallbacks(timeout);scanning=false;
            boolean updated=intent.getBooleanExtra(WifiManager.EXTRA_RESULTS_UPDATED,false);
            displayResults(updated?"Scan updated":"Cached scan results · Android did not report a fresh scan",false);
        }
    };
    final Runnable timeout=()->{
        if(!attached||!scanning)return;
        scanning=false;displayResults("Scan timed out · showing available cached results",false);
    };
    WifiDiagnostics(Main a){this.a=a;wifi=(WifiManager)a.getApplicationContext().getSystemService(Context.WIFI_SERVICE);}
    boolean permitted(){return a.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED;}
    boolean locationEnabled(){
        try{LocationManager l=(LocationManager)a.getSystemService(Context.LOCATION_SERVICE);return l!=null&&(Build.VERSION.SDK_INT>=28?l.isLocationEnabled():l.isProviderEnabled(LocationManager.GPS_PROVIDER)||l.isProviderEnabled(LocationManager.NETWORK_PROVIDER));}catch(Exception e){return false;}
    }
    boolean enabled(){try{return wifi!=null&&wifi.isWifiEnabled();}catch(Exception e){return false;}}
    View show(){
        attached=true;
        LinearLayout c=a.col();a.box(c,a.pad(),16);
        a.add(c,a.title("Wi-Fi Diagnostics","ANDROID · LOCAL READ-ONLY"));
        LinearLayout hero=a.card(16,14,true);
        LinearLayout head=a.row();
        Frost.Image mark=IconStyle.image(a,"wifi",49,false);a.add(head,mark,49,49,0,0,0);
        LinearLayout labels=a.col();a.add(labels,a.txt("Wireless connection",19,SNOW,true));a.add(labels,a.txt("Real Android Wi-Fi status",12,SILVER,false),WRAP,5);a.grow(head,labels,WRAP,11);a.add(hero,head);
        connection=a.txt("",14,SNOW,false);connection.setLineSpacing(a.dp(4),1);a.add(hero,connection,WRAP,13);
        a.add(hero,a.button("Wi-Fi settings",13,ICE,TINT,HAIR,v->openSettings(Settings.ACTION_WIFI_SETTINGS)),42,10);
        a.add(c,hero,WRAP,15);
        LinearLayout controls=a.card(14,13,false);
        a.add(controls,a.heading("Nearby networks","search"));
        status=a.txt("Tap Refresh to request a Wi-Fi scan.",13,SILVER,false);a.add(controls,status,WRAP,7);
        refresh=a.button("Refresh / scan",15,INK,ICE,0,v->scan());a.add(controls,refresh,47,12);
        a.add(controls,a.button("Location settings",12,ICE,TINT,HAIR,v->openSettings(Settings.ACTION_LOCATION_SOURCE_SETTINGS)),42,7);
        a.add(c,controls,WRAP,12);
        section=a.cap("NETWORKS",ICE);a.add(c,section,WRAP,17);
        results=a.col();a.add(c,results,WRAP,7);
        a.add(c,a.txt("Android requires location permission for Wi-Fi scans, but this panel does not read your location, save network histories, collect passwords, or transmit scan data. Scan frequency is limited by Android.",12,MUTED,false),WRAP,12);
        connection();resume();return a.scrolling(c);
    }
    // UI controls are recreated on navigation; no scan is run on page load.
    void resume(){
        if(!attached)return;
        connection();
        if(!registered){
            try{
                IntentFilter f=new IntentFilter(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION);
                if(Build.VERSION.SDK_INT>=33)a.registerReceiver(receiver,f,Context.RECEIVER_EXPORTED);
                else a.registerReceiver(receiver,f);
                registered=true;
            }catch(Exception ignored){registered=false;}
        }
    }
    void pause(){
        if(registered){try{a.unregisterReceiver(receiver);}catch(Exception ignored){}registered=false;}
        a.h.removeCallbacks(timeout);scanning=false;if(refresh!=null)refresh.setEnabled(true);
    }
    void detach(){pause();attached=false;results=null;connection=status=refresh=section=null;}
    void openSettings(String action){try{a.startActivity(new Intent(action));}catch(Exception e){a.note("Android settings unavailable.");}}
    void connection(){
        if(connection==null)return;
        if(wifi==null){connection.setText("Wi-Fi hardware is not available.");return;}
        if(!enabled()){connection.setText("Wi-Fi is off. Turn it on in Android Settings.");return;}
        try{
            WifiInfo i=wifi.getConnectionInfo();
            if(i==null||i.getNetworkId()==-1&&i.getRssi()<=-127){connection.setText("Wi-Fi enabled · no connected network information.");return;}
            String ssid=cleanName(i.getSSID());int freq=i.getFrequency(),rssi=i.getRssi(),speed=i.getLinkSpeed();
            String name=!permitted()||"<unknown ssid>".equalsIgnoreCase(ssid)?"Network name hidden until scan permission":ssid;
            connection.setText(name+"\n"+(rssi<=-127?"Signal unavailable":rssi+" dBm · "+strength(rssi))+
                "\n"+(freq>0?band(freq)+" · "+channelText(freq):"Frequency unavailable")+(speed>0?" · "+speed+" Mbps link":""));
        }catch(Exception e){connection.setText("Wi-Fi enabled · Android has restricted connection details.");}
    }
    void scan(){
        if(!attached)return;
        if(!enabled()){status.setText("Wi-Fi is off. Turn it on in Wi-Fi settings.");connection();return;}
        if(!permitted()){
            // Permission is requested only from a user-initiated scan.
            a.requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION},PERMISSION);return;
        }
        if(!locationEnabled()){status.setText("Android requires Location to be enabled for nearby Wi-Fi results. Use Location settings below.");return;}
        actualScan();
    }
    boolean permissionResult(int request,int[] grants){
        if(request!=PERMISSION)return false;
        if(attached){if(permitted())scan();
            else{status.setText("Precise Wi-Fi scan permission not granted. You can still use other app features.");connection();}}
        return true;
    }
    void actualScan(){
        if(scanning)return;
        try{
            if(!wifi.startScan()){displayResults("Fresh scan unavailable or throttled · showing cached results",false);return;}
            scanning=true;refresh.setEnabled(false);status.setText("Scanning…");a.h.removeCallbacks(timeout);a.h.postDelayed(timeout,15000);
        }catch(SecurityException e){displayResults("Android did not permit the requested scan",true);}
        catch(Exception e){displayResults("Unable to start scan",true);}
    }
    void displayResults(String label,boolean failed){
        if(!attached||results==null)return;
        refresh.setEnabled(true);connection();results.removeAllViews();
        if(failed||!permitted()||!locationEnabled()){
            status.setText(label);section.setText("NETWORKS");return;
        }
        try{
            List<ScanResult> raw=wifi.getScanResults();List<Network> rows=new ArrayList<>();
            if(raw!=null)for(ScanResult r:raw)rows.add(new Network(cleanName(r.SSID),r.frequency,r.level,security(r.capabilities),r.timestamp));
            // Keep only minimal display fields. BSSIDs and device identifiers are never retained or shown.
            rows.sort((a,b)->Integer.compare(b.rssi,a.rssi));
            Set<String> groups=new HashSet<>();int shown=0;long newest=0;
            for(Network n:rows){newest=Math.max(newest,n.timestamp);String key=n.name+"\u001f"+n.frequency+"\u001f"+n.security;if(!groups.add(key)||shown>=MAX_ROWS)continue;addRow(n);shown++;}
            String age=newest>0?" · latest "+Math.max(0,(SystemClock.elapsedRealtimeNanos()/1000-newest)/1000000)+"s ago":"";
            status.setText(label+age);section.setText("NETWORKS · "+shown+(groups.size()>MAX_ROWS?" (first "+MAX_ROWS+")":""));
            if(shown==0)a.add(results,a.txt("No scan results available. If your Wi-Fi is on, retry later; Android limits scan requests.",13,SILVER,false),WRAP,5);
        }catch(SecurityException e){status.setText("Network scan details are restricted by Android.");}
        catch(Exception e){status.setText("Unable to read Wi-Fi results.");}
    }
    void addRow(Network n){
        LinearLayout row=a.row();a.box(row,12,9);row.setBackground(a.glass(13,false));
        Signal bars=new Signal(n.rssi);a.add(row,bars,34,36,0,0,0);
        LinearLayout labels=a.col();TextView name=a.txt(n.name,14,SNOW,true);name.setMaxLines(2);a.add(labels,name);
        a.add(labels,a.txt(band(n.frequency)+" · "+channelText(n.frequency)+" · "+n.security,12,SILVER,false),WRAP,4);a.grow(row,labels,WRAP,9);
        a.add(row,a.mono(n.rssi+" dBm",11,n.rssi>=-67?ICE:MUTED),WRAP,WRAP,6,0,0);
        a.add(results,row,WRAP,6);
    }
    static final class Network{
        final String name,security;final int frequency,rssi;final long timestamp;
        Network(String name,int f,int r,String s,long t){this.name=name;frequency=f;rssi=r;security=s;timestamp=t;}
    }
    static String cleanName(String value){
        if(value==null||value.isEmpty())return "Hidden network";
        String v=value.replaceAll("[\\p{Cntrl}\\p{Cf}]","").trim();
        if(v.length()>1&&v.startsWith("\"")&&v.endsWith("\""))v=v.substring(1,v.length()-1);
        if(v.isEmpty())return "Hidden network";return v.length()>64?v.substring(0,64)+"…":v;
    }
    static String band(int mhz){
        if(mhz>=2400&&mhz<=2500)return "2.4 GHz";
        if(mhz>=4900&&mhz<5925)return "5 GHz";
        if(mhz>=5925&&mhz<=7125)return "6 GHz";
        if(mhz>=57000&&mhz<=71000)return "60 GHz";
        return "Unknown band";
    }
    static int channel(int mhz){
        if(mhz==2484)return 14;
        if(mhz>=2412&&mhz<=2472&&(mhz-2407)%5==0)return (mhz-2407)/5;
        if(mhz>=4910&&mhz<=4980&&(mhz-4000)%5==0)return (mhz-4000)/5;
        if(mhz>=5005&&mhz<=5895&&(mhz-5000)%5==0)return (mhz-5000)/5;
        if(mhz==5935)return 2;
        if(mhz>=5955&&mhz<=7115&&(mhz-5950)%5==0)return (mhz-5950)/5;
        if(mhz>=58320&&mhz<=69120&&(mhz-56160)%2160==0)return (mhz-56160)/2160;
        return -1;
    }
    static String channelText(int mhz){int n=channel(mhz);return n>0?"CH "+n:"Channel unknown";}
    static String security(String capabilities){
        if(capabilities==null||capabilities.trim().isEmpty())return "Unknown security";
        String c=capabilities.toUpperCase(Locale.ROOT);
        boolean w3=c.contains("SAE")||c.contains("WPA3"),w2=c.contains("WPA2")||c.contains("RSN");
        if(c.contains("OWE"))return "Enhanced Open";
        if(c.contains("SUITE_B_192"))return "WPA3 Enterprise";
        if(w3&&c.contains("PSK"))return "WPA2/WPA3";
        if(w3)return "WPA3";
        if(c.contains("EAP"))return w2?"WPA2 Enterprise":"Enterprise";
        if(w2)return "WPA2";
        if(c.contains("WPA"))return "WPA";
        if(c.contains("WEP"))return "WEP (outdated)";
        if(c.contains("ESS")&&!c.contains("PSK")&&!c.contains("WAPI")&&!c.contains("WPS")&&!c.contains("PRIVACY"))return "Open";
        return "Unknown security";
    }
    static String strength(int r){return r>=-55?"Strong":r>=-67?"Good":r>=-80?"Fair":"Weak";}
    final class Signal extends View{
        final int value;final Paint p=new Paint(3);
        Signal(int r){super(a);value=r;setContentDescription(strength(r)+" signal");}
        @Override protected void onDraw(Canvas canvas){
            int active=value>=-55?4:value>=-67?3:value>=-80?2:1;
            float w=getWidth(),h=getHeight();for(int i=0;i<4;i++){
                p.setColor(i<active?a.skin().accent:AppSkin.opacity(a.skin().muted,100));
                float x=w*(.11f+i*.2f),height=h*(.27f+i*.15f);
                canvas.drawRoundRect(x,h*.86f-height,x+w*.12f,h*.86f,a.dp(2),a.dp(2),p);
            }
        }
    }
}
