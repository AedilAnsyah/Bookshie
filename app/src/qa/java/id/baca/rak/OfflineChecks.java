package id.baca.rak;

import android.app.*;
import android.os.*;
import android.content.*;
import android.graphics.pdf.PdfDocument;
import java.io.*;
import java.util.zip.*;

public final class OfflineChecks extends Instrumentation {
    static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
    @Override public void onCreate(Bundle args){super.onCreate(args);start();}
    @Override public void onStart(){
        Bundle result=new Bundle();
        try{
            Context context=getTargetContext();
            check("id.bookshie.reader.qa".equals(context.getPackageName()),"QA package required");
            check(context.checkSelfPermission("android.permission.INTERNET")!=0,"network");
            testClock();
            testLibrary(context);
            result.putString("result","PASS offline clock, pace, PDF, EPUB, backup, restore, rollback and reader");
            finish(Activity.RESULT_OK,result);
        }catch(Throwable error){
            result.putString("error",android.util.Log.getStackTraceString(error));
            finish(Activity.RESULT_CANCELED,result);
        }
    }
    void testClock(){
        ReadingSession s=new ReadingSession();
        for(int duration:new int[]{15,30,60}){
            s.start(duration);s.advance(1000);s.paused=true;s.advance(9000);
            check(s.remaining==duration*60000-1000,"pause");
            s.paused=false;s.advance(s.remaining);check(s.expired&&s.clock().equals("00:00"),"end");
        }
        String history="";
        for(int i=0;i<3;i++){
            s.reset(0);s.advance(180000);s.observe(1,1);
            history=s.sample(history,false,0);
            if(i<2)check(ReadingSession.minutes(history,60)==-1,"insufficient data");
        }
        check(ReadingSession.minutes(history,60)==180,"median");
        check(s.sample(history,false,1).equals(history),"rereading");
        s.observe(10,1);check(s.sample(history,false,0).equals(history),"jump");
        s.reset(0);s.advance(60000);s.observe(200,900);
        check(ReadingSession.minutes("200,200,200",600)==3&&!s.sample("",true,0).isEmpty(),"words");
    }
    static byte[] pdf()throws Exception{
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        PdfDocument pdf=new PdfDocument();
        try{
            for(int i=1;i<=3;i++){
                PdfDocument.Page p=pdf.startPage(new PdfDocument.PageInfo.Builder(300,500,i).create());
                android.graphics.Paint ink=new android.graphics.Paint();
                ink.setTextSize(20);
                if(i==3)p.getCanvas().drawRect(0,0,100,200,ink);
                else p.getCanvas().drawText("Test "+i,48,126,ink);
                pdf.finishPage(p);
            }
            pdf.writeTo(out);
        }finally{pdf.close();}
        return out.toByteArray();
    }
    static byte[] epub()throws Exception{
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        try(ZipOutputStream z=new ZipOutputStream(out)){
            z.putNextEntry(new ZipEntry("META-INF/container.xml"));
            z.write("<container><rootfiles><rootfile full-path='book.opf'/></rootfiles></container>".getBytes());
            z.putNextEntry(new ZipEntry("book.opf"));
            z.write("<package><metadata><title>Uji</title><description>&lt;b&gt;Cerita&lt;/b&gt; baru</description></metadata><manifest><item id='a' href='a.xhtml' media-type='application/xhtml+xml'/></manifest><spine><itemref idref='a'/></spine></package>".getBytes());
            z.putNextEntry(new ZipEntry("a.xhtml"));
            z.write("<html><body><p>Satu dua tiga empat lima</p></body></html>".getBytes());
        }
        return out.toByteArray();
    }
    void testLibrary(Context context)throws Exception{
        Personal p=new Personal(context);
        SharedPreferences prefs=context.getSharedPreferences("rak",0);
        LibraryBackup.recover(p);
        for(String key:p.library.getAll().keySet())p.remove(key);
        prefs.edit().clear().commit();
        byte[] pdf=pdf(),epub=epub();
        String id=p.importStream(new ByteArrayInputStream(pdf),"Uji");
        String other=p.importStream(new ByteArrayInputStream(epub),"Uji");
        p.change(id,"Contoh","Anonim",2,"Sinopsis uji");
        p.saveCover(id,android.graphics.Bitmap.createBitmap(72,108,android.graphics.Bitmap.Config.ARGB_8888));
        String cover=p.cover(id);
        check(!cover.isEmpty()&&p.custom(id).isFile(),"custom cover");
        String organizer=new org.json.JSONObject().put("queue",new org.json.JSONArray().put(id))
            .put("racks",new org.json.JSONArray().put(new org.json.JSONObject().put("name","Uji")
                .put("ids",new org.json.JSONArray().put(id)))).toString();
        prefs.edit().putString("organizer",organizer).commit();
        prefs.edit().putInt("p"+id,1).putFloat("scroll"+other,.4f).putBoolean("fav"+id,true)
            .putLong("readms"+id,90000L).putString("marks"+id,"{\"1\":{\"note\":\"Tes\"}}").putInt("goal",25).commit();
        String quotes="[{\"chapter\":0,\"start\":5,\"text\":\"dua tiga\",\"color\":2,\"note\":\"Uji\"}]";
        prefs.edit().putString("quotes"+other,quotes).commit();
        com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(context);
        String pdfQuotes;
        try(com.tom_roush.pdfbox.pdmodel.PDDocument doc=PdfWords.open(p.file(id),context.getCacheDir())){
            PdfWords words=new PdfWords(doc,1);
            java.util.regex.Matcher hit=QuoteTools.pattern("TEST   2").matcher(words.text);
            check(hit.find(),"PDF phrase: "+words.text);
            int anchor=words.nearest(.19f,.235f,300,500,10);
            check(anchor>=0,"PDF hit testing");
            int[] span=words.words(anchor,anchor);
            check(words.text.substring(span[0],span[1]).equals("Test"),"PDF word");
            org.json.JSONObject q=words.quote(1,hit.start(),hit.end()).put("color",3).put("note","Uji");
            check(QuoteTools.valid(q),"PDF quote validation");
            android.graphics.RectF box=PdfWords.rect(q.getJSONArray("rects").getJSONArray(0));
            check(box!=null&&Math.abs(box.left-.16f)<.025&&box.top<.252&&box.bottom>.246,"PDF bounds "+box);
            check(new PdfWords(doc,2).text.isEmpty(),"image-only page");
            pdfQuotes=new org.json.JSONArray().put(q).toString();
            prefs.edit().putString("quotes"+id,pdfQuotes).commit();
        }
        try(Epub book=new Epub(p.file(other))){
            java.util.regex.Matcher hit=QuoteTools.pattern("DUA   tiga").matcher(book.searchable(0));
            check(hit.find()&&hit.start()==5,"search text and offsets");
        }
        ByteArrayOutputStream full=new ByteArrayOutputStream(),data=new ByteArrayOutputStream();
        try(LibraryBackup b=new LibraryBackup(p)){b.write(full,true);b.write(data,false);}
        check(p.remove(id)&&p.remove(other),"remove");
        check(!p.custom(id).exists(),"remove custom cover");
        prefs.edit().clear().commit();
        try(LibraryBackup b=new LibraryBackup(p)){
            b.preview(new ByteArrayInputStream(data.toByteArray()));
            check(b.missing==2&&b.notes==3,"preview data");b.merge();
        }
        check(p.all().length()==0&&prefs.getString("quotes"+other,"").contains("dua tiga"),"pending and quotes");
        p.importStream(new ByteArrayInputStream(pdf),"New");
        check(p.lookup(id).getString("t").equals("Contoh")&&prefs.getInt("p"+id,0)==1,"relink");
        check(p.lookup(id).getString("summary").equals("Sinopsis uji"),"summary relink");
        p.remove(id);p.remove(other);prefs.edit().clear().commit();
        try(LibraryBackup b=new LibraryBackup(p)){
            b.preview(new ByteArrayInputStream(full.toByteArray()));
            check(b.missing==0&&b.conflicts==0,"full");b.merge();
        }
        check(prefs.getString("quotes"+id,"").equals(pdfQuotes),"PDF quote restore");
        check(p.lookup(id).getString("summary").equals("Sinopsis uji")&&
            p.lookup(other).getString("summary").equals("Cerita baru"),"PDF and EPUB descriptions");
        check(cover.equals(p.cover(id))&&p.custom(id).exists(),"cover restore");
        check(new org.json.JSONObject(prefs.getString("organizer","{}")).getJSONArray("queue").getString(0).equals(id),"queue restore");
        check(p.all().length()==2&&prefs.getLong("readms"+id,0)==90000&&prefs.getFloat("scroll"+other,0)==.4f
            &&prefs.getBoolean("fav"+id,false)&&prefs.getInt("goal",0)==25&&prefs.getString("marks"+id,"").contains("Tes"),"restore");
        prefs.edit().putInt("goal",45).commit();
        try(LibraryBackup b=new LibraryBackup(p)){
            b.preview(new ByteArrayInputStream(full.toByteArray()));
            check(b.conflicts==2,"conflicts");b.merge();
        }
        check(prefs.getInt("goal",0)==45&&p.all().length()==2,"keep");
        try(LibraryBackup b=new LibraryBackup(p)){
            b.preview(new ByteArrayInputStream(full.toByteArray(),0,100));throw new AssertionError("bad zip");
        }catch(IOException expected){}
        prefs.edit().putBoolean("pending",true).commit();
        try(FileOutputStream out=new FileOutputStream(new File(p.dir,"restore.pending"))){
            out.write("{\"keys\":[\"pending\"],\"ids\":[],\"files\":[]}".getBytes());
        }
        LibraryBackup.recover(p);
        check(!prefs.contains("pending")&&p.all().length()==2,"rollback");
        for(String key:new String[]{id,other}){
            Reader reader=(Reader)startActivitySync(new Intent(context,Reader.class).putExtra("id",key)
                .putExtra("title","Uji").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            boolean[] ready={false};
            for(int i=0;i<100&&!ready[0];i++){
                SystemClock.sleep(100);
                runOnMainSync(()->ready[0]=reader.ready&&(!reader.isEpub||reader.words!=null));
            }
            check(ready[0],"reader ready "+key.equals(other));
            if(!reader.isEpub){
                boolean[] visible={false};
                runOnMainSync(()->{
                    reader.sheet.zoom(2);
                    reader.quotes.go(reader.quotes.all().optJSONObject(0));
                    visible[0]=reader.layer.saved.size()==1&&reader.layer.match!=null&&reader.sheet.z==2;
                });
                check(visible[0],"PDF overlay after zoom");
            }
            if(reader.isEpub){
                // The page becomes readable before both asynchronous JS calls have drawn its marks.
                long deadline=SystemClock.elapsedRealtime()+5000;
                String selected=null;
                do {
                    java.util.concurrent.CompletableFuture<String> result=new java.util.concurrent.CompletableFuture<>();
                    runOnMainSync(()->reader.article.evaluateJavascript(
                        "Array.from(document.querySelectorAll('mark'),m=>m.textContent).join('')",result::complete));
                    selected=result.get(2,java.util.concurrent.TimeUnit.SECONDS);
                    if("\"dua tiga\"".equals(selected))break;
                    SystemClock.sleep(100);
                }while(SystemClock.elapsedRealtime()<deadline);
                check("\"dua tiga\"".equals(selected),"restored highlight "+selected);
            }
            boolean[] ok={false};
            runOnMainSync(()->{
                reader.focus();
                boolean hidden=reader.top.getVisibility()==8&&reader.bottom.getVisibility()==8;
                reader.onBackPressed();
                reader.session.start(15);
                reader.foreground=true;reader.active=reader.start=SystemClock.elapsedRealtime()-2000;
                reader.record();long left=reader.session.remaining;
                reader.foreground=false;reader.start-=5000;reader.record();
                ok[0]=hidden&&!reader.focused&&!reader.isFinishing()&&left<=898000&&reader.session.remaining==left
                    &&(!reader.isEpub||reader.words[1]==5);
                reader.finish();
            });
            check(ok[0],"focus, time and words");waitForIdleSync();
        }
    }
}
