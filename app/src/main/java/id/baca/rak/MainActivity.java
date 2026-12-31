package id.baca.rak;
import android.app.*;
import android.os.*;
import android.view.*;
import android.webkit.*;
import android.content.*;
import android.graphics.Color;
import java.io.*;
import java.time.*;
import org.json.*;

class Base extends Activity {
    SharedPreferences pref;
    boolean dark;
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        pref=getSharedPreferences("rak",MODE_PRIVATE);
        dark=pref.getBoolean("dark",false);
    }
    void mount(View child,boolean night){
        android.widget.FrameLayout shell=new android.widget.FrameLayout(this);
        shell.setBackgroundColor(Color.parseColor(night?"#101324":"#fcfbf8"));
        shell.setOnApplyWindowInsetsListener((v,insets)->{
            v.setPadding(insets.getSystemWindowInsetLeft(),insets.getSystemWindowInsetTop(),insets.getSystemWindowInsetRight(),insets.getSystemWindowInsetBottom());
            return insets.consumeSystemWindowInsets();
        });
        shell.addView(child);
        setContentView(shell);
        bars(night);
    }
    void bars(boolean night){
        int bg=Color.parseColor(night?"#101324":"#fcfbf8");
        getWindow().setStatusBarColor(bg);
        getWindow().setNavigationBarColor(bg);
        getWindow().getDecorView().setSystemUiVisibility(night?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        ((View)findViewById(android.R.id.content)).setBackgroundColor(bg);
    }
    int goal(){return pref.getInt("goal",20);}
    long time(LocalDate day){return pref.getLong("ms"+day,0);}
    boolean done(LocalDate day){return pref.getBoolean("won"+day,false);}
}
public class MainActivity extends Base {
    WebView web;
    Personal personal;
    final java.util.concurrent.ExecutorService imports=java.util.concurrent.Executors.newSingleThreadExecutor();
    boolean busy;
    String coverId;
    @Override protected void onSaveInstanceState(Bundle b){
        b.putString("coverId",coverId);super.onSaveInstanceState(b);
    }
    LibraryBackup preview;
    AlertDialog waitBox;
    void transferPicker(int code){
        if(busy)return;
        Intent intent=new Intent(code==43?Intent.ACTION_OPEN_DOCUMENT:Intent.ACTION_CREATE_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE).setType(code==43?"*/*":"application/zip")
            .putExtra(Intent.EXTRA_LOCAL_ONLY,true);
        if(code!=43)intent.putExtra(Intent.EXTRA_TITLE,"Bookshie-"+LocalDate.now()+(code==42?"-lengkap":"-data")+".zip");
        try{startActivityForResult(intent,code);}
        catch(ActivityNotFoundException e){message("Pemilih berkas tidak tersedia.");}
    }
    void message(String text){
        new AlertDialog.Builder(this).setTitle("Data saya").setMessage(text).setPositiveButton("Tutup",null).show();
    }
    void waiting(String title){
        busy=true;
        waitBox=new AlertDialog.Builder(this).setMessage(title).setCancelable(false).show();
    }
    void doneWaiting(){
        busy=false;
        if(waitBox!=null)waitBox.dismiss();
    }
    void failed(){
        runOnUiThread(()->{
            if(isDestroyed())return;
            doneWaiting();message("Proses gagal. Periksa format ZIP Bookshie, izin berkas, dan ruang kosong. Gunakan cadangan asli yang belum diubah.");
        });
    }
    void transfer(int request,android.net.Uri uri){
        if(busy||uri==null||!"content".equals(uri.getScheme()))return;
        waiting(request==43?"Memeriksa isi cadangan…":"Menyimpan cadangan…");
        imports.execute(()->{
            LibraryBackup archive=null;
            try{
                archive=new LibraryBackup(personal);
                if(request==43){
                    archive.preview(getContentResolver().openInputStream(uri));
                    LibraryBackup checked=archive;
                    runOnUiThread(()->confirm(checked));
                }else{
                    try(OutputStream out=getContentResolver().openOutputStream(uri,"wt")){
                        archive.write(out,request==42);
                    }
                    archive.close();
                    runOnUiThread(()->{if(!isDestroyed()){doneWaiting();message("Cadangan tersimpan. Simpan ZIP di tempat aman.");}});
                }
            }catch(Exception|OutOfMemoryError e){if(archive!=null)archive.close();failed();}
        });
    }
    void confirm(LibraryBackup archive){
        if(isDestroyed()||isFinishing()){archive.close();return;}
        preview=archive;
        doneWaiting();
        String text=archive.titles.size()+" buku · "+archive.notes+" penanda\n"+archive.conflicts+
            " buku sudah terdaftar. Data yang ada tetap dipakai.\nUkuran buku baru sekitar "+
            android.text.format.Formatter.formatShortFileSize(this,archive.bytes)+".";
        if(archive.missing>0)text+="\n\nImpor ulang "+archive.missing+" berkas asli yang sama agar bukunya muncul bersama progresnya.";
        new AlertDialog.Builder(this).setTitle("Pulihkan data?").setMessage(text)
            .setNegativeButton("Batal",null).setOnDismissListener(d->{if(preview==archive){archive.close();preview=null;}})
            .setPositiveButton("Gabungkan",(d,w)->{
                preview=null;waiting("Memulihkan data…");
                imports.execute(()->{
                    try(LibraryBackup job=archive){
                        job.merge();
                        runOnUiThread(()->{
                            if(isDestroyed())return;
                            doneWaiting();dark=pref.getBoolean("dark",false);bars(dark);
                            web.evaluateJavascript("artwork.clear();redrawCatalog();refresh();go('home',-1,true)",null);
                            message("Pemulihan selesai."+(job.missing>0?" Impor ulang berkas asli untuk menghubungkan progres.":""));
                        });
                    }catch(Exception e){failed();}
                });
            }).show();
    }

    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==44){
            final String id=coverId;coverId=null;
            if(result!=RESULT_OK||data==null||data.getData()==null||id==null||busy)return;
            waiting("Menyiapkan sampul…");
            imports.execute(()->{
                try{
                    personal.setCover(id,data.getData());
                    runOnUiThread(()->{
                        if(isDestroyed())return;
                        doneWaiting();web.evaluateJavascript("coverDone('"+id+"')",null);
                    });
                }catch(Exception|OutOfMemoryError ex){
                    runOnUiThread(()->{if(!isDestroyed()){doneWaiting();message("Gambar tidak terbaca. Coba pilih gambar lain.");}});
                }
            });
            return;
        }
        if(request>=41&&request<=43){
            if(result==RESULT_OK&&data!=null)transfer(request,data.getData());
            return;
        }
        if(request!=40||result!=RESULT_OK||data==null)return;
        java.util.ArrayList<android.net.Uri> files=new java.util.ArrayList<>();
        if(data.getClipData()!=null){
            for(int i=0;i<data.getClipData().getItemCount();i++){
                android.net.Uri u=data.getClipData().getItemAt(i).getUri();
                if(u!=null)files.add(u);
            }
        }else if(data.getData()!=null)files.add(data.getData());
        if(files.isEmpty())return;
        busy=true;
        imports.execute(()->{
            int added=0,duplicates=0,failed=0;
            StringBuilder errors=new StringBuilder();
            for(int j=0;j<files.size();j++){
                int progress=j+1;
                runOnUiThread(()->{if(!isDestroyed())web.evaluateJavascript("importProgress("+progress+","+files.size()+")",null);});
                android.net.Uri uri=files.get(j);
                try{if(personal.add(uri)!=null)added++;else duplicates++;}
                catch(Exception | OutOfMemoryError ex){
                    failed++;
                    if(failed<=3)errors.append("\n• ").append(personal.name(uri));
                }
            }
            String msg=added+" buku ditambahkan · "+duplicates+" duplikat · "+failed+" gagal";
            runOnUiThread(()->{
                if(isDestroyed())return;
                busy=false;
                web.evaluateJavascript("importDone()",null);
                if(errors.length()>0)new AlertDialog.Builder(this).setTitle("Hasil impor").setMessage(msg+errors+"\nPeriksa format, perlindungan file, dan ruang penyimpanan.").setPositiveButton("Tutup",null).show();
                else android.widget.Toast.makeText(this,msg,android.widget.Toast.LENGTH_LONG).show();
            });
        });
    }
    @Override protected void onCreate(Bundle b){
        super.onCreate(b);
        if(b!=null)coverId=b.getString("coverId");
        personal=new Personal(this);web=new WebView(this);
        try{LibraryBackup.recover(personal);}catch(Exception e){
            android.widget.Toast.makeText(this,"Kosongkan ruang lalu buka lagi untuk memulihkan data.",android.widget.Toast.LENGTH_LONG).show();
            finish();return;
        }
        web.setBackgroundColor(Color.parseColor(dark?"#101324":"#fcfbf8"));
        WebSettings settings=web.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setBlockNetworkLoads(true);
        if(Build.VERSION.SDK_INT>=33)settings.setAlgorithmicDarkeningAllowed(false);
        web.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest req){return true;}
            @Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest req){
                String path=req.getUrl().getPath();
                if("file".equals(req.getUrl().getScheme()) && path!=null && path.startsWith("/android_asset/")){
                    return null;
                }
                return new WebResourceResponse("text/plain","utf-8",null);
            }
        });
        web.addJavascriptInterface(new Bridge(),"Baca");
        mount(web,dark);
        web.loadUrl("file:///android_asset/index.html");
    }
    public class Bridge {
        @JavascriptInterface public boolean organize(String data){
            if(data==null||data.length()>2000000)return false;
            try{
                new JSONObject(data);
                pref.edit().putString("organizer",data).apply();
                return true;
            }catch(JSONException e){return false;}
        }
        @JavascriptInterface public void pickCover(String id){
            if(!id.matches("[a-f0-9]{16}")||personal.lookup(id)==null)return;
            runOnUiThread(()->{
                if(busy)return;
                coverId=id;
                Intent intent=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("image/*").putExtra(Intent.EXTRA_LOCAL_ONLY,true);
                try{startActivityForResult(intent,44);}
                catch(ActivityNotFoundException error){message("Pemilih gambar tidak tersedia.");}
            });
        }
        @JavascriptInterface public void resetCover(String id){
            if(id.matches("[a-f0-9]{16}"))personal.custom(id).delete();
        }
        @JavascriptInterface public void transfer(int code){
            if(code>=41&&code<=43)runOnUiThread(()->transferPicker(code));
        }
        @JavascriptInterface public String backupSize(){
            long size=0;
            for(String id:personal.library.getAll().keySet())size+=personal.file(id).length();
            return android.text.format.Formatter.formatShortFileSize(MainActivity.this,size);
        }
        @JavascriptInterface public void choose(){
            runOnUiThread(()->{
                if(busy)return;
                Intent pick=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("*/*").putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"application/pdf","application/epub+zip","application/octet-stream","application/zip"})
                    .putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true);
                try{startActivityForResult(pick,40);}catch(ActivityNotFoundException ex){
                    android.widget.Toast.makeText(MainActivity.this,"Pemilih berkas tidak tersedia",android.widget.Toast.LENGTH_LONG).show();
                }
            });
        }
        @JavascriptInterface public String personalBooks(){return personal.all().toString();}
        @JavascriptInterface public String cover(String id){return personal.cover(id);}
        @JavascriptInterface public void editBook(String id,String title,String author,int category,String summary){personal.change(id,title,author,category,summary);}
        @JavascriptInterface public boolean deleteBook(String id){return personal.remove(id);}

        @JavascriptInterface public String state(){
            LocalDate now=LocalDate.now();
            JSONObject obj=new JSONObject(pref.getAll());
            for(String key:pref.getAll().keySet())if(key.startsWith("quotes")||key.startsWith("words"))obj.remove(key);
            for(String key:pref.getAll().keySet())if(key.startsWith("marks")){
                try{obj.put(key,new JSONObject(pref.getString(key,"{}")).length());}
                catch(JSONException ignored){obj.remove(key);}
            }
            try{
                obj.put("today",time(now));obj.put("goal",goal());
                int count=0;
                LocalDate day=done(now)?now:now.minusDays(1);
                while(done(day)){count++;day=day.minusDays(1);}
                obj.put("streak",count);
                JSONArray week=new JSONArray();
                for(int i=6;i>=0;i--){
                    LocalDate d=now.minusDays(i);
                    week.put(new JSONArray().put(d.getDayOfWeek().getValue()-1).put(d.getDayOfMonth()).put(done(d)));
                }
                obj.put("week",week);
            }catch(JSONException ignored){}
            return obj.toString();
        }
        @JavascriptInterface public void theme(boolean night){
            pref.edit().putBoolean("dark",night).apply();
            runOnUiThread(()->{
                dark=night;bars(night);
                ((View)web.getParent()).setBackgroundColor(Color.parseColor(night?"#101324":"#fcfbf8"));
            });
        }
        @JavascriptInterface public void favorite(String id,boolean value){
            if(id.matches("[a-f0-9]{16}"))pref.edit().putBoolean("fav"+id,value).apply();
        }
        @JavascriptInterface public void target(int minutes){
            if(minutes<1||minutes>180)return;
            LocalDate day=LocalDate.now();
            SharedPreferences.Editor e=pref.edit().putInt("goal",minutes);
            if(time(day)>=minutes*60000L)e.putBoolean("won"+day,true);
            e.apply();
        }
        @JavascriptInterface public void read(String id,String title){
            if(id.matches("[a-f0-9]{16}"))runOnUiThread(()->startActivity(new Intent(MainActivity.this,Reader.class).putExtra("id",id).putExtra("title",title)));
        }
    }
    private boolean resumed;
    @Override protected void onResume(){
        super.onResume();
        if(resumed)web.evaluateJavascript("window.refresh && refresh()",null);
        resumed=true;
    }
    @Override public void onBackPressed(){web.evaluateJavascript("window.goBack && goBack()",result->{if(!"true".equals(result))moveTaskToBack(true);});}
    @Override protected void onDestroy(){if(preview!=null)preview.close();imports.shutdown();web.destroy();super.onDestroy();}
}
