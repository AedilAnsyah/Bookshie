package id.baca.rak;
import android.os.*;
import android.webkit.*;
import org.json.*;
import android.view.*;
import android.widget.*;
import android.graphics.*;
import android.graphics.pdf.PdfRenderer;
import android.content.*;
import android.app.AlertDialog;
import java.time.*;
import java.io.*;
import java.util.concurrent.*;

public class Reader extends Base {
    Epub ebook;
    boolean isEpub;
    WebView article;
    TextView stats,bookmark;
    int paper;
    float restore;
    int range(){return Math.max(0,Math.round(article.getContentHeight()*article.getScale())-article.getHeight());}
    float fraction(){return range()==0?0:Math.max(0,Math.min(1,article.getScrollY()/(float)range()));}
    void saveOffset(){
        if(isEpub&&ready)pref.edit().putFloat("scroll"+id,fraction()).apply();
    }
    String unit(){return isEpub?"Bagian ":"Halaman ";}
    QuoteTools quotes;
    PdfLayer layer;
    @Override public void onActionModeStarted(ActionMode mode){
        super.onActionModeStarted(mode);
        if(article!=null&&quotes!=null&&article.hasFocus())quotes.addSelectionAction(mode);
    }
    void initArticle(){
        article=new WebView(this);
        quotes=new QuoteTools(this);
        article.getSettings().setJavaScriptEnabled(true);
        article.getSettings().setAllowFileAccess(false);
        article.getSettings().setAllowContentAccess(false);
        article.getSettings().setBlockNetworkLoads(true);
        if(Build.VERSION.SDK_INT>=33)article.getSettings().setAlgorithmicDarkeningAllowed(false);
        article.setWebViewClient(new WebViewClient(){
            public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest req){return true;}
            @Override public void onPageFinished(WebView v,String url){
                int token=version;
                if(isDestroyed()||!("https://reader.invalid/"+token+"/").equals(url))return;
                v.setAlpha(1);
                v.postVisualStateCallback(token,new WebView.VisualStateCallback(){
                    @Override public void onComplete(long request){
                        if(token!=version||isDestroyed())return;
                        v.scrollTo(0,Math.round(range()*restore));v.setAlpha(1);
                        hint.setVisibility(View.GONE);
                        ready=true;active=start=SystemClock.elapsedRealtime();
                        quotes.loaded();
                        pref.edit().putInt("p"+id,page).putFloat("scroll"+id,restore).putLong("last"+id,System.currentTimeMillis()).apply();
                        updateStats();
                    }
                });
            }
        });
        article.setOnScrollChangeListener((v,x,y,ox,oy)->{
            if(!ready)return;
            ui.removeCallbacks(offsetTask);ui.postDelayed(offsetTask,350);
        });
        GestureDetector taps=new GestureDetector(this,new GestureDetector.SimpleOnGestureListener(){
            public boolean onDown(MotionEvent e){return true;}
            public boolean onSingleTapConfirmed(MotionEvent ev){
                if(!ready)return true;
                float ratio=ev.getX()/article.getWidth();
                if(ratio<.18)step(-1);
                else if(ratio>.82)step(1);
                else focus();
                return true;
            }
        });
        article.setOnTouchListener((v,e)->{taps.onTouchEvent(e);return false;});
        frame.addView(article,0);
        sheet.setVisibility(View.GONE);
    }
    final Runnable offsetTask=()->{saveOffset();updateStats();};
    final ReadingSession session=new ReadingSession();
    volatile boolean stopCounting;
    long[] words;
    boolean focused;
    void focus(){
        focused=!focused;
        int visibility=focused?View.GONE:View.VISIBLE;
        top.setVisibility(visibility);bottom.setVisibility(visibility);
        if(focused)getWindow().getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        else bars(dark);
    }
    @Override public void onBackPressed(){
        if(focused)focus();
        else if(quotes!=null&&quotes.returnToResults!=null)quotes.returnToResults.run();
        else finish();
    }
    void countWords(File file){
        if(!isEpub||pref.contains("words"+id)){
            if(isEpub)try{
                JSONArray saved=new JSONArray(pref.getString("words"+id,"[]"));
                long[] counts=new long[saved.length()];
                for(int i=0;i<counts.length;i++)counts[i]=saved.getLong(i);
                if(counts.length==total+1)words=counts;
            }catch(Exception ignored){}
            if(!isEpub||words!=null)return;
        }
        Thread worker=new Thread(()->{
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
            try(Epub book=new Epub(file)){
                long[] counts=new long[book.paths.size()+1];
                JSONArray cache=new JSONArray().put(0);
                for(int i=0;i<counts.length-1;i++){
                    if(stopCounting)return;
                    String body=book.parse(book.paths.get(i),false).body().text();
                    java.util.regex.Matcher tokens=java.util.regex.Pattern.compile("\\S+").matcher(body);
                    long n=0;while(tokens.find())n++;
                    counts[i+1]=counts[i]+n;cache.put(counts[i+1]);
                }
                if(!stopCounting){
                    pref.edit().putString("words"+id,cache.toString()).apply();
                    ui.post(()->{if(!stopCounting){words=counts;session.first=-1;}});
                }
            }catch(Exception|OutOfMemoryError ignored){}
        },"Bookshie-word-count");
        worker.start();
    }
    double progressUnits(){
        if(!isEpub)return page;
        if(words==null)return 0;
        return words[page]+(words[page+1]-words[page])*(range()==0?1:fraction());
    }
    String estimate(){
        if(isEpub&&(words==null||words[total]==0))return "Jumlah kata belum tersedia";
        double left=(isEpub?words[total]:total-1)-progressUnits();
        int mins=ReadingSession.minutes(pref.getString("pace"+id,""),left);
        if(mins<0)return "Belum cukup data · perlu 3 sesi baca";
        if(mins==0)return "Akhir buku";
        return "Sekitar "+(mins>=60?mins/60+" jam ":"")+(mins%60==0?"":mins%60+" mnt ")
            +"· "+(int)Math.ceil(mins/(double)goal())+" hari sesuai target";
    }
    void finishSample(){
        if(total==0||session.first<0)return;
        String key="pace"+id;
        String history=pref.getString(key,"");
        String sample=session.sample(history,isEpub,pref.getFloat("furthest"+id,0));
        if(session.furthest>pref.getFloat("furthest"+id,0))
            pref.edit().putFloat("furthest"+id,(float)session.furthest).apply();
        if(!sample.equals(history))pref.edit().putString(key,sample).apply();
        session.first=-1;
    }
    void timerMenu(){
        String[] items=session.remaining>0?
            new String[]{session.paused?"Lanjutkan timer":"Jeda timer","Hentikan timer","15 menit","30 menit","60 menit"}:
            new String[]{"15 menit","30 menit","60 menit"};
        present(alert().setTitle(session.remaining>0?"Timer · "+session.clock():"Timer membaca")
            .setItems(items,(d,i)->{
                if(items.length==5&&i==0)session.paused=!session.paused;
                else if(items.length==5&&i==1)session.start(0);
                else session.start(new int[]{15,30,60}[i-(items.length-3)]);
                updateStats();
            }).setNegativeButton("Batal",null));
    }
    void checkTimer(){
        if(!session.expired||dialog||!foreground||isFinishing()||isDestroyed())return;
        session.expired=false;
        present(alert().setTitle("Waktu baca selesai").setMessage("Mau melanjutkan dari sini?")
            .setPositiveButton("Lanjut baca",null).setNeutralButton("+15 menit",(d,w)->session.start(15))
            .setNegativeButton("Selesai",(d,w)->finish()));
    }
    void step(int dir){
        if(!isEpub){show(page+dir);return;}
        if(!ready)return;
        if(dir<0?article.canScrollVertically(-1):article.canScrollVertically(1)){
            if(dir>0)article.pageDown(false);else article.pageUp(false);
        }else if(page+dir>=0&&page+dir<total)openSection(page+dir,dir>0?0:1);
        else Toast.makeText(this,dir>0?"Akhir buku":"Awal buku",Toast.LENGTH_SHORT).show();
    }
    void openSection(int index,float offset){
        if(index<0||index>=total||ebook==null)return;
        saveOffset();record();ready=false;
        int token=++version;page=index;restore=offset;
        seek.setProgress(page);position.setText("Bab "+(page+1)+" / "+total+"  ▾");
        article.setAlpha(0);hint.setText("Memuat…");hint.setVisibility(View.VISIBLE);
        article.setBackgroundColor(paperColor());
        String css="body{margin:24px "+pref.getInt("margin",20)+"px 45px;font-family:"+(pref.getBoolean("serif",true)?"serif":"sans-serif")+";font-size:"+pref.getInt("size",19)+"px;line-height:"+pref.getInt("leading",17)/10f+";overflow-wrap:anywhere;color:"+(paper==2?"#e5e2f4":"#26231f")+";background:"+paperHex()+"}h1,h2,h3{line-height:1.25;font-size:1.45em}p{margin:0 0 .95em}img{max-width:100%;max-height:85vh;display:block;margin:auto}blockquote,figure{margin:1em}pre{white-space:pre-wrap}table{width:100%;table-layout:fixed}";
        jobs.execute(()->{
            if(token!=version)return;
            try{
                String html="<!doctype html><html><head><meta charset=utf-8><meta http-equiv=\"Content-Security-Policy\" content=\"default-src 'none'; img-src data:; style-src 'unsafe-inline'\"><meta name=viewport content='width=device-width, initial-scale=1'><style>"+css+"</style></head><body>"+ebook.chapter(index)+"</body></html>";
                ui.post(()->{if(token==version)article.loadDataWithBaseURL("https://reader.invalid/"+token+"/",html,"text/html","UTF-8",null);});
            }catch(Exception|OutOfMemoryError ex){
                ui.post(()->{if(token==version)hint.setText("Bagian ini gagal dibuka. Pilih bagian lain lewat daftar isi.");});
            }
        });
    }
    String paperHex(){return new String[]{"#ffffff","#f5e9cc","#171822"}[paper];}
    int paperColor(){return Color.parseColor(paperHex());}
    void updateStats(){
        if(total<1||isDestroyed())return;
        long mins=time(LocalDate.now())/60000;
        float where=isEpub?(page+(range()==0?1:fraction())):page+1;
        String line=Math.round(where*100/total)+"%   ·   Hari ini "+mins+"/"+goal()+" mnt";
        if(ready&&(!isEpub||words!=null))session.observe(progressUnits(),isEpub?900:1);
        if(session.remaining>0)line=Math.round(where*100/total)+"%  ·  "+(session.paused?"Jeda ": "Timer ")+session.clock();
        if(!line.contentEquals(stats.getText()))stats.setText(line);
        bookmark.setText(marks().has(""+page)?"★":"☆");
    }
    JSONObject marks(){
        try{return new JSONObject(pref.getString("marks"+id,"{}"));}catch(Exception ex){return new JSONObject();}
    }
    void annotate(){
        if(!ready)return;
        JSONObject all=marks();String key=""+page;
        JSONObject previous=all.optJSONObject(key);
        EditText note=input();note.setMaxLines(5);note.setHint("Catatan opsional");
        note.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(1000)});
        if(previous!=null)note.setText(previous.optString("note"));
        AlertDialog.Builder builder=alert().setTitle("Penanda · "+unit()+(page+1)).setView(note).setNegativeButton("Batal",null)
            .setPositiveButton("Simpan",(d,w)->{
                try{all.put(key,new JSONObject().put("note",note.getText().toString()).put("offset",isEpub?fraction():0));}
                catch(JSONException ignored){}
                pref.edit().putString("marks"+id,all.toString()).apply();updateStats();
                Toast.makeText(this,"Penanda tersimpan",Toast.LENGTH_SHORT).show();
            });
        if(previous!=null)builder.setNeutralButton("Hapus",(d,w)->{all.remove(key);pref.edit().putString("marks"+id,all.toString()).apply();updateStats();});
        present(builder);
    }
    void listMarks(){
        JSONObject all=marks();
        java.util.ArrayList<Integer> keys=new java.util.ArrayList<>();
        for(java.util.Iterator<String> it=all.keys();it.hasNext();)keys.add(Integer.parseInt(it.next()));
        java.util.Collections.sort(keys);
        String[] lines=new String[keys.size()];
        for(int i=0;i<lines.length;i++){
            int n=keys.get(i);
            String note=all.optJSONObject(""+n).optString("note");
            lines[i]=unit()+(n+1)+(note.isEmpty()?"":"\n"+note);
        }
        AlertDialog.Builder b=alert().setTitle("Penanda & catatan").setNegativeButton("Tutup",null);
        if(keys.isEmpty())b.setMessage("Ketuk ☆ saat membaca untuk menyimpan posisi dan catatan.");
        else b.setItems(lines,(d,w)->{
            int n=keys.get(w);
            if(isEpub)openSection(n,(float)all.optJSONObject(""+n).optDouble("offset",0));else show(n);
        });
        present(b);
    }
    void toc(){
        if(ebook==null)return;
        String[] items=new String[total];
        for(int i=0;i<total;i++)items[i]=(i+1)+"   "+ebook.labels.get(i);
        present(alert().setTitle("Daftar isi").setSingleChoiceItems(items,page,(d,w)->{d.dismiss();openSection(w,0);}).setNegativeButton("Tutup",null));
    }
    void present(AlertDialog.Builder b){
        record();dialog=true;
        AlertDialog d=b.create();d.setOnDismissListener(v->{dialog=false;active=start=SystemClock.elapsedRealtime();});d.show();
    }
    int accent(){return dark?0xffc9baff:0xff146752;}
    int soft(){return dark?0xff302e51:0xffdef5ea;}
    AlertDialog.Builder alert(){
        return new AlertDialog.Builder(this,dark?android.R.style.Theme_Material_Dialog_Alert:android.R.style.Theme_Material_Light_Dialog_Alert);
    }
    EditText input(){
        EditText e=new EditText(alert().getContext());
        e.setPadding(dp(24),dp(14),dp(24),dp(14));return e;
    }
    android.graphics.drawable.GradientDrawable rounded(int fill,int radius){
        android.graphics.drawable.GradientDrawable g=new android.graphics.drawable.GradientDrawable();
        g.setColor(fill);g.setCornerRadius(dp(radius));return g;
    }
    void chip(TextView t,int fill){
        t.setTextColor(accent());t.setTypeface(Typeface.create("sans-serif-medium",0));
        t.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x33729287),rounded(fill,16),rounded(Color.WHITE,16)));
    }
    void tint(SeekBar b){
        android.content.res.ColorStateList color=android.content.res.ColorStateList.valueOf(accent());
        b.setProgressTintList(color);b.setThumbTintList(color);
    }
    void action(LinearLayout parent,String label,View.OnClickListener fn){
        TextView t=text(label,15,fn);chip(t,soft());
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(48));
        lp.topMargin=dp(8);parent.addView(t,lp);
    }
    void swatches(LinearLayout parent){
        LinearLayout row=bar();parent.addView(row,-1,dp(68));
        int[] colors={0xffffffff,0xfff6e6c9,0xff202236};
        TextView[] tiles=new TextView[3];
        for(int i=0;i<3;i++){
            final int index=i;
            TextView t=text(new String[]{"Putih","Sepia","Gelap"}[i],14,v->{
                paper=index;pref.edit().putInt("paper",paper).apply();applyColors();
                for(int k=0;k<3;k++)selectTile(tiles[k],colors[k],k==paper);
            });
            tiles[i]=t;selectTile(t,colors[i],i==paper);
            t.setTextColor(i==2?Color.WHITE:0xff172623);
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(48),1);
            if(i>0)lp.leftMargin=dp(8);row.addView(t,lp);
        }
    }
    void selectTile(TextView tile,int fill,boolean active){
        android.graphics.drawable.GradientDrawable shape=rounded(fill,15);
        shape.setStroke(dp(active?3:1),active?accent():0x66828593);
        tile.setBackground(shape);tile.setSelected(active);
    }
    void brightness(int value){
        WindowManager.LayoutParams params=getWindow().getAttributes();
        params.screenBrightness=value==0?-1f:Math.max(.05f,value/100f);
        getWindow().setAttributes(params);
    }
    void slider(LinearLayout options,String name,String key,int min,int max,int fallback){
        TextView label=text(name+"   "+pref.getInt(key,fallback),14,null);label.setGravity(Gravity.START);label.setPadding(0,dp(12),0,0);
        options.addView(label);
        SeekBar b=new SeekBar(this);tint(b);b.setMax(max-min);
        int current=pref.getInt(key,fallback);
        b.setProgress(current-min);
        b.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar bar,int p,boolean user){
                int val=p+min;
                label.setText(name+"   "+val);if(key.equals("light"))brightness(val);
            }
            public void onStartTrackingTouch(SeekBar bar){}
            public void onStopTrackingTouch(SeekBar bar){
                int val=bar.getProgress()+min;
                pref.edit().putInt(key,val).apply();
            }
        });
        options.addView(b,-1,dp(43));
    }
    void options(){
        if(!ready)return;
        ScrollView scroll=new ScrollView(this);LinearLayout opts=bar();opts.setOrientation(LinearLayout.VERTICAL);
        opts.setBackground(rounded(bg(),24));opts.setPadding(dp(22),dp(12),dp(22),dp(18));scroll.addView(opts);
        android.app.Dialog d=new android.app.Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        d.setContentView(scroll);
        Window window=d.getWindow();window.setGravity(Gravity.BOTTOM);
        window.setBackgroundDrawable(rounded(bg(),24));
        window.setLayout(-1,-2);
        LinearLayout header=bar();opts.addView(header,-1,dp(54));
        TextView heading=text("Pengaturan baca",19,null);heading.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        heading.setTypeface(Typeface.DEFAULT_BOLD);header.addView(heading,new LinearLayout.LayoutParams(0,-1,1));
        TextView done=text("Selesai",14,v->d.dismiss());chip(done,Color.TRANSPARENT);
        header.addView(done,dp(72),dp(48));
        TextView eta=text(estimate(),14,null);
        eta.setMaxLines(2);eta.setTextColor(accent());opts.addView(eta,-1,dp(44));
        action(opts,session.remaining>0?"Timer · "+session.clock()+(session.paused?" · Dijeda":""):"Timer membaca",v->{d.dismiss();ui.post(this::timerMenu);});
        action(opts,"Mode fokus",v->{d.dismiss();focus();});
        swatches(opts);
        action(opts,"Penanda & catatan",v->{d.dismiss();listMarks();});
        action(opts,isEpub?"Cari dalam EPUB":"Cari dalam PDF",v->{d.dismiss();ui.post(quotes::search);});
        action(opts,"Kutipan saya",v->{d.dismiss();ui.post(quotes::list);});
        if(isEpub){
            action(opts,"Daftar isi",v->{d.dismiss();toc();});
            slider(opts,"Ukuran huruf","size",14,36,19);
            slider(opts,"Jarak baris","leading",12,24,17);
            slider(opts,"Margin samping","margin",8,48,20);
            Switch serif=new Switch(this);serif.setText("Huruf serif");serif.setTextColor(ink());
            serif.setChecked(pref.getBoolean("serif",true));
            serif.setOnCheckedChangeListener((b,value)->pref.edit().putBoolean("serif",value).apply());
            opts.addView(serif,-1,dp(47));
        }else{
            action(opts,pref.getBoolean("fit"+id,false)?"Tampilkan halaman penuh":"Sesuaikan dengan lebar layar",v->{d.dismiss();sheet.fit();});
        }
        slider(opts,"Kecerahan · 0 untuk otomatis","light",0,100,0);
        Switch awake=new Switch(this);awake.setText("Jaga layar tetap menyala");awake.setTextColor(ink());
        awake.setChecked(pref.getBoolean("awake",false));
        awake.setOnCheckedChangeListener((b,value)->{pref.edit().putBoolean("awake",value).apply();frame.setKeepScreenOn(value);});
        opts.addView(awake,-1,dp(48));
        record();dialog=true;
        d.setOnDismissListener(v->{
            dialog=false;active=start=SystemClock.elapsedRealtime();
            if(isEpub&&ready)openSection(page,fraction());
        });
        d.show();
    }
    void font(int delta){
        if(!ready)return;
        int size=Math.max(14,Math.min(36,pref.getInt("size",19)+delta));
        pref.edit().putInt("size",size).apply();
        openSection(page,fraction());
    }
    String id;
    Handler ui=new Handler(Looper.getMainLooper());
    ExecutorService jobs=Executors.newSingleThreadExecutor();
    PdfRenderer pdf;
    Sheet sheet;
    LinearLayout top,bottom;
    FrameLayout frame;
    TextView position,hint,mode;
    SeekBar seek;
    int total,page;
    volatile int version;
    boolean foreground,ready,invert,dialog;
    long start,active;
    Runnable tick=new Runnable(){public void run(){record();if(ready)updateStats();checkTimer();if(foreground)ui.postDelayed(this,1000);}};
    void record(){
        long now=SystemClock.elapsedRealtime();
        long ms=Math.max(0,Math.min(now,active+180000)-start);
        start=now;
        if(!foreground||!ready||dialog||ms<=0)return;
        session.advance(ms);
        long end=System.currentTimeMillis();
        LocalDate day=LocalDate.now();
        long today=Math.min(ms,Math.max(0,end-day.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()));
        add(day,today);
        if(ms>today)add(day.minusDays(1),ms-today);
    }
    void add(LocalDate d,long ms){
        long value=time(d)+ms;
        SharedPreferences.Editor ed=pref.edit().putLong("ms"+d,value)
            .putLong("readms"+id,pref.getLong("readms"+id,0)+ms);
        if(value>=goal()*60000L&&!done(d)){
            ed.putBoolean("won"+d,true);
            Toast.makeText(this,"Target tercapai! Satu hari lagi untuk streak kamu.",Toast.LENGTH_SHORT).show();
        }
        ed.apply();
    }
    @Override protected void onResume(){super.onResume();foreground=true;active=start=SystemClock.elapsedRealtime();tick.run();}
    @Override protected void onPause(){
        saveOffset();record();
        if(ready)updateStats();
        finishSample();
        if(id!=null)pref.edit().putLong("timer"+id,session.remaining)
            .putBoolean("paused"+id,session.paused).apply();
        foreground=false;ui.removeCallbacks(tick);super.onPause();
    }
    @Override public boolean dispatchTouchEvent(MotionEvent e){
        if(e.getActionMasked()==MotionEvent.ACTION_DOWN){long now=SystemClock.elapsedRealtime();if(now-active>180000)record();active=now;}
        return super.dispatchTouchEvent(e);
    }
    int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    int ink(){return Color.parseColor(dark?"#f5f3ff":"#172623");}
    int bg(){return Color.parseColor(dark?"#101324":"#fcfbf8");}
    TextView text(String s,int size,View.OnClickListener fn){
        TextView t=new TextView(this);t.setText(s);t.setGravity(Gravity.CENTER);
        t.setTextSize(size);t.setTextColor(ink());t.setMaxLines(1);t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        if(fn!=null){t.setOnClickListener(fn);t.setMinWidth(dp(48));t.setMinHeight(dp(48));}
        return t;
    }
    LinearLayout bar(){
        LinearLayout b=new LinearLayout(this);b.setGravity(Gravity.CENTER);b.setBackgroundColor(bg());return b;
    }
    @Override protected void onCreate(Bundle saved){
        super.onCreate(saved);
        id=getIntent().getStringExtra("id");
        if(id==null||!id.matches("[a-f0-9]{16}")){finish();return;}
        Personal personal=new Personal(this);
        JSONObject mine=personal.lookup(id);
        if(mine==null){finish();return;}
        isEpub="EPUB".equals(mine.optString("y"));
        session.remaining=pref.getLong("timer"+id,0);
        session.paused=pref.getBoolean("paused"+id,false);
        paper=pref.getInt("paper",pref.getBoolean("invert",dark)?2:0);
        brightness(pref.getInt("light",0));
        LinearLayout root=bar();root.setOrientation(LinearLayout.VERTICAL);
        top=bar();top.setPadding(dp(4),0,dp(12),0);root.addView(top,-1,dp(60));
        TextView back=text("←",25,v->finish());back.setContentDescription("Kembali");top.addView(back);
        TextView title=text(getIntent().getStringExtra("title"),16,null);title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);title.setPadding(dp(5),0,0,0);top.addView(title,new LinearLayout.LayoutParams(0,-1,1));
        bookmark=text("☆",26,v->annotate());bookmark.setContentDescription("Simpan penanda dan catatan");
        bookmark.setOnLongClickListener(v->{listMarks();return true;});top.addView(bookmark);
        mode=text("Aa",18,v->options());mode.setContentDescription("Pengaturan baca");chip(bookmark,Color.TRANSPARENT);chip(mode,soft());top.addView(mode,dp(46),dp(42));
        frame=new FrameLayout(this);root.addView(frame,new LinearLayout.LayoutParams(-1,0,1));
        sheet=new Sheet();frame.addView(sheet);
        hint=text("Membuka buku…",15,null);
        frame.addView(hint,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout panel=bar();panel.setOrientation(LinearLayout.VERTICAL);bottom=panel;root.addView(panel,-1,-2);
        panel.setPadding(dp(14),0,dp(14),dp(8));
        LinearLayout status=bar();panel.addView(status,-1,dp(42));
        stats=text("",12,null);stats.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);
        stats.setPadding(dp(6),0,0,0);
        stats.setOnClickListener(v->timerMenu());stats.setContentDescription("Timer membaca");
        status.addView(stats,new LinearLayout.LayoutParams(0,-1,1));
        TextView link=text(isEpub?"Daftar isi  ›":"Penanda  ›",13,v->{if(isEpub)toc();else listMarks();});
        chip(link,Color.TRANSPARENT);status.addView(link,dp(90),-1);
        frame.setKeepScreenOn(pref.getBoolean("awake",false));
        if(isEpub)initArticle();
        else{
            com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(getApplicationContext());
            quotes=new QuoteTools(this);layer=new PdfLayer(this);
        }
        seek=new SeekBar(this);seek.setEnabled(false);tint(seek);
        panel.addView(seek,-1,dp(32));
        LinearLayout btns=bar();panel.addView(btns,-1,dp(48));
        LinearLayout pages=bar();pages.setBackground(rounded(dark?0xff1e2239:0xffedf1ee,18));
        btns.addView(pages,new LinearLayout.LayoutParams(0,-1,1));
        TextView prev=text("‹",29,v->step(-1)),next=text("›",29,v->step(1));
        prev.setContentDescription("Sebelumnya");next.setContentDescription("Berikutnya");
        pages.addView(prev,dp(44),-1);
        position=text("…",14,v->jump());position.setAutoSizeTextTypeUniformWithConfiguration(10,14,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        pages.addView(position,new LinearLayout.LayoutParams(0,-1,1));
        pages.addView(next,dp(44),-1);
        btns.addView(new Space(this),dp(10),1);
        LinearLayout zoom=bar();zoom.setBackground(rounded(soft(),18));btns.addView(zoom,dp(96),-1);
        TextView minus=text("−",23,v->{if(isEpub)font(-1);else sheet.zoom(.72f);});
        TextView plus=text("+",23,v->{if(isEpub)font(1);else sheet.zoom(1.4f);});
        minus.setContentDescription("Perkecil");plus.setContentDescription("Perbesar");
        zoom.addView(minus,dp(48),-1);zoom.addView(plus,dp(48),-1);
        for(TextView t:new TextView[]{prev,next,position,minus,plus})chip(t,Color.TRANSPARENT);
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar b){}
            public void onStopTrackingTouch(SeekBar b){show(b.getProgress());}
            public void onProgressChanged(SeekBar b,int p,boolean user){if(user)position.setText((p+1)+" / "+total);}
        });
        mount(root,dark);applyColors();
        android.util.DisplayMetrics dm=getResources().getDisplayMetrics();
        screenWidth=dm.widthPixels;screenHeight=dm.heightPixels;
        jobs.execute(()->{
            try{
                File file=personal.file(id);
                if(isEpub)ebook=new Epub(file);
                else pdf=new PdfRenderer(ParcelFileDescriptor.open(file,ParcelFileDescriptor.MODE_READ_ONLY));
                int count=isEpub?ebook.paths.size():pdf.getPageCount();
                ui.post(()->{
                    if(isDestroyed()||isFinishing())return;
                    total=count;countWords(file);seek.setMax(count-1);seek.setEnabled(true);
                    int initial=Math.min(count-1,pref.getInt("p"+id,0));
                    if(isEpub)openSection(initial,pref.getFloat("scroll"+id,0));else show(initial);
                });
            }catch(Exception e){ui.post(()->hint.setText("Buku gagal dibuka. Cek ruang penyimpanan."));}
        });
    }
    void applyColors(){
        invert=paper==2;
        frame.setBackgroundColor(invert?0xff171822:0xffe6e6e2);
        hint.setTextColor(invert?Color.WHITE:Color.BLACK);
        sheet.paint.setColorFilter(invert?new ColorMatrixColorFilter(new float[]{-0.92f,0,0,0,244,0,-0.92f,0,0,244,0,0,-0.87f,0,249,0,0,0,1,0}):null);
        if(paper==1)sheet.paint.setColorFilter(new ColorMatrixColorFilter(new float[]{.94f,0,0,0,5,0,.89f,0,0,5,0,0,.78f,0,5,0,0,0,1,0}));
        if(isEpub)frame.setBackgroundColor(paperColor());
        sheet.invalidate();
    }
    void jump(){
        if(total==0)return;
        EditText field=input();field.setInputType(2);field.setHint("1 – "+total);
        record();dialog=true;
        AlertDialog dlg=alert().setTitle(isEpub?"Ke bagian":"Ke halaman").setView(field).setNegativeButton("Batal",null)
            .setPositiveButton("Buka",(v,w)->{
                try{int p=Integer.parseInt(field.getText().toString());if(p>0&&p<=total){show(p-1);return;}}catch(Exception ignored){}
                Toast.makeText(this,"Nomor halaman di luar rentang",Toast.LENGTH_SHORT).show();
            }).create();
        dlg.setOnDismissListener(v->{dialog=false;active=start=SystemClock.elapsedRealtime();});dlg.show();
    }
    // Only the worker owns PdfRenderer. Already displayed bitmaps are never recycled manually.
    final android.util.LruCache<Integer,Bitmap> pages=new android.util.LruCache<>(3);
    int screenWidth,screenHeight;
    Bitmap renderPage(int index,boolean sharp) throws IOException {
        if(!sharp){
            Bitmap hit=pages.get(index);
            if(hit!=null)return hit;
        }
        try(PdfRenderer.Page pg=pdf.openPage(index)){
            int w=pg.getWidth(),h=pg.getHeight();
            double fit=Math.min(screenWidth/(double)w,screenHeight/(double)h);
            double scale=sharp?Math.min(3000.0/Math.max(w,h),Math.sqrt(5500000.0/w/h)):
                Math.min(fit*1.12,Math.sqrt(2350000.0/w/h));
            Bitmap img=Bitmap.createBitmap(Math.max(1,(int)(w*scale)),Math.max(1,(int)(h*scale)),Bitmap.Config.ARGB_8888);
            img.eraseColor(Color.WHITE);
            pg.render(img,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
            img.prepareToDraw();
            if(!sharp)pages.put(index,img);
            return img;
        }
    }
    void preload(int index,int ticket){
        if(index<0||index>=total||ticket!=version||jobs.isShutdown())return;
        jobs.execute(()->{
            if(ticket!=version)return;
            try{renderPage(index,false);}catch(Exception|OutOfMemoryError ignored){}
        });
    }
    void show(int index){
        if(index<0||index>=total)return;
        if(isEpub){openSection(index,0);return;}
        if(ready&&page==index)return;
        layer.reset();
        int direction=index>=page?1:-1;
        record();ready=false;int ticket=++version;page=index;
        seek.setProgress(page);position.setText("Hal. "+(page+1)+" / "+total+"  ▾");
        Bitmap hit=pages.get(index);
        if(hit!=null){display(hit,ticket,direction);return;}
        ui.postDelayed(()->{
            if(ticket==version&&!ready&&!isDestroyed()){
                hint.setText("Memuat…");hint.setVisibility(View.VISIBLE);
            }
        },160);
        jobs.execute(()->{
            if(ticket!=version)return;
            try{
                Bitmap img=renderPage(index,false);
                ui.post(()->display(img,ticket,direction));
            }catch(Exception|OutOfMemoryError e){
                ui.post(()->{if(ticket==version){sheet.img=null;sheet.invalidate();version++;hint.setText("Halaman tidak bisa ditampilkan");hint.setVisibility(View.VISIBLE);}});
            }
        });
    }
    void display(Bitmap img,int ticket,int direction){
        if(ticket!=version||isDestroyed()||isFinishing())return;
        boolean moving=sheet.img!=null;
        sheet.img=img;sheet.x=sheet.y=0;sheet.z=1;sheet.sharp=false;
        sheet.animate().cancel();sheet.setTranslationX(0);
        if(moving){
            sheet.setTranslationX(direction*dp(11));
            sheet.animate().translationX(0).setDuration(130).setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
        }
        sheet.invalidate();hint.setVisibility(View.GONE);
        ready=true;active=start=SystemClock.elapsedRealtime();
        pref.edit().putInt("p"+id,page).putLong("last"+id,System.currentTimeMillis()).apply();
        updateStats();
        if(pref.getBoolean("fit"+id,false))sheet.fitWidth();
        quotes.loaded();
        for(int key:pages.snapshot().keySet())if(Math.abs(key-page)>1)pages.remove(key);
        preload(page+direction,ticket);
        ui.postDelayed(()->preload(page-direction,ticket),220);
    }
    final Runnable sharpen=()->{
        if(!ready||sheet.z<=1.15f||sheet.sharp||jobs.isShutdown())return;
        final int ticket=version,index=page;
        sheet.sharp=true;
        jobs.execute(()->{
            if(ticket!=version)return;
            try{
                Bitmap img=renderPage(index,true);
                ui.post(()->{if(version==ticket){sheet.img=img;sheet.invalidate();}});
            }catch(Exception|OutOfMemoryError ignored){}
        });
    };
    @Override protected void onDestroy(){
        if(quotes!=null)quotes.cancel();
        if(layer!=null)layer.close();
        stopCounting=true;
        if(article!=null){frame.removeView(article);article.destroy();}
        version++;ui.removeCallbacksAndMessages(null);jobs.execute(()->{pages.evictAll();if(pdf!=null)pdf.close();if(ebook!=null)try{ebook.close();}catch(IOException ignored){}});jobs.shutdown();super.onDestroy();
    }
    class Sheet extends View {
        Bitmap img;float z=1,x,y;boolean pinch,sharp,hitMark;
        final RectF dest=new RectF();
        Paint paint=new Paint(Paint.FILTER_BITMAP_FLAG);
        GestureDetector gesture;
        ScaleGestureDetector scale;
        Sheet(){
            super(Reader.this);
            gesture=new GestureDetector(Reader.this,new GestureDetector.SimpleOnGestureListener(){
                public boolean onDown(MotionEvent ev){return true;}
                public boolean onDoubleTap(MotionEvent ev){if(z==1&&(ev.getX()<getWidth()*.23||ev.getX()>getWidth()*.77))return true;zoom(z>1?1/z:2);return true;}
                public void onLongPress(MotionEvent ev){layer.begin(ev.getX(),ev.getY());}
                public boolean onSingleTapUp(MotionEvent ev){
                    hitMark=layer.tap(ev.getX(),ev.getY());
                    if(hitMark)return true;
                    if(z==1&&ev.getX()<getWidth()*.23)show(page-1);
                    else if(z==1&&ev.getX()>getWidth()*.77)show(page+1);
                    return true;
                }
                public boolean onSingleTapConfirmed(MotionEvent ev){
                    if(hitMark)return true;
                    if(z!=1||(ev.getX()>=getWidth()*.23&&ev.getX()<=getWidth()*.77)){focus();}
                    return true;
                }
                public boolean onScroll(MotionEvent a,MotionEvent b,float dx,float dy){
                    if(z>1&&!scale.isInProgress()){x-=dx;y-=dy;invalidate();}return true;
                }
                public boolean onFling(MotionEvent a,MotionEvent b,float vx,float vy){
                    if(!pinch&&z==1&&Math.abs(vx)>Math.max(300,Math.abs(vy)))show(page+(vx<0?1:-1));
                    return true;
                }
            });
            scale=new ScaleGestureDetector(Reader.this,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
                public boolean onScale(ScaleGestureDetector d){
                    float old=z;zoom(d.getScaleFactor());float r=z/old;
                    x=x*r+(d.getFocusX()-getWidth()/2f)*(1-r);y=y*r+(d.getFocusY()-getHeight()/2f)*(1-r);
                    return true;
                }
            });scale.setQuickScaleEnabled(false);
        }
        
        void fitWidth(){
            if(img==null||getHeight()==0)return;
            z=1;x=y=0;
            zoom((float)getWidth()*img.getHeight()/img.getWidth()/getHeight());
            y=getHeight()*(z-1)/2;
        }
        void fit(){
            boolean fit=!pref.getBoolean("fit"+id,false);
            pref.edit().putBoolean("fit"+id,fit).apply();
            if(fit)fitWidth();else{z=1;x=y=0;invalidate();}
        }
        void zoom(float r){z=Math.max(1,Math.min(6,z*r));invalidate();ui.removeCallbacks(sharpen);if(z>1.15f&&!sharp)ui.postDelayed(sharpen,120);}
        @Override public boolean onTouchEvent(MotionEvent ev){
            if(layer.touch(ev))return true;
            if(ev.getActionMasked()==0){pinch=false;hitMark=false;}
            if(ev.getPointerCount()>1)pinch=true;
            scale.onTouchEvent(ev);gesture.onTouchEvent(ev);return true;
        }
        float limit(float v,float range){return range<0?0:Math.max(-range,Math.min(range,v));}
        protected void onDraw(Canvas c){
            if(img==null)return;
            float r=z*Math.min((float)getWidth()/img.getWidth(),(float)getHeight()/img.getHeight());
            float w=img.getWidth()*r,h=img.getHeight()*r;
            x=limit(x,(w-getWidth())/2);y=limit(y,(h-getHeight())/2);
            float l=(getWidth()-w)/2+x,t=(getHeight()-h)/2+y;
            dest.set(l,t,l+w,t+h);c.drawBitmap(img,null,dest,paint);
            if(ready&&layer!=null)layer.paint(c,dest);
        }
    }
}
