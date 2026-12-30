package id.baca.rak;

import android.graphics.RectF;
import com.tom_roush.pdfbox.io.MemoryUsageSetting;
import com.tom_roush.pdfbox.pdmodel.PDDocument;
import com.tom_roush.pdfbox.pdmodel.PDPage;
import com.tom_roush.pdfbox.text.PDFTextStripper;
import com.tom_roush.pdfbox.text.TextPosition;
import java.io.*;
import java.util.*;
import org.json.*;

/** One page in reading order. All rectangles are fractions of the displayed crop box. */
final class PdfWords {
    final ArrayList<RectF> boxes=new ArrayList<>();
    String text;
    static PDDocument open(File file,File cache)throws IOException{
        PDDocument doc=PDDocument.load(file,MemoryUsageSetting.setupMixed(12L<<20,256L<<20).setTempDir(cache));
        if(!doc.getCurrentAccessPermission().canExtractContent()){
            doc.close();
            throw new SecurityException("PDF tidak mengizinkan ekstraksi teks.");
        }
        return doc;
    }
    PdfWords(PDDocument doc,int index)throws IOException{
        PDPage page=doc.getPage(index);
        StringBuilder out=new StringBuilder();
        // A fresh stripper owns only this page. Do not traverse the whole document per query hit.
        class Extract extends PDFTextStripper {
            Extract()throws IOException{
                document=doc;output=new StringWriter();setStartPage(0);
                setSortByPosition(true);setShouldSeparateByBeads(false);
            }
            void space(){
                if(out.length()>0&&out.charAt(out.length()-1)!=' '){out.append(' ');boxes.add(null);}
            }
            @Override protected void writeLineSeparator(){space();}
            @Override protected void writeWordSeparator(){space();}
            @Override protected void writeString(String value,List<TextPosition> positions)throws IOException{
                for(TextPosition p:positions){
                    String s=p.getUnicode();
                    if(s==null||s.isEmpty())continue;
                    if(out.length()>120000)throw new IOException("Page too complex");
                    RectF rect=bounds(p);
                    for(int i=0;i<s.length();i++){
                        char c=s.charAt(i);
                        if(Character.isWhitespace(c)||Character.isSpaceChar(c))space();
                        else if(!Character.isISOControl(c)&&c!='\u00ad'){out.append(c);boxes.add(rect);}
                    }
                }
            }
        }
        if(page.hasContents())new Extract().processPage(page);
        text=out.toString().trim();
    }
    static RectF bounds(TextPosition p){
        int dir=(int)p.getDir();
        boolean vertical=dir==90||dir==270;
        float width=vertical?p.getPageHeight():p.getPageWidth();
        float height=vertical?p.getPageWidth():p.getPageHeight();
        float h=p.getHeightDir(),w=p.getWidthDirAdj();
        if(!(width>0&&height>0&&h>0&&w>0))return null;
        float left=p.getXDirAdj()/width,right=left+w/width;
        float top=(p.getYDirAdj()-1.18f*h)/height,bottom=(p.getYDirAdj()+.28f*h)/height;
        // Direction-adjusted coordinates undo the writing direction. Reapply the page rotation.
        int rotation=(p.getRotation()-dir+360)%360;
        RectF b;
        switch(rotation){
            case 90:b=new RectF(1-bottom,left,1-top,right);break;
            case 180:b=new RectF(1-right,1-bottom,1-left,1-top);break;
            case 270:b=new RectF(top,1-right,bottom,1-left);break;
            default:b=new RectF(left,top,right,bottom);
        }
        return b.intersect(0,0,1,1)?b:null;
    }
    int nearest(float x,float y,float width,float height,float radius){
        float best=radius*radius;int found=-1;
        for(int i=0;i<text.length();i++){
            RectF b=boxes.get(i);if(b==null)continue;
            float dx=Math.max(0,Math.max(b.left-x,x-b.right))*width;
            float dy=Math.max(0,Math.max(b.top-y,y-b.bottom))*height;
            float distance=dx*dx+dy*dy;
            if(distance<best){best=distance;found=i;if(best==0)break;}
        }
        return found;
    }
    int[] words(int a,int b){
        int start=Math.min(a,b),end=Math.max(a,b)+1;
        while(start>0&&text.charAt(start-1)!=' ')start--;
        while(end<text.length()&&text.charAt(end)!=' ')end++;
        return new int[]{start,end};
    }
    ArrayList<RectF> lines(int start,int end){
        ArrayList<RectF> result=new ArrayList<>();
        RectF line=null;
        for(int i=start;i<end;i++){
            RectF box=boxes.get(i);if(box==null)continue;
            if(line!=null&&Math.abs(line.centerY()-box.centerY())<.48f*Math.max(box.height(),line.height())
                &&box.left<=line.right+.024f&&box.right>=line.left-.024f)line.union(box);
            else{line=new RectF(box);result.add(line);}
        }
        return result;
    }
    JSONObject quote(int page,int start,int end)throws JSONException{
        JSONArray rects=new JSONArray();
        for(RectF b:lines(start,end))rects.put(new JSONArray().put(b.left).put(b.top).put(b.right).put(b.bottom));
        return new JSONObject().put("chapter",page).put("start",start).put("text",text.substring(start,end))
            .put("color",0).put("rects",rects);
    }
    static RectF rect(JSONArray a){
        if(a==null||a.length()!=4)return null;
        float l=(float)a.optDouble(0),t=(float)a.optDouble(1),r=(float)a.optDouble(2),b=(float)a.optDouble(3);
        return l>=0&&t>=0&&r<=1&&b<=1&&l<r&&t<b?new RectF(l,t,r,b):null;
    }
}
