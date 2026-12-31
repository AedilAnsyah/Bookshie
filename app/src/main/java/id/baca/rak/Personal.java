package id.baca.rak;
import android.content.*;
import android.database.Cursor;
import android.graphics.*;
import android.graphics.pdf.PdfRenderer;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import org.json.*;
import java.io.*;
import java.security.MessageDigest;
import java.util.Locale;

final class Personal {
    final Context app;
    final File dir;
    final SharedPreferences library;
    Personal(Context context){
        app=context.getApplicationContext();
        dir=new File(app.getFilesDir(),"personal");
        dir.mkdirs();
        library=app.getSharedPreferences("personal",0);
    }
    File file(String id){return new File(dir,id+".book");}
    JSONObject lookup(String id){
        try{return new JSONObject(library.getString(id,""));}catch(Exception ignored){return null;}
    }
    JSONArray all(){
        JSONArray items=new JSONArray();
        for(String id:library.getAll().keySet()){
            JSONObject item=lookup(id);
            if(item!=null&&file(id).isFile())items.put(item);
        }
        return items;
    }
    String name(Uri uri){
        try(Cursor c=app.getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){
            if(c!=null&&c.moveToFirst()&&c.getString(0)!=null)return c.getString(0);
        }catch(Exception ignored){}
        return "Buku pribadi";
    }
    String clean(String s,String fallback){
        if(s==null||s.trim().isEmpty())return fallback;
        s=s.replaceAll("\\s+"," ").trim();
        return s.substring(0,Math.min(180,s.length()));
    }
    private void thumbnail(File dest,Bitmap image,String id){
        if(image==null)return;
        try(FileOutputStream out=new FileOutputStream(new File(dest,id+".jpg"))){
            Bitmap thumb=Bitmap.createScaledBitmap(image,270,Math.max(1,Math.min(500,270*image.getHeight()/image.getWidth())),true);
            thumb.compress(Bitmap.CompressFormat.JPEG,84,out);
            if(thumb!=image)thumb.recycle();
        }catch(IOException ignored){}finally{image.recycle();}
    }
    String add(Uri uri)throws Exception{
        if(!"content".equals(uri.getScheme()))throw new IOException("Pilih file dari penyimpanan");
        String source=name(uri),title=source.replaceFirst("(?i)\\.(pdf|epub)$","");
        return importStream(app.getContentResolver().openInputStream(uri),title);
    }
    String importStream(InputStream input,String title)throws Exception{
        String author="Penulis belum diisi";
        File tmp=File.createTempFile("import",".part",dir);
        try{
            MessageDigest digest=MessageDigest.getInstance("SHA-256");
            int head=-1;
            try(InputStream in=input;FileOutputStream out=new FileOutputStream(tmp)){
                if(in==null)throw new IOException("Berkas tidak terbaca");
                byte[] buf=new byte[131072];int n;
                while((n=in.read(buf))!=-1){
                    if(head==-1&&n>0)head=buf[0];
                    out.write(buf,0,n);digest.update(buf,0,n);
                }
            }
            StringBuilder key=new StringBuilder();
            for(byte b:digest.digest())key.append(String.format(Locale.ROOT,"%02x",b&255));
            String id=key.substring(0,16);
            if(library.contains(id)&&file(id).exists())return null;
            boolean epub=head=='P';
            String[] meta={title,author,""};
            int count=inspect(tmp,epub,id,dir,meta);
            title=meta[0];author=meta[1];
            JSONObject item=new JSONObject().put("id",id).put("t",clean(title,"Buku pribadi")).put("a",clean(author,"Penulis belum diisi"))
                .put("summary",meta[2]).put("summarySource","epub")
                .put("n",count).put("y",epub?"EPUB":"PDF").put("c",9).put("mine",true).put("added",System.currentTimeMillis());
            JSONObject pending=lookup(id);
            if(pending!=null){
                for(String field:new String[]{"t","a","c","added"})item.put(field,pending.get(field));
                if(pending.has("summary"))item.put("summary",pending.optString("summary"))
                    .put("summarySource",pending.optString("summarySource"));
            }
            if(!tmp.renameTo(file(id)))throw new IOException("Gagal menyimpan salinan");
            if(!library.edit().putString(id,item.toString()).commit())throw new IOException("Penyimpanan penuh");
            return id;
        }finally{tmp.delete();}
    }
    int inspect(File tmp,boolean epub,String id,File dest,String[] meta)throws Exception{
            int count;

            if(epub){
                try(Epub book=new Epub(tmp)){
                    if(meta!=null){meta[0]=clean(book.title,meta[0]);meta[1]=clean(book.author,meta[1]);meta[2]=book.description;}count=book.paths.size();
                    try{
                        byte[] img=book.coverBytes();
                        if(img!=null){
                            BitmapFactory.Options opt=new BitmapFactory.Options();
                            opt.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(img,0,img.length,opt);
                            opt.inJustDecodeBounds=false;opt.inSampleSize=1;
                            while(Math.max(opt.outWidth,opt.outHeight)/opt.inSampleSize>800)opt.inSampleSize*=2;
                            thumbnail(dest,BitmapFactory.decodeByteArray(img,0,img.length,opt),id);
                        }
                    }catch(Exception ignored){}
                }
            }else{
                try(ParcelFileDescriptor fd=ParcelFileDescriptor.open(tmp,ParcelFileDescriptor.MODE_READ_ONLY);
                    PdfRenderer pdf=new PdfRenderer(fd)){
                    count=pdf.getPageCount();
                    try(PdfRenderer.Page page=pdf.openPage(0)){
                        Bitmap image=Bitmap.createBitmap(270,Math.max(1,Math.min(500,270*page.getHeight()/page.getWidth())),Bitmap.Config.ARGB_8888);
                        image.eraseColor(Color.WHITE);
                        page.render(image,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
                        thumbnail(dest,image,id);
                    }
                }
            }
        return count;
    }
    File custom(String id){return new File(dir,id+".custom");}
    void setCover(String id,Uri uri)throws IOException{
        if(!id.matches("[a-f0-9]{16}")||!library.contains(id)||!"content".equals(uri.getScheme()))throw new IOException();
        BitmapFactory.Options options=new BitmapFactory.Options();
        options.inJustDecodeBounds=true;
        try(InputStream in=app.getContentResolver().openInputStream(uri)){BitmapFactory.decodeStream(in,null,options);}
        if(options.outWidth<=0||options.outHeight<=0)throw new IOException();
        options.inJustDecodeBounds=false;
        options.inSampleSize=1;
        while(Math.max(options.outWidth,options.outHeight)/options.inSampleSize>900)options.inSampleSize*=2;
        try(InputStream in=app.getContentResolver().openInputStream(uri)){saveCover(id,BitmapFactory.decodeStream(in,null,options));}
    }
    void saveCover(String id,Bitmap bitmap)throws IOException{
        if(bitmap==null)throw new IOException();
        File tmp=File.createTempFile("cover",".part",dir);
        try{
            Bitmap thumb=Bitmap.createScaledBitmap(bitmap,216,Math.max(1,Math.min(360,216*bitmap.getHeight()/bitmap.getWidth())),true);
            try(FileOutputStream output=new FileOutputStream(tmp)){
                if(!thumb.compress(Bitmap.CompressFormat.JPEG,76,output))throw new IOException();
            }finally{if(thumb!=bitmap)thumb.recycle();}
            if(!tmp.renameTo(custom(id)))throw new IOException();
        }finally{bitmap.recycle();tmp.delete();}
    }
    String cover(String id){
        if(!id.matches("[a-f0-9]{16}"))return "";
        try(FileInputStream in=new FileInputStream(custom(id).exists()?custom(id):new File(dir,id+".jpg"));ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buf=new byte[8192];int n;
            while((n=in.read(buf))!=-1)out.write(buf,0,n);
            return android.util.Base64.encodeToString(out.toByteArray(),android.util.Base64.NO_WRAP);
        }catch(IOException e){return "";}
    }
    void change(String id,String title,String author,int category,String summary){
        JSONObject book=lookup(id);
        if(book==null||category<0||category>9)return;
        try{
            if(summary!=null&&summary.length()<=3000&&!summary.equals(book.optString("summary")))
                book.put("summary",summary).put("summarySource","user");
            book.put("t",clean(title,book.getString("t"))).put("a",clean(author,"Penulis belum diisi")).put("c",category);
            library.edit().putString(id,book.toString()).apply();
        }catch(JSONException ignored){}
    }
    boolean remove(String id){
        if(!id.matches("[a-f0-9]{16}")||!library.contains(id))return false;
        if(file(id).exists()&&!file(id).delete())return false;
        new File(dir,id+".jpg").delete();custom(id).delete();
        library.edit().remove(id).apply();
        SharedPreferences.Editor e=app.getSharedPreferences("rak",0).edit();
        for(String k:new String[]{"last","p","fav","scroll","marks","readms","pace","words","fit","timer","paused","furthest","quotes"})e.remove(k+id);
        e.apply();
        return true;
    }
}
