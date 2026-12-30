package id.baca.rak;

import android.app.AlertDialog;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.util.*;
import java.util.regex.*;

final class QuoteTools {
    final Reader r;
    final String key;
    final String script;
    String query="";
    boolean chapterOnly;
    Runnable returnToResults;
    volatile int generation;
    JSONObject target;
    int targetChapter;
    final String[] colors={"Kuning","Hijau","Biru","Merah muda","Ungu"};
    final int[] palette={0xffffe289,0xff9ce3c2,0xffa8d9ff,0xffffb4cd,0xffcfbfff};

    QuoteTools(Reader reader){
        r=reader;key="quotes"+r.id;
        if(!r.isEpub){script="";return;}
        try(BufferedReader input=new BufferedReader(new InputStreamReader(r.getAssets().open("reader.js"),"UTF-8"))){
            StringBuilder out=new StringBuilder();String line;
            while((line=input.readLine())!=null)out.append(line).append('\n');
            script=out.toString();
        }catch(IOException error){throw new IllegalStateException(error);}
    }
    void toast(String s){Toast.makeText(r,s,Toast.LENGTH_LONG).show();}
    static boolean valid(JSONObject q)throws JSONException{
        if(q.has("rects")){
            JSONArray a=q.getJSONArray("rects");
            if(a.length()==0||a.length()>2000)return false;
            for(int i=0;i<a.length();i++)if(PdfWords.rect(a.getJSONArray(i))==null)return false;
        }
        return q.getInt("chapter")>=0&&q.getInt("chapter")<1000000&&q.getInt("start")>=0
            &&q.getInt("color")>=0&&q.getInt("color")<5&&q.get("text") instanceof String
            &&q.getString("text").length()<=2000&&!q.getString("text").trim().isEmpty()
            &&q.optString("note").length()<=1000&&q.optString("prefix").length()<=30
            &&q.optString("suffix").length()<=30;
    }
    JSONArray all(){
        try{return new JSONArray(r.pref.getString(key,"[]"));}catch(JSONException error){return new JSONArray();}
    }
    void loaded(){
        JSONObject jump=targetChapter==r.page?target:null;
        target=null;
        if(!r.isEpub){draw(jump);return;}
        int token=r.version;
        r.article.evaluateJavascript(script,x->{if(token==r.version&&r.ready&&!r.isDestroyed())draw(jump);});
    }
    void draw(JSONObject jump){
        if(!r.ready||r.isDestroyed())return;
        if(!r.isEpub){r.layer.renderMarks(jump);return;}
        JSONArray list=all(),chapter=new JSONArray();
        for(int i=0;i<list.length();i++){
            JSONObject q=list.optJSONObject(i);
            if(q.optInt("chapter")==r.page)chapter.put(q);
        }
        String payload=JSONObject.quote(chapter.toString()),dest=JSONObject.quote(String.valueOf(jump));
        r.article.evaluateJavascript("window.bookshie && bookshie.draw(JSON.parse("+payload+"),JSON.parse("+dest+"))",ok->{
            if(jump!=null&&!"true".equals(ok))toast("Posisi teks berubah. Kutipan tetap tersimpan.");
        });
    }
    void go(JSONObject q){
        int chapter=q.optInt("chapter");
        if(chapter<0||chapter>=r.total){toast("Lokasi tidak ditemukan.");return;}
        if(chapter==r.page&&r.ready)draw(q);
        else{target=q;targetChapter=chapter;r.show(chapter);}
    }
    void addSelectionAction(ActionMode mode){
        mode.getMenu().add(Menu.NONE,0x5348,0,"Sorot").setOnMenuItemClickListener(item->{
            int token=r.version;
            r.article.evaluateJavascript("window.bookshie && bookshie.selection()",result->{
                if(token!=r.version||r.isDestroyed())return;
                mode.finish();
                try{
                    JSONObject q=new JSONObject(result).put("chapter",r.page).put("color",0);
                    if(!valid(q))throw new JSONException("selection");
                    JSONArray list=all();
                    for(int i=0;i<list.length();i++){
                        JSONObject old=list.getJSONObject(i);
                        if(old.getInt("chapter")==r.page&&old.getInt("start")==q.getInt("start")
                            &&old.getString("text").equals(q.getString("text"))){edit(list,i,old);return;}
                    }
                    edit(list,-1,q);
                }catch(Exception error){toast("Pilih teks sepanjang 1–2.000 karakter untuk disorot.");}
            });
            return true;
        }).setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS);
    }
    void save(JSONArray list){
        r.pref.edit().putString(key,list.toString()).apply();draw(null);
    }
    void edit(JSONArray list,int index,JSONObject q){
        LinearLayout box=new LinearLayout(r);box.setOrientation(LinearLayout.VERTICAL);
        int pad=r.dp(18);box.setPadding(pad,pad,pad,0);
        TextView snippet=r.text(q.optString("text"),15,null);
        snippet.setGravity(Gravity.START);snippet.setMaxLines(5);box.addView(snippet);
        LinearLayout row=r.bar();box.addView(row,-1,r.dp(64));
        int[] chosen={q.optInt("color")};
        for(int i=0;i<5;i++){
            final int c=i;
            TextView tile=r.text("",20,v->{
                chosen[0]=c;
                for(int j=0;j<5;j++){
                    TextView t=(TextView)row.getChildAt(j);t.setSelected(j==c);t.setText(j==c?"✓":"");
                }
            });
            tile.setTextColor(0xff143834);tile.setContentDescription(colors[i]);
            tile.setBackground(r.rounded(palette[i],16));
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,r.dp(44),1);
            lp.setMargins(r.dp(3),0,r.dp(3),0);row.addView(tile,lp);
        }
        row.getChildAt(chosen[0]).performClick();
        EditText note=r.input();note.setHint("Catatan opsional");note.setText(q.optString("note"));
        note.setMaxLines(4);note.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(1000)});
        box.addView(note);
        ScrollView scroll=new ScrollView(r);scroll.addView(box);
        AlertDialog.Builder d=r.alert().setTitle(index<0?"Sorot teks":"Edit kutipan").setView(scroll)
            .setNegativeButton("Batal",null).setPositiveButton("Simpan",(dialog,w)->{
                try{
                    q.put("color",chosen[0]).put("note",note.getText().toString());
                    if(index<0)list.put(q);
                    save(list);toast("Kutipan tersimpan");
                }catch(JSONException e){toast("Tidak dapat menyimpan kutipan.");}
            });
        if(index>=0)d.setNeutralButton("Hapus",(dialog,w)->{
            String previous=list.toString();list.remove(index);save(list);
            r.ui.post(()->r.present(r.alert().setTitle("Kutipan dihapus").setNegativeButton("Tutup",null)
                .setPositiveButton("Urungkan",(x,y)->{r.pref.edit().putString(key,previous).apply();draw(null);})));
        });
        r.present(d);
    }
    void list(){
        JSONArray entries=all();
        String[] lines=new String[entries.length()];
        for(int i=0;i<lines.length;i++){
            JSONObject q=entries.optJSONObject(i);
            String note=q.optString("note"),text=q.optString("text");
            lines[i]=r.unit()+(q.optInt("chapter")+1)+" · "+colors[q.optInt("color")]+"\n"
                +text.substring(0,Math.min(140,text.length()))+(note.isEmpty()?"":"\n✎ "+note);
        }
        AlertDialog.Builder dialog=r.alert().setTitle("Kutipan saya · "+lines.length).setNegativeButton("Tutup",null);
        if(lines.length==0)dialog.setMessage(r.isEpub?"Tekan lama teks di EPUB, pilih Sorot, lalu pilih warna dan simpan.":"Tekan lama kata di PDF, geser hingga akhir kutipan, lalu lepaskan untuk memilih warna. Halaman hasil pindai tanpa teks hanya mendukung penanda.");
        else dialog.setItems(lines,(d,i)->r.ui.post(()->{
            JSONObject q=entries.optJSONObject(i);
            r.present(r.alert().setTitle(r.unit()+(q.optInt("chapter")+1)).setMessage(q.optString("text")+"\n\n"+q.optString("note"))
                .setPositiveButton("Buka",(x,y)->go(q)).setNeutralButton("Edit",(x,y)->r.ui.post(()->edit(entries,i,q)))
                .setNegativeButton("Kembali",(x,y)->r.ui.post(this::list)));
        }));
        r.present(dialog);
    }
    void cancel(){generation++;}
    void search(){
        returnToResults=null;
        EditText field=r.input();field.setSingleLine();field.setHint("Kata atau kalimat");field.setText(query);
        field.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(160)});
        CheckBox only=new CheckBox(field.getContext());only.setText(r.isEpub?"Hanya bab ini":"Hanya halaman ini");only.setChecked(chapterOnly);
        LinearLayout box=new LinearLayout(r);box.setOrientation(LinearLayout.VERTICAL);box.addView(field);box.addView(only);
        r.present(r.alert().setTitle(r.isEpub?"Cari dalam EPUB":"Cari dalam PDF").setView(box).setNegativeButton("Batal",null)
            .setPositiveButton("Cari",(d,w)->{
                query=field.getText().toString().trim();chapterOnly=only.isChecked();
                if(!query.isEmpty())r.ui.post(this::runSearch);
            }));
    }
    static Pattern pattern(String query){
        StringBuilder regex=new StringBuilder();
        for(String word:query.trim().split("\\s+")){
            if(regex.length()>0)regex.append("\\s+");
            regex.append(Pattern.quote(word));
        }
        return Pattern.compile(regex.toString(),Pattern.CASE_INSENSITIVE|Pattern.UNICODE_CASE);
    }
    void runSearch(){
        final int token=++generation,chapter=r.page;
        boolean one=chapterOnly;
        Pattern term=pattern(query);
        AlertDialog progress=r.alert().setTitle("Mencari…").setMessage(query)
            .setNegativeButton("Batal",(d,w)->cancel()).setOnCancelListener(d->cancel()).create();
        r.record();r.dialog=true;
        progress.setOnDismissListener(d->{
            if(generation!=token){r.dialog=false;r.active=r.start=android.os.SystemClock.elapsedRealtime();}
        });
        progress.show();
        File file=new Personal(r).file(r.id);
        new Thread(()->{
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
            ArrayList<JSONObject> results=new ArrayList<>();
            ArrayList<String> lines=new ArrayList<>();
            String error=null;
            int readable=0,skipped=0;
            try(Epub book=r.isEpub?new Epub(file):null;
                com.tom_roush.pdfbox.pdmodel.PDDocument pdf=r.isEpub?null:PdfWords.open(file,r.getCacheDir())){
                int count=r.isEpub?book.paths.size():pdf.getNumberOfPages();
                for(int i=one?chapter:0;i<(one?chapter+1:count)&&lines.size()<100;i++){
                    if(token!=generation)return;
                    if(!one&&i%8==0){
                        String status=r.unit()+(i+1)+" / "+count+"   ·   "+lines.size()+" hasil";
                        r.ui.post(()->{if(token==generation&&progress.isShowing())progress.setMessage(status);});
                    }
                    try{
                        PdfWords words=r.isEpub?null:new PdfWords(pdf,i);
                        String text=r.isEpub?book.searchable(i):words.text;
                        if(!text.trim().isEmpty())readable++;
                        Matcher m=term.matcher(text);
                        while(lines.size()<100&&m.find()){
                            if(token!=generation)return;
                            if(m.end()-m.start()>2000)continue;
                            results.add(r.isEpub?new JSONObject().put("chapter",i).put("start",m.start()).put("text",m.group())
                                :words.quote(i,m.start(),m.end()));
                            lines.add(r.unit()+(i+1)+" · "+text.substring(Math.max(0,m.start()-36),Math.min(text.length(),m.end()+48)).replaceAll("\\s+"," "));
                        }
                    }catch(IOException|RuntimeException pageFailure){skipped++;}
                }
                if(readable==0&&!r.isEpub)error=skipped>0?"Teks PDF tidak dapat dibaca di bagian ini.":"Tidak ada lapisan teks yang terbaca. Gambar atau hasil pindai memerlukan OCR. Gunakan penanda halaman.";
            }catch(SecurityException denied){error="PDF ini membatasi akses teks.";}
            catch(Exception|LinkageError|OutOfMemoryError e){error="Pencarian terhenti. Coba batasi ke bagian yang sedang dibaca.";}
            int misses=skipped;
            String failure=error;
            Runnable showResults=new Runnable(){
              @Override public void run(){
                if(token!=generation||r.isDestroyed()||r.isFinishing())return;
                returnToResults=null;
                AlertDialog.Builder b=r.alert().setTitle((lines.size()==100?"100 hasil pertama":"Hasil pencarian · "+lines.size())+(misses>0?" · "+misses+" dilewati":""))
                    .setNegativeButton("Tutup",null).setNeutralButton("Cari lagi",(d,w)->r.ui.post(QuoteTools.this::search));
                if(failure!=null)b.setMessage(failure);
                else if(lines.isEmpty())b.setMessage("Tidak ada teks yang cocok. Teks di dalam gambar tidak dapat dicari.");
                else b.setItems(lines.toArray(new String[0]),(d,i)->{
                    returnToResults=this;
                    go(results.get(i));
                });
                r.present(b);
              }
            };
            r.ui.post(()->{
                if(token!=generation||r.isDestroyed()||r.isFinishing())return;
                progress.dismiss();
                showResults.run();
            });
        },"Bookshie-search").start();
    }
}
