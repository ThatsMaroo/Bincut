import java.util.*;
import java.io.*;
import java.nio.file.*;
import java.util.zip.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
/** Write the unsigned, separate Lab package using the original 1.1.0 APK. */
public class Repack {
    private static byte[] manifest(byte[] original)throws Exception{
        ByteBuffer r=ByteBuffer.wrap(original).order(ByteOrder.LITTLE_ENDIAN);
        int k=8, count=r.getInt(k+8), styles=r.getInt(k+12), flags=r.getInt(k+16);
        int start=r.getInt(k+20), oldSize=r.getInt(k+4);
        if(styles!=0||(flags&256)!=0)throw new IOException("Unexpected string table.");
        var data=new ByteArrayOutputStream();
        String[] names=new String[count];
        boolean version=false,code=false,renamed=false;
        for(int j=0;j<count;j++){
            int pos=k+start+r.getInt(k+28+j*4);
            int len=r.getShort(pos)&65535;
            String s=new String(original,pos+2,len*2,StandardCharsets.UTF_16LE);
            names[j]=s;
            if(s.equals("BinCut")) s="BinCut Lab";
            else if(s.equals("1.1.0")) { s="1.1.0-lab.2";version=true; }
            else if(s.equals("1.1.0-lab.2")) { s="1.1.0-lab.3";version=true; }
            else if(s.equals("com.bincut.app")) {s="com.bincut.lab";renamed=true;}
            else if(s.equals("com.bincut.lab")) {renamed=true;}
            else if(s.endsWith(".DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION")
                     ||s.endsWith(".androidx-startup")||s.endsWith(".mlkitinitprovider"))
                 s=s.replace("com.bincut.app","com.bincut.lab");
            r.putInt(k+28+j*4,data.size());
            data.write(s.length()&255);data.write(s.length()>>>8);
            data.write(s.getBytes(StandardCharsets.UTF_16LE));data.write(0);data.write(0);
        }
        // Edit typed attributes by element and name, leaving component classes intact.
        for(int at=k+oldSize;at<original.length;){
            int size=r.getInt(at+4);
            if(size<8 || size>original.length-at)throw new IOException("Invalid manifest chunk.");
            if(Short.toUnsignedInt(r.getShort(at))==0x102){
                String tag=names[r.getInt(at+20)];
                int p=at+16+Short.toUnsignedInt(r.getShort(at+24));
                int stride=Short.toUnsignedInt(r.getShort(at+26)),n=Short.toUnsignedInt(r.getShort(at+28));
                if(stride<20 || (long)p+(long)stride*n>at+size)throw new IOException("Invalid attributes.");
                for(int i=0;i<n;i++,p+=stride){
                    String name=names[r.getInt(p+4)];
                    if(tag.equals("manifest") && name.equals("versionCode") && (r.getInt(p+16)==2 || r.getInt(p+16)==3)){
                        r.putInt(p+16,r.getInt(p+16)+1);code=true;
                    }
                    if(tag.equals("application") && name.equals("debuggable"))r.putInt(p+16,0);
                }
            }
            at+=size;
        }
        if(!version || !code || !renamed)throw new IOException("Expected BinCut 1.1.0 or Lab 2.");
        while(data.size()%4!=0)data.write(0);
        int newSize=start+data.size();
        r.putInt(4,original.length+newSize-oldSize); r.putInt(k+4,newSize);
        var out=new ByteArrayOutputStream();out.write(original,0,k+start);
        out.write(data.toByteArray());out.write(original,k+oldSize,original.length-k-oldSize);
        return out.toByteArray();
    }
    public static void main(String[] args)throws Exception{
        try(ZipFile src=new ZipFile(args[0]);var out=new ZipOutputStream(new BufferedOutputStream(Files.newOutputStream(Path.of(args[2]))))){
            Enumeration<? extends ZipEntry> it=src.entries();
            while(it.hasMoreElements()){
                var entry=it.nextElement();String n=entry.getName();
                if(n.matches("META-INF/[^/]+\\.(SF|RSA|DSA|EC|MF)")) continue;
                ZipEntry next=new ZipEntry(n);next.setTime(entry.getTime());
                if(n.equals("AndroidManifest.xml")||n.equals("classes3.dex")){
                    byte[] b=n.equals("classes3.dex")?Files.readAllBytes(Path.of(args[1])):manifest(src.getInputStream(entry).readAllBytes());
                    out.putNextEntry(next);out.write(b);
                }else{
                    if(entry.getMethod()==ZipEntry.STORED){
                        next.setMethod(ZipEntry.STORED);next.setSize(entry.getSize());next.setCrc(entry.getCrc());
                    }
                    out.putNextEntry(next);try(var stream=src.getInputStream(entry)){stream.transferTo(out);}
                }
                out.closeEntry();
            }
        }
    }
}
