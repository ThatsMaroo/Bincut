import com.sun.source.tree.*;
import com.sun.source.util.JavacTask;
import com.sun.source.util.SourcePositions;
import com.sun.source.util.Trees;
import javax.tools.*;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Stream;

/** Run with JDK 17+ from the directory containing BinCutUI.java.inc. */
public class ApplyBinCut {
    static final Map<String,Integer> REPLACE = Map.of(
        "buildScreen",0, "showTab",1, "refreshHomeFeed",0, "onRequestPermissionsResult",3,
        "chooseCuts",6, "updateCutChoiceLabel",1);
    static final Set<String> NEW = Set.of("onResume","onPause","onSaveInstanceState","onRestoreInstanceState");
    static final String LAB1_SHA256="20efc9290de568ca54e45ba7bd2cd8b0dd290725ceb6a253104a1df71f20b3fb";
    record Edit(int from,int to,String text) {}
    record Source(CompilationUnitTree unit,ClassTree activity,SourcePositions positions) {
        int begin(Tree t) { return Math.toIntExact(positions.getStartPosition(unit,t)); }
        int end(Tree t) { return Math.toIntExact(positions.getEndPosition(unit,t)); }
    }
    static Source parse(String text) throws Exception {
        JavaCompiler compiler=ToolProvider.getSystemJavaCompiler();
        if(compiler==null)throw new IllegalStateException("JDK 17 이상으로 실행해 주세요.");
        var errors=new DiagnosticCollector<JavaFileObject>();
        var source=new SimpleJavaFileObject(URI.create("string:///MainActivity.java"),JavaFileObject.Kind.SOURCE){
            @Override public CharSequence getCharContent(boolean ignore){return text;}
        };
        try(var files=compiler.getStandardFileManager(errors,Locale.ROOT,StandardCharsets.UTF_8)){
            var task=(JavacTask)compiler.getTask(null,files,errors,List.of("-proc:none"),null,List.of(source));
            CompilationUnitTree unit=task.parse().iterator().next();
            for(var d:errors.getDiagnostics()) if(d.getKind()==Diagnostic.Kind.ERROR)
                throw new IllegalArgumentException(d.toString());
            if(!"com.bincut.app".equals(String.valueOf(unit.getPackageName())))
                throw new IllegalArgumentException("com.bincut.app 원본 프로젝트를 지정해 주세요.");
            for(Tree t:unit.getTypeDecls())
                if(t instanceof ClassTree c && c.getSimpleName().contentEquals("MainActivity"))
                    return new Source(unit,c,Trees.instance(task).getSourcePositions());
            throw new IllegalArgumentException("MainActivity 클래스를 찾지 못했습니다.");
        }
    }
    static Path find(Path path) throws Exception {
        if(Files.isRegularFile(path) && path.getFileName().toString().equals("MainActivity.java")) return path;
        if(!Files.isDirectory(path)) throw new IllegalArgumentException("프로젝트 경로를 확인해 주세요.");
        try(Stream<Path> files=Files.find(path,18,(p,a)->a.isRegularFile() && p.endsWith("MainActivity.java"))) {
            var found=files.filter(p->p.toString().replace('\\','/').endsWith("/com/bincut/app/MainActivity.java"))
              .filter(p->!p.toString().replace('\\','/').contains("/build/")).toList();
            if(found.size()!=1)throw new IllegalArgumentException("MainActivity.java 파일의 경로를 직접 지정해 주세요. 후보 수 "+found.size());
            return found.get(0);
        }
    }
    public static void main(String[] args) throws Exception {
        if(args.length!=1) {
            System.out.println("java ApplyBinCut.java \"D:\\AndroidStudioProjects\\BinCut\"");
            return;
        }
        Path target=find(Path.of(args[0]).toAbsolutePath().normalize());
        String original=Files.readString(target,StandardCharsets.UTF_8);
        boolean bom=original.startsWith("\uFEFF");
        String input=bom?original.substring(1):original;
        String nl=input.contains("\r\n")?"\r\n":"\n";
        String ui=Files.readString(Path.of("BinCutUI.java.inc"),StandardCharsets.UTF_8).replace("\r\n","\n").stripTrailing();
        if(!ui.contains("// BinCut Lab 2.") || !ui.contains("private final class BinCutUI") || !ui.endsWith("// End BinCut UI"))
            throw new IllegalArgumentException("BinCutUI.java.inc 파일의 내용을 확인해 주세요.");
        var edits=new ArrayList<Edit>(); var seen=new HashSet<String>();
        // Only remove an unchanged, previously distributed Lab 1 block.
        int old=input.indexOf("// BinCut UI 2026-12-10.");
        if(old>=0){
            String marker="// End BinCut UI";
            int tail=input.indexOf(marker,old);
            if(tail<0)throw new IllegalArgumentException("이전 UI 코드 끝을 찾을 수 없습니다. 원본을 유지합니다.");
            tail+=marker.length();
            String block=input.substring(old,tail).replace("\r\n","\n").strip();
            String digest=HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
                .digest(block.getBytes(StandardCharsets.UTF_8)));
            if(!digest.equals(LAB1_SHA256))
                throw new IllegalArgumentException("이전 UI에 수정 사항이 있습니다. 덮어쓰지 않았습니다. 수동으로 병합해 주세요.");
            input=input.substring(0,old)+input.substring(tail);
            seen.addAll(Set.of("buildScreen","showTab","refreshHomeFeed","onRequestPermissionsResult"));
        }
        Source src=parse(input);
        var fields=new HashSet<String>();var methods=new HashSet<String>();
        var engineTypes=new TreeSet<>(List.of("AudioAnalysis","Cut","CutReviewChoice"));
        for(Tree t:src.activity.getMembers()) {
            if(t instanceof ClassTree c)engineTypes.remove(c.getSimpleName().toString());
            if(t instanceof ClassTree c && c.getSimpleName().contentEquals("BinCutUI"))
                throw new IllegalArgumentException("이미 UI가 적용되어 있습니다. 원본을 유지합니다.");
            if(t instanceof VariableTree v) fields.add(v.getName().toString());
            if(!(t instanceof MethodTree m))continue;
            String name=m.getName().toString(); methods.add(name);
            if(NEW.contains(name)) throw new IllegalArgumentException(name+"에 기존 처리가 있습니다. 이 메서드는 수동 병합해 주세요.");
            if(REPLACE.getOrDefault(name,-1)==m.getParameters().size()){
                if(!seen.add(name)) throw new IllegalArgumentException("중복된 메서드 "+name);
                edits.add(new Edit(src.begin(t),src.end(t),""));
            }
        }
        if(!engineTypes.isEmpty())throw new IllegalArgumentException("구간 추천에 필요한 클래스가 없습니다. "+engineTypes);
        if(!seen.equals(REPLACE.keySet()))throw new IllegalArgumentException("버전이 다릅니다. 확인된 메서드 "+seen);
        var need=new TreeSet<>(List.of("appRoot","backBar","tabHost","tabHistory","statusView","exportedVideos",
            "exportedSubtitles","localFeedItems","worker","clipLengthSeconds","sourceDurationSeconds","createSubtitles",
            "titleInput","watermarkInput","topicBadgeMode","topicBadgeValue","watermarkPosition","REQUEST_VIDEO_PERMISSION",
            "sourceUri","sourceName","clipCount","prioritizeSound","prioritizeVoice","speechLanguage","targetLanguage"));
        need.removeAll(fields);
        var calls=new TreeSet<>(List.of("updateSystemBack","switchTab","navigateBack","bindThumbnail","queryVideos",
            "openEditorWithVideo","startEditing","requestVideoLibraryPermission","hasVideoLibraryPermission","shareSubtitles",
            "loadSourceInfo","updateSourceCard","thumbnailCacheKey","showTargetLanguagePicker","showDurationPicker",
            "formatDuration","formatClipLength","shareExports","chooseVideo","topicBadgeSummary"));
        calls.removeAll(methods);
        if(!need.isEmpty() || !calls.isEmpty() || fields.contains("studio"))
            throw new IllegalArgumentException("원본 구조를 확인해 주세요. 누락된 필드 "+need+", 누락된 메서드 "+calls);
        StringBuilder imports=new StringBuilder();
        var existing=new HashSet<String>();
        for(var imp:src.unit.getImports())existing.add(imp.getQualifiedIdentifier().toString());
        for(String type:List.of("android.os.Bundle","android.content.SharedPreferences","android.view.Gravity","android.view.View",
            "android.widget.LinearLayout","android.widget.TextView","android.widget.EditText","android.widget.ImageView",
            "android.widget.FrameLayout","android.widget.Button","android.widget.ScrollView")){
            if(!existing.contains(type) && !existing.contains(type.substring(0,type.lastIndexOf('.'))+".*"))
                imports.append(nl).append("import ").append(type).append(';');
        }
        int afterPackage=src.end(src.unit.getPackage());
        edits.add(new Edit(afterPackage,afterPackage,imports.toString()+nl));
        int end=src.end(src.activity)-1;
        if(input.charAt(end)!='}')throw new IllegalStateException("클래스 끝을 찾을 수 없습니다.");
        edits.add(new Edit(end,end,nl+ui.replace("\n",nl)+nl));
        edits.sort(Comparator.comparingInt(Edit::from).reversed());
        StringBuilder output=new StringBuilder(input);
        for(Edit e:edits)output.replace(e.from,e.to,e.text);
        parse(output.toString());
        String stamp=DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS").format(LocalDateTime.now());
        Path backup=target.resolveSibling("MainActivity.java.before-bincut-"+stamp+".bak");
        Path temp=Files.createTempFile(target.getParent(),"bincut-ui-",".tmp");
        try {
            Files.writeString(temp,(bom?"\uFEFF":"")+output,StandardCharsets.UTF_8);
            Files.copy(target,backup);
            try {Files.move(temp,target,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
            catch(AtomicMoveNotSupportedException ex){Files.move(temp,target,StandardCopyOption.REPLACE_EXISTING);}
        } finally { Files.deleteIfExists(temp); }
        System.out.println("수정한 파일  "+target);
        System.out.println("원본 백업    "+backup);
        System.out.println("Android Studio에서 프로젝트를 빌드해 주세요.");
    }
}
