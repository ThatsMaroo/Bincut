using Studio;
using System;
using System.IO;
using System.Collections.Generic;
class Check {
 static void Main(string[] args){
  try{ Console.OutputEncoding=System.Text.Encoding.UTF8;
   var e=new Engine(); e.Report=(s,f)=>{if(s!="")Console.WriteLine(s);};
   var j=new Job{Source=args[0]};var o=new Options{Title="루시아의 꿈|이게 무슨 일이야?",Credit="@thatsmaroo",Badge="GTA VI",Length=10,Count=1,Caption=int.Parse(args[2])};
   var dir=args[1];Directory.CreateDirectory(dir);
   if(args.Length>3)o.Size=int.Parse(args[3]);e.Probe(j);Console.WriteLine(j.W+"x"+j.H+" "+j.Seconds+" "+j.Fps+" "+j.Audio);
   var cuts=e.Analyze(j,o);var c=cuts[0];Console.WriteLine(c.A+" ~ "+c.B);
   if(o.Caption==3){j.Srt=Path.Combine(dir,"test.srt");File.WriteAllText(j.Srt,"1\n"+Engine.Clock(c.A)+" --> "+Engine.Clock(c.B)+"\n테스트 자막입니다");}
   File.WriteAllBytes(Path.Combine(dir,"preview.jpg"),e.Preview(j,o,c,c.A+1));
   o.Rate=60;var result=e.Render(j,o,c,null,dir,1);e.Join(dir,new List<string>{result,result});
   o.Full=true;o.Rate=0;o.Caption=o.Caption==3?0:o.Caption;
   cuts=e.Analyze(j,o);Console.WriteLine("remove "+cuts.Count);
   foreach(var x in cuts)Console.WriteLine("DEL "+x.A+" "+x.B);if(cuts.Count==0)cuts.Add(new Cut{A=2,B=4});
   e.Render(j,o,null,cuts,dir,1);
  }catch(Exception ex){Console.WriteLine(ex);Environment.ExitCode=1;}
 }
}

