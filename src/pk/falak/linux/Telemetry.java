package pk.falak.linux;

import android.content.*;
import android.net.*;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Handler;
import android.os.SystemClock;
import android.os.Process;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import static pk.falak.linux.Frost.*;

/** Samples counters on a worker. Negative values mean the OS withheld a reading. */
final class Telemetry {
    static final int N=54;
    static final class Reading {
        long rx=-1,tx=-1;float down=-1,up=-1,load=-1,temp=Float.NaN;
        int battery=-1;boolean batterySensor,appOnly;String ip="Unavailable",link="Offline",dns="Unknown";
        String battery(){return battery<0?"—":battery+"%";}
    }
    final Main owner;
    final Handler ui=new Handler();
    final ExecutorService worker=Executors.newSingleThreadExecutor();
    final float[] rx=new float[N],tx=new float[N];
    Reading now=new Reading(); int count; boolean active,busy;
    long time,prevIn=-1,prevOut=-1,total=-1,idle,app=-1;
    boolean mayReadStat=true;
    File sensor;
    boolean sensorChecked;
    Telemetry(Main a){owner=a;}
    void resume(){if(active)return;active=true;ui.removeCallbacks(tick);ui.post(tick);}
    void pause(){active=false;ui.removeCallbacks(tick);}
    void shut(){pause();worker.shutdownNow();}
    final Runnable tick=new Runnable(){
        public void run(){
            if(!active)return;
            if(!busy){
                busy=true;
                worker.execute(()->{
                    Reading n=new Reading();
                    try{sample(n);}catch(Exception ignored){}
                    ui.post(()->{
                        busy=false;if(!active||owner.isDestroyed())return;
                        now=n;
                        if(n.down>=0&&n.up>=0){
                            System.arraycopy(rx,1,rx,0,N-1);System.arraycopy(tx,1,tx,0,N-1);
                            rx[N-1]=n.down;tx[N-1]=n.up;count=Math.min(N,count+1);
                        }
                        owner.refreshData();
                    });
                });
            }
            ui.postDelayed(this,1250);
        }
    };
    static String read(File file)throws IOException{
        try(BufferedReader f=new BufferedReader(new FileReader(file),512)){return f.readLine().trim();}
    }
    static float rate(long n,long old,long dt){
        return n<0||old<0||n<old||dt<=0||dt>5500?-1:(n-old)*1000f/dt;
    }
    static String value(float n){
        if(n<0)return "—";
        if(n>=1048576)return fmt("%.1f MiB/s",n/1048576);
        if(n>=1024)return fmt("%.1f KiB/s",n/1024);
        return fmt("%.0f B/s",n);
    }
    void sample(Reading r){
        long t=SystemClock.elapsedRealtime(),dt=t-time;time=t;
        r.rx=TrafficStats.getTotalRxBytes();r.tx=TrafficStats.getTotalTxBytes();
        r.down=rate(r.rx,prevIn,dt);r.up=rate(r.tx,prevOut,dt);prevIn=r.rx;prevOut=r.tx;
        if(mayReadStat){
            try{
                String[] f=read(new File("/proc/stat")).split("\\s+");
                long z=0;for(int k=1;k<=8&&k<f.length;k++)z+=Long.parseLong(f[k]);
                long rest=Long.parseLong(f[4])+Long.parseLong(f[5]);
                if(total>=0&&z>total&&dt<=5500)r.load=100f*(1-(rest-idle)/(float)(z-total));
                total=z;idle=rest;
            }catch(Exception e){mayReadStat=false;}
        }
        long cpu=Process.getElapsedCpuTime();r.appOnly=!mayReadStat;
        if(r.appOnly&&app>=0&&dt>0&&dt<=5500)r.load=100f*(cpu-app)/dt;
        app=cpu;if(r.load>=0)r.load=Math.min(100,r.load);
        if(!sensorChecked){
            sensorChecked=true;
            try{
                File[] zones=new File("/sys/class/thermal").listFiles(f->f.getName().startsWith("thermal_zone"));
                if(zones!=null)for(File zone:zones)try{
                    String type=read(new File(zone,"type")).toLowerCase(Locale.ROOT);
                    if(type.contains("cpu")||type.contains("soc-thermal")){sensor=new File(zone,"temp");break;}
                }catch(Exception ignored){}
            }catch(Exception ignored){}
        }
        if(sensor!=null)try{
            float temp=Float.parseFloat(read(sensor));if(temp>500)temp/=1000;
            if(temp>0&&temp<150)r.temp=temp;
        }catch(Exception e){sensor=null;}
        try{
            Intent b=owner.getApplicationContext().registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if(b!=null){
                int f=b.getIntExtra(BatteryManager.EXTRA_LEVEL,-1),max=b.getIntExtra(BatteryManager.EXTRA_SCALE,0);
                if(f>=0&&max>0)r.battery=Math.round(f*100f/max);
                int deci=b.getIntExtra(BatteryManager.EXTRA_TEMPERATURE,-10000);
                if(Float.isNaN(r.temp)&&deci>0&&deci<1100){
                    r.temp=deci/10f;r.batterySensor=true;
                }
            }
        }catch(Exception ignored){}
        try{
            ConnectivityManager m=(ConnectivityManager)owner.getSystemService(Context.CONNECTIVITY_SERVICE);
            Network net=m.getActiveNetwork();if(net==null)return;
            NetworkCapabilities cap=m.getNetworkCapabilities(net);
            if(cap!=null)r.link=cap.hasTransport(NetworkCapabilities.TRANSPORT_VPN)?"VPN":
                cap.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)?"Wi-Fi":
                cap.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)?"Mobile":
                cap.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)?"Ethernet":"Online";
            LinkProperties p=m.getLinkProperties(net);if(p==null)return;
            for(LinkAddress l:p.getLinkAddresses()){
                InetAddress address=l.getAddress();
                if(address.isLoopbackAddress()||address.isLinkLocalAddress())continue;
                r.ip=address.getHostAddress();if(address instanceof Inet4Address)break;
            }
            r.dns=Build.VERSION.SDK_INT>=28?(p.isPrivateDnsActive()?"Active":"Off"):"Unavailable";
        }catch(Exception ignored){}
    }
}
