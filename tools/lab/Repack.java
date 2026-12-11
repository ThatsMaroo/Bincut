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
        for(int j=0;j<count;j++){
            int pos=k+start+r.getInt(k+28+j*4);
            int len=r.getShort(pos)&65535;
            String s=new String(original,pos+2,len*2,StandardCharsets.UTF_16LE);
            if(s.equals("BinCut")) s="BinCut Lab";
            else if(s.equals("com.bincut.app")||s.endsWith(".DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION")
                     ||s.endsWith(".androidx-startup")||s.endsWith(".mlkitinitprovider"))
                 s=s.replace("com.bincut.app","com.bincut.lab");
            r.putInt(k+28+j*4,data.size());
            data.write(s.length()&255);data.write(s.length()>>>8);
            data.write(s.getBytes(StandardCharsets.UTF_16LE));data.write(0);data.write(0);
        }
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
