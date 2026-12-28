package id.baca.rak;

import java.util.Arrays;
import java.util.Locale;

/** Only active reading time is supplied by Reader. One sample per foreground session. */
final class ReadingSession {
    long remaining, elapsed;
    boolean paused, expired;
    double first=-1, furthest, position;
    void start(int minutes){
        remaining=minutes*60000L;
        expired=paused=false;
    }
    void advance(long ms){
        elapsed+=ms;
        if(!paused && remaining>0){
            remaining=Math.max(0,remaining-ms);
            expired=remaining==0;
        }
    }
    String clock(){
        long seconds=(remaining+999)/1000;
        return String.format(Locale.ROOT,"%02d:%02d",seconds/60,seconds%60);
    }
    void reset(double at){
        first=position=furthest=at;
        elapsed=0;
    }
    void observe(double at, double maxStep){
        if(first<0 || at-position>maxStep || at<position-.01) reset(at);
        position=at;
        furthest=Math.max(furthest,at);
    }
    String sample(String history,boolean epub,double previous){
        double units=furthest-Math.max(first,previous);
        double rate=units*60000/Math.max(elapsed,1);
        if(elapsed<30000 || units<(epub?40:1) || rate>(epub?900:6))return history;
        String[] values=history.isEmpty()?new String[0]:history.split(",");
        return (values.length>=9?history.substring(history.indexOf(',')+1):history)
            +(values.length==0?"":",")+rate;
    }
    static int minutes(String history,double remaining){
        if(remaining<=0)return 0;
        String[] values=history.split(",");
        if(values.length<3)return -1;
        double[] rates=new double[values.length];
        for(int i=0;i<rates.length;i++)rates[i]=Double.parseDouble(values[i]);
        Arrays.sort(rates);
        double median=(rates[rates.length/2]+rates[(rates.length-1)/2])/2;
        return (int)Math.ceil(remaining/median);
    }
}
