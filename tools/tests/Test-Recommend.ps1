param([string]$JavaHome = $env:JAVA_HOME)
$ErrorActionPreference = 'Stop'
$root = (Resolve-Path (Join-Path $PSScriptRoot '../..')).Path
if (!$JavaHome) {
    $local = Get-ChildItem (Join-Path $root '.bincut-tools') -Directory -Filter 'jdk-17*' -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($local) { $JavaHome = $local.FullName }
}
$javac = if ($JavaHome) { Join-Path $JavaHome 'bin/javac.exe' } else { 'javac' }
$java = if ($JavaHome) { Join-Path $JavaHome 'bin/java.exe' } else { 'java' }
$ui = [System.IO.File]::ReadAllText((Join-Path $root 'android-ui/BinCutUI.java.inc'))
$start = $ui.IndexOf('        private double sample(')
$end = $ui.IndexOf('        private int d(', $start)
if ($start -lt 0 -or $end -lt 0) { throw 'Recommendation methods were not found.' }
$methods = $ui.Substring($start, $end - $start)
$header = @'
import java.util.*;
public class RecommendationCheck {
    static class AudioAnalysis { List<Double> loudness, voiceActivity; }
    static class Cut { int startSeconds, durationSeconds; double score;
        Cut(int s,int d,double v){startSeconds=s;durationSeconds=d;score=v;} }
    Map<Cut,String> reasons;
    String formatDuration(int s){return Integer.toString(s);}
'@
$tests = @'
    static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    static AudioAnalysis audio(int n){AudioAnalysis a=new AudioAnalysis();
        a.loudness=new ArrayList<>(Collections.nCopies(n,0.0));
        a.voiceActivity=new ArrayList<>(Collections.nCopies(n,0.0));return a;}
    public static void main(String[] args){
        RecommendationCheck r=new RecommendationCheck();
        check(r.recommend(null,0,10,2,true,false).isEmpty(),"empty input");
        List<Cut> uniform=r.recommend(null,40,20,3,false,false);
        check(uniform.size()==2 && uniform.get(0).startSeconds==0 && uniform.get(1).startSeconds==20,"short source");
        AudioAnalysis a=audio(60);
        a.loudness.set(10,1.0);
        for(int i=35;i<45;i++)a.loudness.set(i,0.7);
        List<Cut> cuts=r.recommend(a,60,8,1,true,false);
        check(cuts.get(0).startSeconds>=34 && cuts.get(0).startSeconds<=38,"sustained sound preferred");
        cuts=r.recommend(a,60,8,4,true,true);
        cuts.sort(Comparator.comparingInt(c->c.startSeconds));
        check(cuts.size()==4,"requested count");
        for(int i=0;i<cuts.size();i++){
            Cut c=cuts.get(i);check(c.startSeconds>=0 && c.startSeconds+c.durationSeconds<=60,"bounds");
            if(i>0)check(cuts.get(i-1).startSeconds+8<=c.startSeconds,"overlap");
            check(r.reasons.containsKey(c),"reason");
        }
        for(int i=5;i<15;i++)a.voiceActivity.set(i,0.2);
        cuts=r.recommend(a,60,8,1,true,true);
        check(cuts.get(0).startSeconds<=8,"voice preferred");
        a.voiceActivity.set(0,Double.NaN);a.loudness.set(0,Double.POSITIVE_INFINITY);
        check(r.recommend(a,60,8,2,true,false).size()==2,"invalid samples");
        System.out.println("Recommendation checks passed");
    }
}
'@
$dir = Join-Path ([System.IO.Path]::GetTempPath()) ('bincut-test-' + [guid]::NewGuid().ToString('N'))
[System.IO.Directory]::CreateDirectory($dir) | Out-Null
$source = Join-Path $dir 'RecommendationCheck.java'
[System.IO.File]::WriteAllText($source, $header + "`n" + $methods + "`n" + $tests, [System.Text.UTF8Encoding]::new($false))
& $javac -encoding UTF-8 -d $dir $source
if ($LASTEXITCODE -ne 0) { throw 'Compilation failed.' }
& $java -cp $dir RecommendationCheck
if ($LASTEXITCODE -ne 0) { throw 'Recommendation checks failed.' }
