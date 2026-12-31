package id.baca.rak;
import java.util.*;
import java.util.zip.*;
import java.io.*;
import java.net.URI;
import org.jsoup.*;
import org.jsoup.nodes.*;
import org.jsoup.parser.Parser;
import org.jsoup.safety.*;

final class Epub implements Closeable {
    private final ZipFile archive;
    final List<String> paths=new ArrayList<>(), labels=new ArrayList<>();
    final Map<String,String> media=new HashMap<>();
    String title="",author="",description="",cover;
    private static String text(Document d,String name){
        for(Element e:d.getAllElements())if(e.tagName().equals(name)||e.tagName().endsWith(":"+name))return e.text();
        return "";
    }
    private static String relative(String base,String link){
        if(link.trim().isEmpty())return "";
        try{
            URI ref=URI.create(link.replace(" ","%20"));
            if(ref.isAbsolute()||ref.getAuthority()!=null)return "";
            String path=new URI(null,null,"/"+base,null).resolve(ref).normalize().getPath();
            if(!path.startsWith("/")||path.contains("/../")||path.contains("\\"))return "";
            return path.substring(1);
        }catch(Exception ignored){return "";}
    }
    private byte[] bytes(String path,int limit) throws IOException{
        ZipEntry entry=archive.getEntry(path);
        if(entry==null||entry.getSize()>limit||entry.isDirectory())throw new IOException("Bagian EPUB tidak tersedia atau terlalu besar");
        try(InputStream in=archive.getInputStream(entry);ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] b=new byte[32768];int n;
            while((n=in.read(b))!=-1){
                if(n+out.size()>limit)throw new IOException("Bagian EPUB terlalu besar");
                out.write(b,0,n);
            }
            return out.toByteArray();
        }
    }
    Document parse(String path,boolean xml)throws IOException{
        return Jsoup.parse(new ByteArrayInputStream(bytes(path,5*1024*1024)),null,"",xml?Parser.xmlParser():Parser.htmlParser());
    }
    Epub(File file)throws IOException{
        archive=new ZipFile(file);
        try{
            if(archive.size()>20000)throw new IOException("Terlalu banyak bagian EPUB");
            Element root=parse("META-INF/container.xml",true).selectFirst("rootfile");
            if(root==null)throw new IOException("Struktur EPUB rusak");
            String opf=root.attr("full-path");
            Document d=parse(opf,true);
            title=text(d,"title");author=text(d,"creator");
            description=Jsoup.parseBodyFragment(text(d,"description")).text();
            if(description.length()>3000)description=description.substring(0,2999)+"…";
            Map<String,String> files=new HashMap<>(),toc=new HashMap<>();
            String nav="",ncx="";
            for(Element e:d.select("manifest item")){
                String path=relative(opf,e.attr("href")),type=e.attr("media-type");
                files.put(e.id(),path);
                if(type.matches("image/(jpeg|png|gif|webp)"))media.put(path,type);
                if(e.attr("properties").contains("cover-image"))cover=path;
                if(Arrays.asList(e.attr("properties").split("\\s+")).contains("nav"))nav=path;
                if(type.contains("ncx"))ncx=path;
            }
            Element meta=d.selectFirst("meta[name=cover]");
            if(cover==null&&meta!=null)cover=files.get(meta.attr("content"));
            try{
                if(!nav.isEmpty())for(Element e:parse(nav,false).select("nav a[href]"))toc.putIfAbsent(relative(nav,e.attr("href")),e.text());
                if(!ncx.isEmpty())for(Element e:parse(ncx,true).select("navPoint > content[src]")){
                    Element label=e.parent().selectFirst("navLabel text");
                    if(label!=null)toc.putIfAbsent(relative(ncx,e.attr("src")),label.text());
                }
            }catch(Exception ignored){}
            for(Element e:d.select("spine itemref")){
                String path=files.get(e.attr("idref"));
                if(path==null||path.isEmpty()||archive.getEntry(path)==null)continue;
                paths.add(path);
                String name=toc.get(path);
                labels.add(name==null||name.isEmpty()?"Bagian "+paths.size():name);
            }
            if(paths.isEmpty()||paths.size()>5000)throw new IOException("Daftar bab tidak valid");
            if(archive.getEntry("META-INF/encryption.xml")!=null){
                Document enc=parse("META-INF/encryption.xml",true);
                for(Element el:enc.getAllElements())if(el.hasAttr("URI")&&paths.contains(relative("",el.attr("URI"))))
                    throw new IOException("EPUB terlindungi");
            }
            Document first=parse(paths.get(0),false);
            if(cover==null){
                Element img=first.selectFirst("img[src],image");
                if(img!=null)cover=relative(paths.get(0),imagePath(img));
            }
        }catch(IOException|RuntimeException e){archive.close();throw e;}
    }
    static String imagePath(Element img){
        for(String attr:new String[]{"src","xlink:href","href"})if(img.hasAttr(attr))return img.attr(attr);
        return "";
    }
    byte[] coverBytes() throws IOException{return cover!=null&&media.containsKey(cover)?bytes(cover,12*1024*1024):null;}
    private Document cleaned(int index)throws IOException{
        String path=paths.get(index);
        Document d=parse(path,false);
        d.select("script,style,iframe,object,embed,form,link,base,video,audio").remove();
        for(Element img:d.select("img,image")){
            String file=relative(path,imagePath(img));
            img.tagName("img").attr("src",file);
        }
        Safelist safe=new Safelist().addTags("p","div","article","section","br","hr","h1","h2","h3","h4","h5","h6","i","em","b","strong","u","s","sub","sup","ol","ul","li","blockquote","pre","code","figure","figcaption","table","thead","tbody","tr","td","th","img","ruby","rt","span","small","cite").addAttributes("img","src","alt");
        Document clean=new Cleaner(safe).clean(d);
        clean.outputSettings().prettyPrint(false);
        for(Element block:clean.select("p,div,li,br,h1,h2,h3,h4,h5,h6,td,th,section,blockquote"))
            block.after(new TextNode(" "));
        return clean;
    }
    String searchable(int index)throws IOException{
        StringBuilder text=new StringBuilder();
        cleaned(index).body().traverse(new org.jsoup.select.NodeVisitor(){
            public void head(Node node,int depth){
                if(node instanceof TextNode)text.append(((TextNode)node).getWholeText());
            }
        });
        return text.toString();
    }
    String chapter(int index)throws IOException{
        Document clean=cleaned(index);
        int budget=12*1024*1024;
        for(Element img:clean.select("img")){
            String src=img.attr("src");img.removeAttr("src");
            try{
                if(!media.containsKey(src))continue;
                byte[] image=bytes(src,budget);
                budget-=image.length;
                img.attr("src","data:"+media.get(src)+";base64,"+Base64.getEncoder().encodeToString(image));
            }catch(IOException ignored){}
        }
        return clean.body().html();
    }
    public void close()throws IOException{archive.close();}
}
