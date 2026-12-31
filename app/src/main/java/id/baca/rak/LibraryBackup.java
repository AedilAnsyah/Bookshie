package id.baca.rak;

import android.content.SharedPreferences;
import org.json.*;
import java.io.*;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.*;
import java.util.zip.*;

/** Portable backup. Only fixed names and content-derived book IDs may reach the filesystem. */
final class LibraryBackup implements AutoCloseable {
    static final int LIMIT=8*1024*1024;
    final Personal books;
    final SharedPreferences state;
    final File stage;
    final Map<String,String> titles=new LinkedHashMap<>();
    final Map<String,Object> values=new HashMap<>();
    final List<File> staged=new ArrayList<>();
    int conflicts,notes,missing;
    long bytes;
    LibraryBackup(Personal books)throws IOException{
        this.books=books;
        state=books.app.getSharedPreferences("rak",0);
        stage=Files.createTempDirectory(books.app.getCacheDir().toPath(),"restore-").toFile();
    }
    static void require(boolean ok)throws IOException{
        if(!ok)throw new IOException("Arsip tidak valid atau ruang tidak cukup");
    }
    static String hex(byte[] hash){
        StringBuilder out=new StringBuilder();
        for(byte b:hash)out.append(String.format(Locale.ROOT,"%02x",b&255));
        return out.toString();
    }
    static String copy(InputStream in,OutputStream out,long limit)throws Exception{
        MessageDigest digest=MessageDigest.getInstance("SHA-256");
        byte[] block=new byte[65536];
        int n;
        while((n=in.read(block))!=-1){
            limit-=n;require(limit>=0);
            digest.update(block,0,n);out.write(block,0,n);
        }
        return hex(digest.digest());
    }
    static byte[] read(ZipFile zip,String name,int limit)throws Exception{
        ZipEntry entry=zip.getEntry(name);
        require(entry!=null&&entry.getSize()<=limit);
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        try(InputStream input=zip.getInputStream(entry)){copy(input,out,limit);}
        return out.toByteArray();
    }
    void write(OutputStream output,boolean full)throws Exception{
        try(ZipOutputStream zip=new ZipOutputStream(new BufferedOutputStream(output))){
            zip.setLevel(0);
            JSONObject files=new JSONObject(),prefs=new JSONObject(),catalog=new JSONObject();
            for(Map.Entry<String,?> entry:state.getAll().entrySet()){
                if(!entry.getKey().matches("(words|timer|paused).*"))prefs.put(entry.getKey(),entry.getValue());
            }
            for(String id:books.library.getAll().keySet()){
                JSONObject item=books.lookup(id);
                require(item!=null&&id.matches("[a-f0-9]{16}"));
                if(books.custom(id).isFile())item.put("customCover",books.cover(id));
                catalog.put(id,item);
                File file=books.file(id);
                if(full&&file.exists()){
                    zip.putNextEntry(new ZipEntry(id+".book"));
                    try(FileInputStream in=new FileInputStream(file)){
                        String hash=copy(in,zip,file.length());
                        require(hash.startsWith(id));files.put(id,hash);
                    }
                    zip.closeEntry();
                }
            }
            byte[] json=new JSONObject().put("bookshie",1).put("catalog",catalog)
                .put("files",files).put("state",prefs).toString().getBytes("UTF-8");
            require(json.length<=LIMIT);
            zip.putNextEntry(new ZipEntry("manifest.json"));zip.write(json);zip.closeEntry();
            zip.putNextEntry(new ZipEntry("manifest.sha256"));
            zip.write(hex(MessageDigest.getInstance("SHA-256").digest(json)).getBytes("UTF-8"));
            zip.closeEntry();
        }
    }
    void preview(InputStream input)throws Exception{
        File source=new File(stage,"source.zip");
        try(InputStream in=input;FileOutputStream out=new FileOutputStream(source)){
            copy(in,out,stage.getUsableSpace()-LIMIT);
        }
        try(ZipFile zip=new ZipFile(source)){
            byte[] raw=read(zip,"manifest.json",LIMIT);
            require(hex(MessageDigest.getInstance("SHA-256").digest(raw)).equals(new String(read(zip,"manifest.sha256",64),"UTF-8")));
            JSONObject data=new JSONObject(new String(raw,"UTF-8"));
            require(data.getInt("bookshie")==1);
            JSONObject catalog=data.getJSONObject("catalog"),files=data.getJSONObject("files"),prefs=data.getJSONObject("state");
            require(zip.size()==files.length()+2&&catalog.length()<=20000);
            for(Iterator<String> it=catalog.keys();it.hasNext();){
                String id=it.next();JSONObject item=catalog.getJSONObject(id);
                require(id.matches("[0-9a-f]{16}")&&id.equals(item.getString("id")));
                require(item.getString("y").matches("PDF|EPUB")&&item.getBoolean("mine"));
                require(item.getInt("n")>0&&item.getInt("c")>=0&&item.getInt("c")<=9);
                require(item.has("t")&&item.has("a")&&item.has("added"));
                JSONObject clean=new JSONObject().put("id",id).put("mine",true).put("t",item.getString("t"))
                    .put("a",item.getString("a")).put("y",item.getString("y")).put("n",item.getInt("n"))
                    .put("summary",item.optString("summary")).put("summarySource",item.optString("summarySource"))
                    .put("c",item.getInt("c")).put("added",item.getLong("added"));
                if(item.has("customCover")&&!books.custom(id).exists()){
                    String encoded=item.getString("customCover");
                    require(encoded.length()<=160000);
                    byte[] jpg=android.util.Base64.decode(encoded,android.util.Base64.DEFAULT);
                    android.graphics.BitmapFactory.Options opt=new android.graphics.BitmapFactory.Options();
                    opt.inJustDecodeBounds=true;
                    android.graphics.BitmapFactory.decodeByteArray(jpg,0,jpg.length,opt);
                    require(opt.outWidth>0&&opt.outWidth<=216&&opt.outHeight>0&&opt.outHeight<=360&&"image/jpeg".equals(opt.outMimeType));
                    File cover=new File(stage,id+".custom");
                    Files.write(cover.toPath(),jpg);
                    staged.add(cover);
                }
                titles.put(id,clean.toString());
                if(books.library.contains(id))conflicts++;
                if(!files.has(id)&&!books.file(id).exists())missing++;
            }
            for(Iterator<String> it=prefs.keys();it.hasNext();){
                String k=it.next();
                Object v=validate(k,prefs);
                if(v!=null)values.put(k,v);
            }
            for(Iterator<String> it=files.keys();it.hasNext();){
                String id=it.next();
                require(titles.containsKey(id));
                ZipEntry entry=zip.getEntry(id+".book");
                require(entry!=null&&entry.getSize()>0&&entry.getSize()<stage.getUsableSpace()-LIMIT);
                File file=new File(stage,id+".book");
                try(InputStream in=zip.getInputStream(entry);FileOutputStream out=new FileOutputStream(file)){
                    String hash=copy(in,out,entry.getSize());
                    require(hash.startsWith(id)&&hash.equals(files.getString(id))&&file.length()==entry.getSize());
                }
                if(!books.file(id).exists()){
                    JSONObject info=catalog.getJSONObject(id);
                    require(books.inspect(file,"EPUB".equals(info.getString("y")),id,stage,null)==info.getInt("n"));
                    staged.add(file);bytes+=file.length();
                    File thumb=new File(stage,id+".jpg");if(thumb.exists())staged.add(thumb);
                }else require(file.delete());
            }
        }finally{source.delete();}
    }
    Object validate(String key,JSONObject data)throws Exception{
        if(key.equals("organizer")){
            String value=data.getString(key);require(value.length()<=2000000);
            return new JSONObject(value).toString();
        }
        if(key.matches("dark|serif|awake|invert|won[0-9]{4}-[0-9]{2}-[0-9]{2}|(fit|fav)[a-f0-9]{16}"))
            return data.getBoolean(key);
        if(key.matches("(last|readms)[a-f0-9]{16}|ms[0-9]{4}-[0-9]{2}-[0-9]{2}")){
            long n=data.getLong(key);require(n>=0);return n;
        }
        if(key.matches("scroll[a-f0-9]{16}")){
            double f=data.getDouble(key);require(f>=0&&f<=1);return (float)f;
        }
        if(key.matches("furthest[a-f0-9]{16}")){
            double f=data.getDouble(key);require(f>=0&&f<=Float.MAX_VALUE);return (float)f;
        }
        if(key.matches("quotes[a-f0-9]{16}")){
            JSONArray quotes=new JSONArray(data.getString(key));
            for(int i=0;i<quotes.length();i++)require(QuoteTools.valid(quotes.getJSONObject(i)));
            notes+=quotes.length();
            return quotes.toString();
        }
        if(key.matches("marks[a-f0-9]{16}")){
            JSONObject marks=new JSONObject(data.getString(key));
            for(Iterator<String> it=marks.keys();it.hasNext();){
                String k=it.next();require(k.matches("[0-9]{1,9}"));
                JSONObject mark=marks.getJSONObject(k);double f=mark.optDouble("offset",0);
                require(f>=0&&f<=1&&mark.optString("note").length()<=1000);notes++;
            }
            return marks.toString();
        }
        if(key.matches("pace[a-f0-9]{16}")){
            String s=data.getString(key);String[] rates=s.split(",",-1);require(rates.length<=9);
            for(String r:rates){double n=Double.parseDouble(r);require(n>0&&n<=900);}
            return s;
        }
        if(key.matches("goal|paper|size|margin|leading|light|p[a-f0-9]{16}")){
            int n=data.getInt(key);
            int min=0,max=100000000;
            switch(key){
                case "goal":min=1;max=180;break;
                case "paper":max=2;break;
                case "size":min=14;max=36;break;
                case "leading":min=12;max=24;break;
                case "margin":min=8;max=48;break;
                case "light":max=100;break;
            }
            require(n>=min&&n<=max);return n;
        }
        return null;
    }
    static void put(SharedPreferences.Editor editor,String key,Object value){
        if(value instanceof Boolean)editor.putBoolean(key,(Boolean)value);
        else if(value instanceof Integer)editor.putInt(key,(Integer)value);
        else if(value instanceof Long)editor.putLong(key,(Long)value);
        else if(value instanceof Float)editor.putFloat(key,(Float)value);
        else editor.putString(key,(String)value);
    }
    // Only add absent keys and files. A write-ahead list lets startup undo an interrupted merge.
    static void recover(Personal books)throws Exception{
        File journal=new File(books.dir,"restore.pending");
        if(!journal.exists())return;
        JSONObject undo=new JSONObject(new String(Files.readAllBytes(journal.toPath()),"UTF-8"));
        SharedPreferences.Editor prefs=books.app.getSharedPreferences("rak",0).edit(),lib=books.library.edit();
        JSONArray keys=undo.getJSONArray("keys"),ids=undo.getJSONArray("ids"),names=undo.getJSONArray("files");
        for(int i=0;i<keys.length();i++)prefs.remove(keys.getString(i));
        for(int i=0;i<ids.length();i++)lib.remove(ids.getString(i));
        require(prefs.commit()&&lib.commit());
        for(int i=0;i<names.length();i++){
            String name=names.getString(i);require(name.matches("[a-f0-9]{16}[.](book|jpg|custom)"));
            Files.deleteIfExists(new File(books.dir,name).toPath());
        }
        require(journal.delete());
    }
    void merge()throws Exception{
        require(books.dir.getUsableSpace()>LIMIT);
        SharedPreferences.Editor prefs=state.edit(),lib=books.library.edit();
        JSONArray keys=new JSONArray(),ids=new JSONArray(),names=new JSONArray();
        for(String k:values.keySet())if(!state.contains(k)){
            keys.put(k);put(prefs,k,values.get(k));
        }
        for(String id:titles.keySet())if(!books.library.contains(id)){
            ids.put(id);lib.putString(id,titles.get(id));
        }
        staged.removeIf(file->new File(books.dir,file.getName()).exists());
        for(File file:staged)names.put(file.getName());
        File undo=new File(stage,"undo"),journal=new File(books.dir,"restore.pending");
        require(!journal.exists());
        try(FileOutputStream out=new FileOutputStream(undo)){
            out.write(new JSONObject().put("keys",keys).put("ids",ids).put("files",names).toString().getBytes("UTF-8"));
            out.getFD().sync();
        }
        require(undo.renameTo(journal));
        try{
            for(File file:staged)require(file.renameTo(new File(books.dir,file.getName())));
            require(prefs.commit()&&lib.commit());
            require(journal.delete());
        }catch(Exception error){recover(books);throw error;}
    }
    public void close(){
        File[] children=stage.listFiles();
        if(children!=null)for(File f:children)f.delete();
        stage.delete();
    }
}
