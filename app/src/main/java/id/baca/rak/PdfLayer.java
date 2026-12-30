package id.baca.rak;

import android.graphics.*;
import android.view.MotionEvent;
import com.tom_roush.pdfbox.pdmodel.PDDocument;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

final class PdfLayer {
    final Reader r;
    final QuoteTools tools;
    final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
    final ExecutorService worker=Executors.newSingleThreadExecutor();
    final ArrayList<Mark> saved=new ArrayList<>();
    ArrayList<RectF> preview=new ArrayList<>();
    PdfWords words;
    volatile int ticket;
    int anchor=-1,first,last;
    float x0,y0,x1,y1;
    boolean selecting,released;
    JSONObject jump;
    Mark match;
    private static final class Mark {
        final ArrayList<RectF> boxes=new ArrayList<>();
        final int index,color;
        Mark(JSONObject q,int index,int color){
            this.index=index;this.color=color;
            JSONArray a=q.optJSONArray("rects");
            if(a!=null)for(int i=0;i<a.length();i++){
                RectF b=PdfWords.rect(a.optJSONArray(i));if(b!=null)boxes.add(b);
            }
        }
    }
    PdfLayer(Reader reader){r=reader;tools=r.quotes;}
    void close(){ticket++;worker.shutdownNow();}
    void reset(){
        ticket++;words=null;match=null;jump=null;selecting=false;preview.clear();saved.clear();
    }
    void renderMarks(JSONObject target){
        saved.clear();
        JSONArray entries=tools.all();
        for(int i=0;i<entries.length();i++){
            JSONObject q=entries.optJSONObject(i);
            if(q.optInt("chapter")==r.page)saved.add(new Mark(q,i,tools.palette[q.optInt("color")]));
        }
        jump=target;match=null;
        if(target!=null){
            match=new Mark(target,-1,0xffffa324);
            if(match.boxes.isEmpty())tools.toast("Posisi teks tidak tersedia di halaman ini.");
            else{
                RectF b=match.boxes.get(0);
                Reader.Sheet s=r.sheet;
                float scale=s.z*Math.min((float)s.getWidth()/s.img.getWidth(),(float)s.getHeight()/s.img.getHeight());
                s.x=(.5f-b.centerX())*s.img.getWidth()*scale;
                s.y=(.5f-b.centerY())*s.img.getHeight()*scale;
            }
        }
        r.sheet.invalidate();
    }
    void paint(Canvas canvas,RectF dest){
        canvas.save();
        canvas.translate(dest.left,dest.top);
        canvas.scale(dest.width(),dest.height());
        for(Mark mark:saved)fill(canvas,mark.boxes,mark.color,125);
        if(match!=null)fill(canvas,match.boxes,match.color,155);
        fill(canvas,preview,0xff69baf8,150);
        canvas.restore();
    }
    void fill(Canvas canvas,List<RectF> boxes,int color,int alpha){
        ink.setColor(color);ink.setAlpha(alpha);
        for(RectF box:boxes)canvas.drawRect(box,ink);
    }
    boolean tap(float x,float y){
        if(!r.ready)return false;
        RectF dest=r.sheet.dest;
        float u=(x-dest.left)/dest.width(),v=(y-dest.top)/dest.height();
        for(Mark m:saved)for(RectF box:m.boxes)if(box.contains(u,v)){
            JSONArray list=tools.all();
            tools.edit(list,m.index,list.optJSONObject(m.index));return true;
        }
        if(match!=null)for(RectF box:match.boxes)if(box.contains(u,v)){
            tools.edit(tools.all(),-1,jump);return true;
        }
        return false;
    }
    void begin(float x,float y){
        RectF dest=r.sheet.dest;
        if(!r.ready||!dest.contains(x,y)||r.sheet.pinch||r.dialog)return;
        x0=x1=x;y0=y1=y;anchor=-1;released=false;selecting=true;
        r.sheet.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
        if(words!=null){update();return;}
        final int request=++ticket,page=r.page;
        File source=new Personal(r).file(r.id);
        r.ui.postDelayed(()->{
            if(ticket==request&&selecting&&words==null)tools.toast("Menyiapkan teks halaman…");
        },550);
        worker.execute(()->{
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
            try(PDDocument doc=PdfWords.open(source,r.getCacheDir())){
                if(ticket!=request)return;
                PdfWords parsed=new PdfWords(doc,page);
                r.ui.post(()->{
                    if(ticket!=request||r.isDestroyed())return;
                    words=parsed;
                    if(selecting){update();if(released)finish();}
                });
            }catch(Exception|LinkageError|OutOfMemoryError error){
                r.ui.post(()->{
                    if(ticket!=request||!selecting)return;
                    cancel();
                    tools.toast(error instanceof SecurityException?"PDF ini membatasi akses teks.":"Teks tidak tersedia. Gunakan penanda halaman.");
                });
            }
        });
    }
    void cancel(){
        selecting=false;preview.clear();r.sheet.invalidate();
    }
    void update(){
        RectF dest=r.sheet.dest;
        if(anchor<0)anchor=words.nearest((x0-dest.left)/dest.width(),(y0-dest.top)/dest.height(),
            dest.width(),dest.height(),r.dp(15));
        if(anchor<0){
            cancel();tools.toast(words.text.isEmpty()?"Halaman ini tidak memiliki teks yang bisa dipilih. Gunakan penanda.":"Tekan lama tepat pada kata yang ingin disorot.");return;
        }
        int end=words.nearest((x1-dest.left)/dest.width(),(y1-dest.top)/dest.height(),
            dest.width(),dest.height(),r.dp(45));
        if(end<0)end=anchor;
        int[] span=words.words(anchor,end);first=span[0];last=span[1];
        preview=words.lines(first,Math.min(last,first+2000));r.sheet.invalidate();
    }
    void finish(){
        if(!selecting)return;
        released=true;
        if(words==null)return;
        cancel();
        if(last-first>2000){tools.toast("Pilih hingga 2.000 karakter.");return;}
        try{
            JSONObject q=words.quote(r.page,first,last);
            JSONArray list=tools.all();
            for(int i=0;i<list.length();i++){
                JSONObject old=list.getJSONObject(i);
                if(old.getInt("chapter")==r.page&&old.getInt("start")==first&&old.getString("text").equals(q.getString("text"))){
                    tools.edit(list,i,old);return;
                }
            }
            tools.edit(list,-1,q);
        }catch(JSONException e){tools.toast("Teks tidak dapat dipilih.");}
    }
    boolean touch(MotionEvent e){
        if(!selecting)return false;
        int action=e.getActionMasked();
        if(action==MotionEvent.ACTION_CANCEL||e.getPointerCount()>1||action==MotionEvent.ACTION_DOWN){
            cancel();return false;
        }
        x1=e.getX();y1=e.getY();
        if(words!=null)update();
        if(action==MotionEvent.ACTION_UP)finish();
        return true;
    }
}
