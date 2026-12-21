using System;
using System.IO;
using System.Threading;
using System.Net;
using System.Net.Http;
using System.Threading.Tasks;
using System.Linq;
using System.Text;
using System.Collections.Generic;
using Studio;
class Fake : HttpMessageHandler {
 public CancellationTokenSource Stop=new CancellationTokenSource();public int Put,Post,Tokens;public bool Interrupt,Refresh,Expire,Recover;public string Body,LastRange;
 protected override async Task<HttpResponseMessage> SendAsync(HttpRequestMessage r,CancellationToken t){
   string path=r.RequestUri.AbsolutePath;
   if(path=="/token"){Tokens++;return Reply(200,"{\"access_token\":\"access\",\"expires_in\":3600}");}
   if(r.Headers.Authorization.Parameter!="access")throw new Exception("missing bearer");
   if(path.EndsWith("channels"))return Reply(200,"{\"items\":[{\"id\":\"channel\",\"snippet\":{\"title\":\"test channel\"}}]}");
   if(r.Method==HttpMethod.Get)return Reply(200,"{\"items\":[{\"id\":\"abcdefghijk\",\"statistics\":{\"viewCount\":\"42\",\"likeCount\":\"3\"},\"status\":{\"privacyStatus\":\"public\"}}]}");
   if(r.Method==HttpMethod.Post){
      Post++;Body=await r.Content.ReadAsStringAsync();var res=Reply(200,"{}");res.Headers.Location=new Uri("https://www.googleapis.com/upload/test");return res;
   }
   Put++;LastRange=r.Content.Headers.ContentRange.ToString();
   if(Expire)return Reply(404,"");
   if(Refresh){Refresh=false;return Reply(401,"");}
   if(Interrupt){Interrupt=false;Stop.Cancel();throw new OperationCanceledException();}
   if(Recover){Recover=false;return Reply(503,"");}
   if(LastRange.StartsWith("bytes */")||r.Content.Headers.ContentRange.To.Value+1<r.Content.Headers.ContentRange.Length){
      var res=Reply(308,"");res.Headers.TryAddWithoutValidation("Range","bytes=0-8388607");return res;
   }
   return Reply(201,"{\"id\":\"abcdefghijk\",\"status\":{\"privacyStatus\":\"private\",\"publishAt\":\"2035-01-01T03:00:00Z\"}}");
 }
 HttpResponseMessage Reply(int status,string s){return new HttpResponseMessage((HttpStatusCode)status){Content=new StringContent(s)};}
}
class Tests{
 static void Assert(bool b,string label){if(!b)throw new Exception(label);Console.WriteLine("PASS "+label);}
 static void Main(string[] args){try{Test(args).GetAwaiter().GetResult();}catch(Exception ex){Console.WriteLine(ex.GetType().Name+" "+ex.HResult+" "+ex.Message+" "+ex.StackTrace);Environment.ExitCode=1;}}
 static async Task Test(string[] args){
   var ct=CancellationToken.None;
   string dir=Path.Combine(args[0],Guid.NewGuid().ToString("N"));var vault=new LocalVault(dir);
   var q=new UploadList{Audience=1,Mode="예약 공개"};
   var dates=UploadPlan.Schedule("2035-01-01",q.Times,83);
   Assert(dates.Count==83&&dates.Last()=="2035-01-28 18:00"&&UploadPlan.Publish(dates.First())=="2035-01-01T03:00:00Z","83 slots KST");
   bool past=false;try{UploadPlan.Publish("2020-01-01 00:00");}catch{past=true;}Assert(past,"stale slot blocked");
   var x=new UploadItem{Title="테스트",FileName=Path.Combine(dir,"test.mp4"),When=dates[0],Pick=true};
   q.Items.Add(x);File.WriteAllBytes(x.FileName,new byte[8388612]);
   vault.Save("account.dat",new YtAccount{Id="fake",Secret="placeholder",Refresh="fakeRefresh",Channel="channel"});
   var f=new Fake{Interrupt=true};
   using(var yt=new YouTube(vault,f)){
      await yt.Identify(ct);Assert(yt.Account.Name=="test channel","account");
      try{await yt.Upload(x,q,()=>vault.Save("queue.dat",q),s=>{},f.Stop.Token);}catch(OperationCanceledException){}
      Assert(f.Post==1&&x.Session!=null&&!x.Done,"interrupted state");
      Assert(!Encoding.UTF8.GetString(File.ReadAllBytes(Path.Combine(dir,"queue.dat"))).Contains("googleapis"),"encrypted queue");
      q=vault.Load<UploadList>("queue.dat");x=q.Items[0];
      f.Refresh=true;f.Recover=true;
      await yt.Upload(x,q,()=>vault.Save("queue.dat",q),s=>{},ct);
      Assert(f.Post==1&&x.Done&&f.LastRange=="bytes 8388608-8388611/8388612"&&f.Tokens==2,"308 range resume, 401 refresh and 503 retry");
      Assert(f.Body.Contains("private")&&f.Body.Contains("2035-01-01T03:00:00Z"),"private + publishAt");
      var copy=new UploadItem{Title="copy",FileName=x.FileName,When=dates[1],Pick=true};q.Items.Add(copy);
      await yt.Upload(copy,q,()=>{},s=>{},ct);Assert(f.Post==1&&!copy.Pick&&copy.State=="중복 제외","duplicates blocked");
      await yt.Statistics(q,ct);Assert(x.Stats.Contains("42")&&x.State.Contains("공개"),"stats");
      var small=new UploadItem{Title="small",FileName=Path.Combine(dir,"small.mp4"),When=dates[2],Pick=true};File.WriteAllText(small.FileName,"test");q.Items.Add(small);
      f.Expire=true;try{await yt.Upload(small,q,()=>{},s=>{},ct);}catch(Exception){}
      Assert(small.FinalSent&&small.Session!=null&&!small.Done,"unknown final result locked");
   }
 }
}



