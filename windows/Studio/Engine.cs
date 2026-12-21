using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.IO;
using System.Linq;
using System.Text;
using System.Text.RegularExpressions;
using System.Threading;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Globalization;

namespace Studio {
 public class Cut {
    public double A,B;
    public bool Use=true;
    public string Why,Title,Category;
    public int Rank;
    public double Length {get{return B-A;}}
 }
 public class Job {
    public string Source, Srt;
    public int Tracks; public int Mic; public double[] Wave;
    public int W,H;
    public double Seconds,Fps;
    public bool Audio;
    public List<Cut> Shorts=new List<Cut>(), Remove=new List<Cut>();
    public List<Cut> Rows(bool full){return full?Remove:Shorts;}
    public string Name {get{return Path.GetFileName(Source);}}
 }
 public class Options {
    public string Title="", Credit="", Badge="", Logo="", Folder="", Font="맑은 고딕", Color="C1FF55";
    public int Length=30, Count=3, Minimum=5, Size=1080, Rate, Quality=1, Encoder, Caption, Focus, FontSize=54, Align=72, Zoom=135, X=50,Y=50;
    public bool Full, Quiet=true, Idle, Silence, Repeat, Combine=true, Pop=true, Top, AutoTitle, Quotes;
 }
 public class Project {public Options Settings=new Options(); public List<Job> Jobs=new List<Job>();}
 public partial class Engine {
    public static string Root=AppDomain.CurrentDomain.BaseDirectory;
    public static string Q(string v){return "\""+v.Replace("\"","")+"\"";}
    public static string N(double d){return d.ToString("0.###",CultureInfo.InvariantCulture);}
    public static string Time(double s){return TimeSpan.FromSeconds(Math.Max(0,s)).ToString(@"hh\:mm\:ss\.f");}
    public Action<string,double> Report=delegate{};
    public volatile bool Stop;
    public ManualResetEvent Gate=new ManualResetEvent(true);
    volatile Process active;
    public void Cancel(){Stop=true;Gate.Set();try{active.Kill();}catch{}}
    public void Check(){Gate.WaitOne(); if(Stop) throw new OperationCanceledException();}
    public static string Tmp(){var d=Path.Combine(Path.GetTempPath(),"BinCut2-"+Guid.NewGuid().ToString("N")); Directory.CreateDirectory(d);return d;}
    public static void Clean(string d){try{foreach(var f in Directory.GetFiles(d))File.Delete(f);Directory.Delete(d);}catch{}}
    public string Run(string args,string cwd=null,Action<BinaryReader> stream=null,bool voice=false,double seconds=0,bool vad=false){
        Check();
        var si=new ProcessStartInfo(Path.Combine(Root,vad?"whisper-vad-speech-segments.exe":voice?"whisper-cli.exe":"ffmpeg.exe"),voice?args:"-nostdin -hide_banner -nostats "+(seconds>0?"-progress pipe:2 ":"")+args){
            UseShellExecute=false,CreateNoWindow=true,RedirectStandardError=true,RedirectStandardOutput=true,WorkingDirectory=cwd??Root,StandardErrorEncoding=Encoding.UTF8};
        var log=new StringBuilder();
        using(var p=new Process{StartInfo=si}){
            p.ErrorDataReceived+=(s,e)=>{var line=e.Data;if(line==null)return;
              if(seconds>0 && line.StartsWith("out_time_us=")){long us;if(long.TryParse(line.Substring(12),out us))Report("",Math.Min(.999,us/1000000d/seconds));}
              if(log.Length>48000)log.Remove(0,20000);log.AppendLine(line);};
            p.Start();active=p;
            try{if(Stop)throw new OperationCanceledException();p.BeginErrorReadLine();
              using(var r=new BinaryReader(p.StandardOutput.BaseStream)){if(stream!=null)stream(r);else r.BaseStream.CopyTo(Stream.Null);}
              p.WaitForExit();if(Stop)throw new OperationCanceledException();
              if(p.ExitCode!=0)throw new IOException(log.Length==0?"엔진 실행 실패 "+p.ExitCode:log.ToString());return log.ToString();
            }finally{active=null;try{if(!p.HasExited)p.Kill();}catch{}}
        }
    }
    public void Probe(Job j){
        string log=Run("-i "+Q(j.Source)+" -map 0:V:0 -frames:v 1 -an -f null -");
        var t=Regex.Match(log,@"Duration:\s*(\d+:\d+:\d+\.\d+)");
        var v=Regex.Match(log,@"Video:.*?\b(\d{2,5})x(\d{2,5})\b.*");
        if(!v.Success||!t.Success)throw new IOException("영상 길이 또는 크기 확인 실패 · "+j.Name);
        j.Seconds=TimeSpan.Parse(t.Groups[1].Value,CultureInfo.InvariantCulture).TotalSeconds;
        j.W=int.Parse(v.Groups[1].Value);j.H=int.Parse(v.Groups[2].Value);
        if(Regex.IsMatch(log,@"rotation of -?(90|270)\.")){var w=j.W;j.W=j.H;j.H=w;}
        var rate=Regex.Match(v.Value,@"([\d.]+) fps");j.Fps=rate.Success?double.Parse(rate.Groups[1].Value,CultureInfo.InvariantCulture):30;
        j.Tracks=Regex.Matches(log.Split(new[]{"Stream mapping:"},StringSplitOptions.None)[0],@"Stream #0:\d+[^\r\n]*: Audio:").Count;j.Audio=j.Tracks>0;if(j.Mic>=j.Tracks)j.Mic=0;
    }
    List<Cut> Voices(Job j){
        var result=new List<Cut>();var dir=Tmp();
        try{
          for(int t=0;t<j.Seconds;t+=600){
            Report("AI 음성 감지 · 트랙 "+(j.Mic+1),t/j.Seconds);
            Run("-v error -y -ss "+t+" -t 600 -i "+Q(j.Source)+" -map 0:a:"+j.Mic+" -ar 16000 -ac 1 voice.wav",dir);
            string lines="";
            Run("-np -vm "+Q(Path.Combine(Root,"vad.bin"))+" -f voice.wav -vt 0.37 -vp 120 -vsd 300",dir,r=>{using(var rd=new StreamReader(r.BaseStream))lines=rd.ReadToEnd();},true,0,true);
            foreach(Match m in Regex.Matches(lines,@"start = ([0-9.]+), end = ([0-9.]+)")){
                result.Add(new Cut{A=t+double.Parse(m.Groups[1].Value,CultureInfo.InvariantCulture)/100,B=Math.Min(j.Seconds,t+double.Parse(m.Groups[2].Value,CultureInfo.InvariantCulture)/100)});
            }
          }
          return result;
        }finally{Clean(dir);}
    }
    public List<Cut> Analyze(Job j,Options o){
        int n=(int)Math.Ceiling(j.Seconds);
        if(n<1)throw new IOException("영상이 너무 짧습니다.");
        var volume=new double[n];var speech=new double[n];var motion=new double[n];var idle=new bool[n];var repeated=new bool[n];
        if(j.Audio){
          Report("음량과 말소리 대역 분석",0);
          Run("-v error -i "+Q(j.Source)+" -vn -filter_complex \"[0:a:"+j.Mic+"]aresample=8000,aformat=channel_layouts=mono,asplit[a][b];[b]highpass=f=180,lowpass=f=3200[c];[a][c]join=inputs=2:channel_layout=stereo[out]\" -map \"[out]\" -f s16le -",null,r=>{
            for(int i=0;i<n;i++){
              var b=r.ReadBytes(32000);if(b.Length<4)break;double a=0,s=0;
              for(int k=0;k+3<b.Length;k+=4){double x=BitConverter.ToInt16(b,k)/32768d,y=BitConverter.ToInt16(b,k+2)/32768d;a+=x*x;s+=y*y;}
              volume[i]=Math.Sqrt(a*4/b.Length);speech[i]=Math.Sqrt(s*4/b.Length)*Math.Min(1,s/(a+.000001));
              if(i%10==0)Report("",.35*i/n);
            }r.BaseStream.CopyTo(Stream.Null);
          });
        }
        j.Wave=Enumerable.Range(0,Math.Min(n,500)).Select(i=>volume.Skip(i*n/Math.Min(n,500)).Take(Math.Max(1,n/500)).Max()).ToArray();
        var frames=!o.Full&&o.Focus==4?new byte[n][]:null;
        var spoken=new bool[n];
        var voices=j.Audio&&(!o.Full||o.Quiet)?Voices(j):new List<Cut>();
        foreach(var v in voices)for(int s=(int)v.A;s<v.B&&s<n;s++)spoken[s]=true;
        Report("움직임과 장면 전환 분석",.35);
        Run("-v error -i "+Q(j.Source)+" -map 0:V:0 -an -vf fps=2,scale=96:54:flags=area,format=gray -f rawvideo -",null,r=>{
           byte[] prev=null,anchor=null; var hashes=new Dictionary<string,int>();var keys=new Queue<string>();
           for(int f=0;;f++){
             var b=r.ReadBytes(5184);if(b.Length!=5184)break;
             int i=Math.Min(n-1,f/2);if(frames!=null&&f%2==0)frames[i]=Tiles(b);if(prev==null){prev=b;anchor=b;}
             int delta=0,large=0,drift=0;
             for(int k=0;k<b.Length;k++){int d=Math.Abs(b[k]-prev[k]);delta+=d;if(d>12)large++;drift+=Math.Abs(b[k]-anchor[k]);}
             double m=delta/5184d;motion[i]=Math.Max(motion[i],m);
             bool still=m<(o.Idle?6:1.7)&&large<5184*(o.Idle?.10:.025)&&drift<5184*(o.Idle?10:4);
             if(f%2==0)idle[i]=still;else idle[i]&=still;
             if(!still||(o.Idle&&f%16==0))anchor=b;
             if(o.Full&&o.Repeat&&f%2==1){
               var key=new StringBuilder();for(int z=0;z<5184;z+=83)key.Append((char)(b[z]/16+65));
               keys.Enqueue(key.ToString());if(keys.Count>3)keys.Dequeue();
               if(keys.Count==3){string id=String.Join("",keys);int last;if(hashes.TryGetValue(id,out last)&&i-last>=4&&motion[i]>2){for(int k=i-2;k<=i;k++)repeated[k]=true;}else if(!hashes.ContainsKey(id))hashes[id]=i;}
             }
             prev=b;if(f%10==0)Report("",.35+.64*i/n);
           }
        });
        var list=new List<Cut>();
        if(o.Full){
          int start=0;string reason=null;
          for(int i=0;i<=n;i++){
            bool silent=i<n&&j.Audio&&volume[i]<.005&&!spoken[i];
            string why=i==n|| (o.Quiet&&j.Audio&&!silent)?null:(idle[i]?"정지 · 대기":(o.Repeat&&repeated[i]?"반복 장면":(o.Silence&&silent?"무음":null)));
            if(why==null){if(reason!=null&&i-start>=o.Minimum)list.Add(new Cut{A=start+1,B=i-1,Why=reason});reason=null;}
            else if(reason==null){start=i;reason=why;}else if(reason!=why)reason="정지 · 무음 · 반복";
          }
        }else{
          int len=Math.Min(o.Length,n);
          var scores=new Dictionary<int,double>();double vmax=volume.Max()+.00001,smax=speech.Max()+.00001;
          for(int i=0;i<=n-len;i++){
            double scene=0,sound=0,talk=0,peak=0,burst=0;
            for(int k=i;k<i+len;k++){scene+=Math.Min(1,motion[k]/18);sound+=volume[k]/vmax;talk+=voices.Count>0?(spoken[k]?.8:0)+.2*speech[k]/smax:speech[k]/smax;
                if(k>i)burst=Math.Max(burst,(volume[k]-volume[k-1])/vmax*(spoken[k]?1:.45));peak=Math.Max(peak,volume[k]/vmax);}
            scores[i]=(o.Focus==3?len*(burst*.62+peak*.18)+talk*.2:o.Focus==1?talk*.85+scene*.15:o.Focus==2?scene*.85+sound*.15:sound*.36+scene*.34+talk*.30)/len+peak*.1-(volume[i]+volume[i+len-1])*.06/vmax-((i>0&&spoken[i]&&spoken[i-1])?.11:0)-((i+len<n&&spoken[i+len-1]&&spoken[i+len])?.16:0);
          }
          if(o.Focus==4)return Best(j,o,len,scores,frames,volume,motion,spoken,idle).OrderBy(c=>c.A).ToList();
          foreach(int i in scores.Keys.OrderByDescending(k=>scores[k])){
            if(list.Count>=o.Count)break;
            double end=Math.Min(j.Seconds,i+len);
            if(list.Any(c=>c.A<end&&c.B>i))continue;
            list.Add(new Cut{A=i,B=end,Why=new[]{"종합","음성","움직임","리액션"}[o.Focus]+" "+(list.Count+1)});
          }
        }
        return list.OrderBy(c=>c.A).ToList();
    }


    public static string BadgeFor(Job j,Options o){
        if(o.Badge=="-")return "";
        if(o.Badge.Trim().Length>0)return o.Badge;
        string name=j.Name.ToLowerInvariant();
        if(name.Contains("gta"))return name.Contains("6")||name.Contains("vi")?"GTA VI":"GTA";
        if(name.Contains("일본")||name.Contains("도쿄")||name.Contains("오사카"))return "JAPAN";
        if(name.Contains("프랑스")||name.Contains("파리"))return "FRANCE";
        if(name.Contains("이탈리아")||name.Contains("로마"))return "ITALY";
        if(name.Contains("독일")||name.Contains("베를린"))return "GERMANY";
        if(name.Contains("마인크래프트"))return "MINECRAFT";
        return "";
    }
    static void Text(Graphics g,string msg,int y,float size,int width,Color color,string font){
        if(String.IsNullOrWhiteSpace(msg))return;
        using(var f=new Font(font,size,FontStyle.Bold,GraphicsUnit.Pixel))
        using(var p=new GraphicsPath())
        using(var b=new SolidBrush(color))
        using(var pen=new Pen(Color.FromArgb(230,6,8,10),7){LineJoin=LineJoin.Round}){
            p.AddString(msg,f.FontFamily,(int)FontStyle.Bold,size,new Point(0,0),StringFormat.GenericTypographic);
            var a=p.GetBounds();float scale=Math.Min(1,width/Math.Max(1,a.Width));
            using(var m=new Matrix(scale,0,0,scale,540-scale*(a.X+a.Width/2),y-scale*(a.Y+a.Height/2)))p.Transform(m);
            g.DrawPath(pen,p);g.FillPath(b,p);
        }
    }
    static void Plate(Graphics g,int x,int y,int w,int h){
        using(var p=new GraphicsPath())using(var b=new SolidBrush(Color.FromArgb(192,9,11,14))){
            p.AddArc(x,y,36,36,180,90);p.AddArc(x+w-36,y,36,36,270,90);p.AddArc(x+w-36,y+h-36,36,36,0,90);p.AddArc(x,y+h-36,36,36,90,90);p.CloseFigure();g.FillPath(b,p);
        }
    }
    static void Overlay(Job j,Options o,string title,string dir){
      using(var bmp=new Bitmap(1080,1920))using(var g=Graphics.FromImage(bmp)){
        g.SmoothingMode=SmoothingMode.AntiAlias;g.InterpolationMode=InterpolationMode.HighQualityBicubic;
        var accent=ColorTranslator.FromHtml("#"+o.Color);string badge=BadgeFor(j,o);
        if(!String.IsNullOrEmpty(o.Logo)){
          using(var logo=Image.FromFile(o.Logo)){double sc=Math.Min(540d/logo.Width,144d/logo.Height);int w=(int)(sc*logo.Width);g.DrawImage(logo,540-w/2,54,w,(int)(logo.Height*sc));}
        }else if(badge!=""){
          Plate(g,308,90,464,86);
          if(new[]{"JAPAN","FRANCE","ITALY","GERMANY"}.Contains(badge)){
            g.FillRectangle(Brushes.White,334,110,69,45);
            if(badge=="JAPAN")g.FillEllipse(Brushes.Crimson,355,119,27,27);
            else if(badge=="GERMANY"){g.FillRectangle(Brushes.Black,334,110,69,15);g.FillRectangle(Brushes.Red,334,125,69,15);g.FillRectangle(Brushes.Gold,334,140,69,15);}
            else {g.FillRectangle(badge=="FRANCE"?Brushes.Blue:Brushes.Green,334,110,23,45);g.FillRectangle(Brushes.Red,380,110,23,45);}
          }
          Text(g,badge,132,42,260,accent,o.Font);
        }
        if(title.Length>0){
          int k=title.IndexOf('|');
          if(k<0&&title.Length>15){k=title.Length/2;int space=title.LastIndexOf(' ',k);if(space>=k-4&&space>0)k=space;}
          if(k>0){Text(g,title.Substring(0,k).Trim(),257,81,995,Color.White,o.Font);Text(g,title.Substring(k).TrimStart('|',' '),362,90,995,accent,o.Font);}
          else Text(g,title,286,88,998,accent,o.Font);
        }
        if(o.Credit.Length>0){int y=o.Top?450:1616;Plate(g,280,y-38,520,76);Text(g,o.Credit,y,35,480,Color.White,o.Font);}
        using(var logo=Image.FromFile(Path.Combine(Root,"bincut_icon.png")))using(var a=new System.Drawing.Imaging.ImageAttributes()){
            var mat=new System.Drawing.Imaging.ColorMatrix();mat.Matrix33=.13f;a.SetColorMatrix(mat);
            g.DrawImage(logo,new Rectangle(472,1680,136,136),0,0,logo.Width,logo.Height,GraphicsUnit.Pixel,a);
        }
        bmp.Save(Path.Combine(dir,"style.png"),System.Drawing.Imaging.ImageFormat.Png);
      }
    }
    static string Layout(Job j,Options o,int w){
      int h=w*16/9; double ratio=Math.Min((double)w/j.W,(double)h/j.H)*o.Zoom/100;
      int fw=Math.Max(2,(int)(ratio*j.W/2)*2),fh=Math.Max(2,(int)(ratio*j.H/2)*2);
      int cw=Math.Min(w,fw),ch=Math.Min(h,fh);
      string fg="scale="+fw+":"+fh+",crop="+cw+":"+ch+":"+(fw-cw)*o.X/100+":"+(fh-ch)*o.Y/100+",setsar=1";
      string a="[0:V:0]setsar=1";
      if(cw==w&&ch==h)a+=","+fg+"[base];";
      else a+=",split[bg][fg];[bg]scale="+w/4+":"+h/4+":force_original_aspect_ratio=increase,crop="+w/4+":"+h/4+",gblur=sigma=10,eq=brightness=-0.16,scale="+w+":"+h+",setsar=1[back];[fg]"+fg+"[front];[back][front]overlay=(W-w)/2:(H-h)/2[base];";
      return a+"[1:v]scale="+w+":"+h+",format=rgba[style];[base][style]overlay=0:0,setsar=1";
    }
    public static string Heading(Job j,Options o,Cut c){
       if(c!=null&&!String.IsNullOrWhiteSpace(c.Title))return c.Title;
       return o.Title.Length==0?Path.GetFileNameWithoutExtension(j.Name):o.Title=="-"?"":o.Title;
    }
    public byte[] Preview(Job j,Options o,Cut c,double at){
        var dir=Tmp();
        try{
          string args="-v error -ss "+N(Math.Min(at,Math.Max(0,j.Seconds-.15)))+" -i "+Q(j.Source);
          if(o.Full)args+=" -vf scale=900:-2";
          else {Overlay(j,o,Heading(j,o,c),dir);args+=" -i style.png -filter_complex "+Q(Layout(j,o,540));}
          Run(args+" -an -frames:v 1 -y frame.jpg",dir);return File.ReadAllBytes(Path.Combine(dir,"frame.jpg"));
        }finally{Clean(dir);}
    }
    string selected;
    string Codec(Options o,int w,int h,double fps){
        string[] names={"","h264_nvenc","h264_qsv","h264_amf","libx264"};
        if(o.Encoder!=0)selected=names[o.Encoder];
        if(selected==null){
          for(int k=1;k<=4;k++)try{
             Run("-v error -f lavfi -i color=s=640x480 -frames:v 2 -c:v "+names[k]+" -f null -");selected=names[k];break;
          }catch(IOException){}
        }
        int crf=new[]{23,19,16}[o.Quality];
        int rate=(int)Math.Min(180,Math.Max(4,w*(double)h/2073600*Math.Max(1,fps/30)*new[]{8,15,24}[o.Quality]));
        string param=selected=="libx264"?" -preset veryfast -crf "+crf:selected=="h264_nvenc"?" -preset p4 -rc vbr -cq "+crf+" -b:v "+rate+"M":" -b:v "+rate+"M";
        return " -c:v "+selected+param+" -pix_fmt yuv420p "+(o.Rate==0?"-fps_mode vfr":"-r "+o.Rate)+" -c:a aac -b:a 192k -movflags +faststart ";
    }
    public static string Clock(double t){return TimeSpan.FromSeconds(t).ToString(@"hh\:mm\:ss\,fff");}
    static string AssTime(double t){return TimeSpan.FromSeconds(t).ToString(@"h\:mm\:ss\.ff");}
    static string CaptionFile(string input,string dir,double offset,double length,Options o,int w,int h){
        var ass=new StringBuilder("[Script Info]\nScriptType: v4.00+\nPlayResX: "+w+"\nPlayResY: "+h+"\n[V4+ Styles]\nFormat: Name, Fontname, Fontsize, PrimaryColour, SecondaryColour, OutlineColour, BackColour, Bold, Italic, Underline, StrikeOut, ScaleX, ScaleY, Spacing, Angle, BorderStyle, Outline, Shadow, Alignment, MarginL, MarginR, MarginV, Encoding\n");
        string color=o.Color.Substring(4)+o.Color.Substring(2,2)+o.Color.Substring(0,2);
        ass.AppendLine("Style: Main,"+o.Font.Replace(","," ")+","+Math.Max(14,o.FontSize*h/1920)+",&H00"+color+",&H00FFFFFF,&H00000000,&H80000000,-1,0,0,0,100,100,0,0,1,"+Math.Max(1,h/420)+",1,5,30,30,0,1\n[Events]\nFormat: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text");
        var srt=new StringBuilder();int index=0;string first="";
        foreach(Match m in Regex.Matches(File.ReadAllText(input).Replace("\r","").Trim()+ "\n\n",@"(?ms)^(\d\d:\d\d:\d\d[,.]\d+)\s*-->\s*(\d\d:\d\d:\d\d[,.]\d+)[^\n]*\n(.*?)\n\n")){
           double a=Math.Max(0,TimeSpan.Parse(m.Groups[1].Value.Replace(',','.'),CultureInfo.InvariantCulture).TotalSeconds-offset);
           double b=Math.Min(length,TimeSpan.Parse(m.Groups[2].Value.Replace(',','.'),CultureInfo.InvariantCulture).TotalSeconds-offset);
           if(a>=b)continue;
           string msg=m.Groups[3].Value.Trim().Replace("\n"," ").Replace("{","").Replace("}","").Replace("\\","");
           if(msg=="")continue;
           if(o.Caption!=3)b=Math.Min(b,a+Math.Max(1.8,Math.Min(7,msg.Length*.24+.8)));
           if(first=="")first=msg.Substring(0,Math.Min(27,msg.Length));
           srt.AppendLine((++index)+"\n"+Clock(a)+" --> "+Clock(b)+"\n"+msg+"\n");
           string anim=o.Pop?@"\fscx86\fscy86\t(0,130,\fscx100\fscy100)\fad(65,80)":"";
           ass.AppendLine("Dialogue: 0,"+AssTime(a)+","+AssTime(b)+@",Main,,0,0,0,,{\pos("+w/2+","+h*o.Align/100+")"+anim+"}"+msg);
        }
        File.WriteAllText(Path.Combine(dir,"burn.ass"),ass.ToString(),Encoding.UTF8);
        File.WriteAllText(Path.Combine(dir,"final.srt"),srt.ToString(),Encoding.UTF8);
        return first;
    }
    public string Render(Job j,Options o,Cut c,List<Cut> remove,string output,int index){
        string dir=Tmp(), name=o.Full?"LongForm":"Short_"+index.ToString("00");
        string dest=Path.Combine(output,name+".mp4"),tmp=Path.Combine(output,name+".partial.mp4");
        double start=o.Full?0:c.A,length=o.Full?j.Seconds-remove.Sum(x=>x.Length):c.Length;
        int w=o.Full?j.W:o.Size,h=o.Full?j.H:w*16/9;
        try{
          if(length<.1)throw new IOException("남은 영상이 없습니다.");
          string source="-v error -y -ss "+N(start)+" -t "+N(o.Full?j.Seconds:length)+" -i "+Q(j.Source);
          string video="",audio="",caption="",first="";
          if(o.Full){
             var playlist=new StringBuilder("ffconcat version 1.0\n");
             double from=0;
             foreach(var x in remove.OrderBy(k=>k.A).Concat(new[]{new Cut{A=j.Seconds,B=j.Seconds}})){
                if(x.A>from)playlist.AppendLine("file '"+Path.GetFullPath(j.Source).Replace('\\','/').Replace("'","'\\''")+"'\ninpoint "+N(from)+"\noutpoint "+N(x.A));
                from=x.B;
             }
             File.WriteAllText(Path.Combine(dir,"keep.ffconcat"),playlist.ToString(),new UTF8Encoding(false));
             source="-v error -y -copyts -segment_time_metadata 1 -safe 0 -f concat -i keep.ffconcat";
             video="[0:V:0]select=concatdec_select,pad=ceil(iw/2)*2:ceil(ih/2)*2";
             if(j.Audio)audio="[0:a:0]aselect=concatdec_select,aresample=48000:async=1:first_pts=0[a]";
          }
          if(o.Caption!=0){
             Report("자막 준비 · "+name,0);
             string path=j.Srt;
             if(o.Caption==3){
                if(!File.Exists(path))throw new IOException("먼저 SRT 파일을 선택하세요.");
                if(o.Full&&remove.Count>0)throw new IOException("외부 SRT는 컷 정리 후 완성본을 불러와 적용하세요.");
             }else{
                if(!j.Audio)throw new IOException("오디오가 없습니다. 자막을 끄거나 SRT를 선택하세요.");
                if(audio!="")File.WriteAllText(Path.Combine(dir,"audio.txt"),audio.Replace("[0:a:0]","[0:a:"+j.Mic+"]"),Encoding.ASCII);
                Run(source+(audio==""?" -map 0:a:"+j.Mic:" -/filter_complex audio.txt -map [a]")+" -vn -ar 16000 -ac 1 -c:a pcm_s16le voice.wav",dir);
                Report("Whisper · "+name,-1);
                Run("-m "+Q(Path.Combine(Root,"ggml-base.bin"))+" -f voice.wav -l "+(o.Caption==1?"ko":"auto -tr")+" --vad -vm "+Q(Path.Combine(Root,"vad.bin"))+" -vt 0.37 -vp 150 -sns -t 6 -osrt -ml 32 -sow -of voice",dir,null,true);
                path=Path.Combine(dir,"voice.srt");
             }
             first=CaptionFile(path,dir,o.Caption==3?start:0,length,o,w,h);
             if(first!="")caption=",ass=burn.ass";else File.WriteAllText(Path.Combine(output,name+"_자막안내.txt"),"해당 시간대에 사용 가능한 자막이 없습니다. 음성 트랙 또는 SRT 시간을 확인하세요.");
          }
          if(!o.Full){
            Overlay(j,o,o.AutoTitle&&first!=""&&String.IsNullOrWhiteSpace(c.Title)?first:Heading(j,o,c),dir);
            source+=" -i style.png";video=Layout(j,o,w);
          }
          File.WriteAllText(Path.Combine(dir,"edit.txt"),video+caption+"[v]"+(audio==""?"":";"+audio),Encoding.ASCII);
          string args=source+" -/filter_complex edit.txt -map [v] "+(audio!=""?"-map [a]":"-map 0:a:0?")+" -t "+N(length);
          for(int attempt=0;;attempt++){
             string enc=Codec(o,w,h,o.Rate==0?j.Fps:o.Rate);
             Report(name+" · "+selected,0);
             try{Run(args+enc+Q(tmp),dir,null,false,length);break;}
             catch(IOException){if(attempt>0||o.Encoder!=0||selected=="libx264")throw;selected="libx264";}
          }
          Check();File.Move(tmp,dest);
          if(first!="")File.Copy(Path.Combine(dir,"final.srt"),Path.ChangeExtension(dest,".srt"));
          return dest;
        }finally{Clean(dir);if(File.Exists(tmp))File.Delete(tmp);}
    }
    public void Join(string dir,List<string> clips){
        if(clips.Count<2)return;
        File.WriteAllLines(Path.Combine(dir,"clips.txt"),clips.Select(x=>"file '"+Path.GetFileName(x)+"'"),Encoding.ASCII);
        Report("모음 영상 저장",0);
        try{Run("-v error -f concat -safe 0 -i clips.txt -c copy -movflags +faststart Mix.partial.mp4",dir);File.Move(Path.Combine(dir,"Mix.partial.mp4"),Path.Combine(dir,"Mix.mp4"));}
        finally{File.Delete(Path.Combine(dir,"Mix.partial.mp4"));File.Delete(Path.Combine(dir,"clips.txt"));}
    }
 }
}

