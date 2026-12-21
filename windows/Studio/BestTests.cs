using Studio;
using System;
using System.IO;
using System.Linq;
using System.Collections.Generic;
class BestTests {
 static void Assert(bool test,string what){if(!test)throw new Exception(what); Console.WriteLine("PASS "+what);}
 static int Main(string[] args){
  try{
   Engine.Root=args[0]; string dir=args[1];var e=new Engine();
   var o=new Options{Length=15,Count=10,Focus=4,Quotes=true,Size=540,Rate=30,Quality=0,Encoder=4};
   var j=new Job{Seconds=220};var frames=new byte[220][];
   var motion=new double[220];var volume=new double[220];var talk=new bool[220];var scores=new Dictionary<int,double>();
   for(int i=0;i<220;i++){frames[i]=Enumerable.Repeat((byte)(i/20*19),48).ToArray();motion[i]=20;}
   for(int i=0;i<=200;i+=20)scores[i]=.7;
   for(int i=0;i<20;i++)frames[200+i]=frames[i];
   scores[0]=1;scores[200]=.99;talk[24]=true;
   var cuts=e.Best(j,o,15,scores,frames,volume,motion,talk,new bool[220]);
   Assert(cuts.Count==10&&!cuts.Any(x=>x.A==200),"10 picks, repeat excluded");
   var srt="1\n00:00:01,000 --> 00:00:02,000\n안녕하세요 여러분\n\n2\n00:00:03,000 --> 00:00:05,000\n잠깐 이게 뭐야?\n";
   var used=new HashSet<string>();Assert(Engine.Quote(srt,0,10,used)=="잠깐 이게 뭐야?"&&Engine.Quote(srt,0,10,used)=="안녕하세요 여러분"&&Engine.Quote(srt,12,20,used)==null,"quote order, uniqueness and bounds");
   if(!File.Exists(Path.Combine(dir,"reel.mp4")))return 0;
   j=new Job{Source=Path.Combine(dir,"reel.mp4")};e.Probe(j);
   cuts=e.Analyze(j,o);foreach(var x in cuts)Console.WriteLine(x.A+" "+x.Why+" "+x.Title);
   Assert(cuts.Count<=10&&cuts.Count>0&&!cuts.Zip(cuts.Skip(1),(a,b)=>a.B>b.A).Any(x=>x),"media analysis");
   var c=cuts.FirstOrDefault(x=>!String.IsNullOrEmpty(x.Title))??cuts.First();
   var output=Path.Combine(dir,"render"+DateTime.Now.Ticks);Directory.CreateDirectory(output);
   var file=e.Render(j,o,c,null,output,1);Engine.Catalog(output,j,o,new List<Cut>{c},new List<string>{file});
   var result=new Job{Source=file};e.Probe(result);
   Assert(result.Audio&&result.W==540&&result.H==960&&Math.Abs(result.Seconds-15)<.3,"render with audio");
   return 0;
  }catch(Exception ex){Console.WriteLine(ex);return 1;}
 }
}
