using System;
using System.IO;
using System.Collections.Generic;
using System.Linq;
using System.Text;
using System.Text.RegularExpressions;
using System.Globalization;

namespace Studio {
 public partial class Engine {
    // Average luminance of 8 x 6 tiles. Keep only one signature per second.
    internal static byte[] Tiles(byte[] frame){
        var v=new byte[48];
        for(int y=0;y<6;y++)for(int x=0;x<8;x++){
           int sum=0;
           for(int r=0;r<9;r++)for(int c=0;c<12;c++)sum+=frame[(9*y+r)*96+x*12+c];
           v[y*8+x]=(byte)(sum/108);
        }
        return v;
    }
    class Moment {
       public int At,Kind;
       public double Score,Penalty;
       public byte[] Print;
       public bool Out;
    }
    static double Distance(byte[] a,byte[] b){
       int sum=0;
       for(int i=0;i<a.Length;i++)sum+=Math.Abs(a[i]-b[i]);
       return (double)sum/a.Length;
    }
    // Compare a run of consecutive frames even if the replay starts at a different offset.
    static bool Replay(byte[][] frames,int a,int b,int len){
       int span=Math.Min(8,Math.Max(4,len/3));
       for(int s=0;s<=len-span;s+=Math.Max(1,span/2)){
          if(frames[a+s]==null)continue;
          for(int t=0;t<=len-span;t++){
             if(frames[b+t]==null || Distance(frames[a+s],frames[b+t])>3)continue;
             int k=1;
             while(k<span && frames[a+s+k]!=null && frames[b+t+k]!=null &&
                 Distance(frames[a+s+k],frames[b+t+k])<=3)k++;
             if(k==span && Distance(frames[a+s],frames[a+s+span-1])>5)return true;
          }
       }
       return false;
    }
    internal List<Cut> Best(Job j,Options o,int len,Dictionary<int,double> scores,
       byte[][] frames,double[] volume,double[] motion,bool[] spoken,bool[] idle){
       var pool=new List<Moment>();
       double vmax=Math.Max(.0001,volume.Max());
       foreach(var pair in scores){
          int start=pair.Key,voice=0,moving=0,still=0,high=0;
          double burst=0,action=0;
          for(int k=start;k<start+len;k++){
             if(spoken[k])voice++;
             if(idle[k])still++;
             if(motion[k]>11)moving++;
             double rise=k==0?0:Math.Max(0,volume[k]-volume[k-1])/vmax;
             double a=Math.Min(1,motion[k]/30)*.45+rise*.35+volume[k]/vmax*.20;
             if(a>action){action=a;high=k-start;}
             burst=Math.Max(burst,rise);
          }
          if(voice==0 && (still>=len*.85 || (moving==0 && action<.055)) && !(volume.Skip(start).Take(len).Max()>.005 && burst>.20))continue;
          int kind=burst>.36?0:voice>=len*.5?1:moving>=len*.45?2:3;
          // Allow a lead-in and a short tail after the reaction.
          double score=pair.Value+.15*burst+.13*action-.28*still/len
             -(high<2||high>=len-2?.09:0);
          if(score<=0)continue;
          byte[] print=new byte[48*5];
          for(int t=0;t<5;t++){
             var sig=frames[start+(2*t+1)*len/10];
             if(sig!=null)Buffer.BlockCopy(sig,0,print,t*48,48);
          }
          pool.Add(new Moment{At=start,Kind=kind,Score=score,Print=print});
       }
       var list=new List<Cut>();
       var counts=new int[4];string[] why={"리액션","대화","액션","장면 변화"};
       double best=pool.Count==0?0:pool.Max(p=>p.Score);
       while(list.Count<o.Count){
          Check();
          var p=pool.Where(x=>!x.Out&&x.Score>=best*.24)
             .OrderByDescending(x=>x.Score/(1+.19*counts[x.Kind]+x.Penalty)).ThenBy(x=>x.At).FirstOrDefault();
          if(p==null)break;
          counts[p.Kind]++;
          list.Add(new Cut{A=p.At,B=Math.Min(j.Seconds,p.At+len),Rank=list.Count+1,Category=why[p.Kind],
              Why="BEST "+(list.Count+1)+" · "+why[p.Kind]});
          foreach(var x in pool.Where(x=>!x.Out)){
             int gap=Math.Abs(p.At-x.At);
             if(gap<len+2){x.Out=true;continue;}
             double diff=Distance(x.Print,p.Print);
             if(diff<4 || ((len<=30 || diff<40) && Replay(frames,p.At,x.At,len))){x.Out=true;continue;}
             x.Penalty+=Math.Max(0,1-diff/24)*.85+Math.Max(0,1-gap/Math.Max(len*3,j.Seconds/(o.Count+1)))*.7;
          }
       }
       if(list.Count==0)throw new IOException("추천할 움직임이나 발화를 찾지 못했습니다. 추천 기준을 ‘소리 + 화면 변화’로 바꿔 보세요.");
       if(o.Quotes && String.IsNullOrWhiteSpace(o.Title))Suggest(j,list,spoken);
       return list;
    }
    internal static string Quote(string text,double start,double end,HashSet<string> used){
       string result=null; double highest=0;
       foreach(Match m in Regex.Matches(text.Replace("\r","").Trim()+"\n\n",@"(?ms)^(\d\d:\d\d:\d\d[,.]\d+)\s*-->\s*(\d\d:\d\d:\d\d[,.]\d+)[^\n]*\n(.*?)\n\n")){
          TimeSpan a,b;
          if(!TimeSpan.TryParse(m.Groups[1].Value.Replace(',','.'),CultureInfo.InvariantCulture,out a)||
             !TimeSpan.TryParse(m.Groups[2].Value.Replace(',','.'),CultureInfo.InvariantCulture,out b)||
             a.TotalSeconds<start || b.TotalSeconds>end+.08)continue;
          string s=Regex.Replace(Regex.Replace(m.Groups[3].Value,@"<[^>]*>|\[[^\]]*\]",""),@"\s+"," ").Trim(' ','-','|');
          if(s.Length<4||s.Length>27||used.Contains(s)||!Regex.IsMatch(s,@"\p{L}")||
             Regex.IsMatch(s,@"시청해 주셔서|구독과 좋아요|자막 제공|^(.)\1+$"))continue;
          double score=2-Math.Abs(s.Length-14)*.06+(Regex.IsMatch(s,"[?!？！]")?2:0)
             +(Regex.IsMatch(s,"뭐|어떻게|진짜|왜|아니|잠깐|설마|대박|미쳤|말이 돼")?1.4:0);
          if(score>highest){highest=score;result=s;}
       }
       if(result!=null)used.Add(result);
       return result;
    }
    void Suggest(Job j,List<Cut> cuts,bool[] spoken){
       var used=new HashSet<string>();string sub=File.Exists(j.Srt)?File.ReadAllText(j.Srt):null;
       foreach(var c in cuts){
          Check();
          if(sub!=null){c.Title=Quote(sub,c.A,c.B,used);continue;}
          if(!j.Audio||!spoken.Skip((int)c.A).Take((int)c.Length).Any(v=>v))continue;
          string dir=Tmp();
          try{
             Report("대사에서 제목 찾기 · "+c.Rank+" / "+cuts.Count,-1);
             double len=Math.Min(c.Length,30);
             Run("-v error -y -ss "+N(c.A)+" -t "+N(len)+" -i "+Q(j.Source)+" -map 0:a:"+j.Mic+" -ar 16000 -ac 1 voice.wav",dir);
             Run("-m "+Q(Path.Combine(Root,"ggml-base.bin"))+" -f voice.wav -l ko -sns -t 6 -osrt -ml 27 -sow -of voice",dir,null,true);
             c.Title=Quote(File.ReadAllText(Path.Combine(dir,"voice.srt")),0,len,used);
          }catch(IOException){c.Why+=" · 제목 확인 필요";}
          finally{Clean(dir);}
       }
    }
    static string CsvCell(string value){return "\""+(value??"").Replace("\"","\"\"")+"\"";}
    public static void Catalog(string dir,Job j,Options o,List<Cut> cuts,List<string> clips){
       var rows=new List<string>{"번호,제목,길이(초),원본 시간,분류,추천순위,파일명"};
       for(int i=0;i<cuts.Count;i++){
          var c=cuts[i];string title=Heading(j,o,c).Replace("|"," ");
          if(String.IsNullOrWhiteSpace(title))title=Path.GetFileNameWithoutExtension(j.Name);
          rows.Add(String.Join(",",new[]{(i+1).ToString("00"),title,N(c.Length),Time(c.A)+" – "+Time(c.B),
             c.Category??"직접 선택",c.Rank.ToString(),Path.GetFileName(clips[i])}.Select(CsvCell)));
       }
       File.WriteAllLines(Path.Combine(dir,"영상목록.csv"),rows,Encoding.UTF8);
    }
 }
}



