import java.io.*;
import java.util.*;
import org.jf.dexlib2.*;
import org.jf.dexlib2.iface.*;
import org.jf.dexlib2.immutable.*;
import org.jf.dexlib2.writer.pool.DexPool;
/** Link the Lab UI with the 1.1.0 application classes in classes3.dex. */
public class Merge {
    static final String ACT="Lcom/bincut/app/MainActivity;";
    static final Set<String> replace=Set.of("buildScreen","showTab","refreshHomeFeed","onRequestPermissionsResult",
        "chooseCuts","updateCutChoiceLabel");
    static final Set<String> lifecycle=Set.of("onSaveInstanceState","onRestoreInstanceState","onResume","onPause");
    static String sig(Method m) {return m.getName()+m.getParameterTypes().toString()+m.getReturnType();}
    public static void main(String[] args)throws Exception{
        Opcodes api=Opcodes.forApi(29);
        DexFile src=DexFileFactory.loadDexFile(new File(args[0]),api), ext=DexFileFactory.loadDexFile(new File(args[1]),api);
        Map<String,ClassDef> all=new LinkedHashMap<>();
        for(ClassDef c:src.getClasses()) all.put(c.getType(),c);
        ClassDef main=all.get(ACT);
        Map<String,Method> m=new LinkedHashMap<>();
        Map<String,Field> f=new LinkedHashMap<>();
        for(Method v:main.getMethods()) m.put(sig(v),v);
        for(Field v:main.getFields()) f.put(v.getName(),v);
        for(ClassDef c:ext.getClasses()){
            if(c.getType().startsWith("Lcom/bincut/app/MainActivity$BinCutUI")){
                if(all.putIfAbsent(c.getType(),c)!=null) throw new IllegalStateException(c.getType());
            }else if(c.getType().equals(ACT)){
                for(Field v:c.getFields()){
                    if(v.getName().equals("studio")) f.put(v.getName(),v);
                    else if(!f.containsKey(v.getName())||!f.get(v.getName()).getType().equals(v.getType()))
                        throw new IllegalStateException(v.toString());
                }
                for(Method v:c.getMethods()){
                    String n=v.getName(), key=sig(v);
                    if(n.equals("<init>"))continue;
                    if(replace.contains(n)){
                        if(m.replace(key,v)==null) throw new IllegalStateException(key);
                    }else if(lifecycle.contains(n)||n.startsWith("access$")){
                        if(m.putIfAbsent(key,v)!=null) throw new IllegalStateException(key);
                    }else if(!m.containsKey(key)|| (v.getAccessFlags()&10)!=(m.get(key).getAccessFlags()&10)){
                        throw new IllegalStateException("Unbound engine method "+key);
                    }
                }
            }
        }
        all.put(ACT,new ImmutableClassDef(ACT,main.getAccessFlags(),main.getSuperclass(),main.getInterfaces(),
                main.getSourceFile(),main.getAnnotations(),f.values(),m.values()));
        DexPool.writeTo(args[2],new ImmutableDexFile(api,all.values()));
        System.out.println("Linked "+all.size()+" classes.");
    }
}
