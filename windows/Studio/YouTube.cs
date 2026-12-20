using System;
using System.Collections.Generic;
using System.Linq;
using System.IO;
using System.Diagnostics;
using System.Net;
using System.Net.Sockets;
using System.Net.Http;
using System.Net.Http.Headers;
using System.Threading;
using System.Threading.Tasks;
using System.Text;
using System.Web;
using System.Web.Script.Serialization;
using System.Security.Cryptography;
using System.Globalization;
using System.Text.RegularExpressions;
using Json=System.Collections.Generic.Dictionary<string,object>;
namespace Studio {
 public class UploadItem {
    public bool Pick{get;set;}
    public string FileName{get;set;}
    public string Title{get;set;}
    public string Description{get;set;}
    public string When{get;set;}
    public string State{get;set;}
    public string Video{get;set;}
    public string Stats{get;set;}
    public string Channel,Hash,Session,PendingBody,PendingTime;
    public string PendingMode;
    public bool FinalSent;
    public string Name {get{return Path.GetFileName(FileName);}}
    public bool Done {get{return !String.IsNullOrEmpty(Video);}}
 }
 public class YtAccount {
    public string Id,Secret,Refresh,Channel,Name;
 }
 public class UploadList {
    public List<UploadItem> Items=new List<UploadItem>();
    public string Mode="비공개",Day="",Times="12:00, 18:00, 22:00",Template="{제목}\n\n#Shorts",Tags="",AutoChannel="";
    public int Audience=0;
    public bool Notify;
 }
 public class LocalVault {
    public string Root;
    public LocalVault(string dir){Root=dir;Directory.CreateDirectory(dir);}
    public static string Encode(object o){return new JavaScriptSerializer{MaxJsonLength=32000000}.Serialize(o);}
    public T Load<T>(string key) where T:new(){
       string path=Path.Combine(Root,key);
       if(!File.Exists(path))return new T();
       byte[] clear=ProtectedData.Unprotect(File.ReadAllBytes(path),null,DataProtectionScope.CurrentUser);
       return new JavaScriptSerializer{MaxJsonLength=32000000}.Deserialize<T>(Encoding.UTF8.GetString(clear));
    }
    public void Save(string key,object value){
       string path=Path.Combine(Root,key);
       byte[] data=ProtectedData.Protect(Encoding.UTF8.GetBytes(Encode(value)),null,DataProtectionScope.CurrentUser);
       File.WriteAllBytes(path+".tmp",data);
       if(File.Exists(path))File.Replace(path+".tmp",path,null);else File.Move(path+".tmp",path);
    }
 }
 public class UploadPlan {
    public static DateTime Korea{get{return DateTime.UtcNow.AddHours(9);}}
    public static List<string> Schedule(string day,string times,int count){
       DateTime start;
       if(!DateTime.TryParseExact(day.Trim(),"yyyy-MM-dd",CultureInfo.InvariantCulture,DateTimeStyles.None,out start))throw new Exception("시작일은 yyyy-MM-dd 형식으로 입력하세요.");
       var slots=times.Split(',').Select(x=>DateTime.ParseExact(x.Trim(),"HH:mm",CultureInfo.InvariantCulture).TimeOfDay).OrderBy(x=>x).ToList();
       if(slots.Count!=slots.Distinct().Count())throw new Exception("중복된 시간이 있습니다.");
       return Enumerable.Range(0,count).Select(i=>start.AddDays(i/slots.Count).Add(slots[i%slots.Count]).ToString("yyyy-MM-dd HH:mm")).ToList();
    }
    public static string Publish(string time){
       DateTime date;
       if(!DateTime.TryParseExact(time,"yyyy-MM-dd HH:mm",CultureInfo.InvariantCulture,DateTimeStyles.None,out date)||date<=Korea.AddMinutes(5))throw new Exception("공개 시간을 한국 시간 기준 5분 이후로 설정하세요.");
       return date.AddHours(-9).ToString("yyyy-MM-dd'T'HH:mm:ss'Z'",CultureInfo.InvariantCulture);
    }
    public static string Body(UploadItem x,UploadList list){
       if(list.Audience==0)throw new Exception("아동용 여부를 선택하세요.");
       string title=(x.Title??"").Trim(),desc=x.Description??"";
       if(title.Length==0||title.Length>100||Encoding.UTF8.GetByteCount(desc)>5000||Regex.IsMatch(title+desc,"[<>]"))throw new Exception(x.Name+" · 제목 1~100자, 설명 5,000바이트 이하. 꺾쇠는 제외하세요.");
       var tags=list.Tags.Split(',').Select(s=>s.Trim().TrimStart('#')).Where(s=>s.Length>0).Distinct().ToArray();
       if(String.Join(",",tags).Length+2*tags.Count(s=>s.Contains(" "))>500)throw new Exception("태그를 500자 이내로 줄이세요.");
       var status=new Json{{"privacyStatus",list.Mode=="공개"?"public":list.Mode=="일부 공개"?"unlisted":"private"},{"selfDeclaredMadeForKids",list.Audience==2}};
       if(list.Mode=="예약 공개")status.Add("publishAt",Publish(x.When));
       return LocalVault.Encode(new{snippet=new{title=title,description=desc,tags=tags},status=status});
    }
    public static string Digest(Stream stream,CancellationToken token){
       stream.Position=0;
       using(var h=SHA256.Create()){
         byte[] b=new byte[1048576];int n;
         while((n=stream.Read(b,0,b.Length))>0){token.ThrowIfCancellationRequested();h.TransformBlock(b,0,n,b,0);}
         h.TransformFinalBlock(new byte[0],0,0);stream.Position=0;return Convert.ToBase64String(h.Hash);
       }
    }
 }
 public class YouTube : IDisposable {
    public YtAccount Account;
    readonly HttpClient client;
    readonly LocalVault vault;
    string access;
    DateTime expiry;
    const string tokenUri="https://oauth2.googleapis.com/token", api="https://www.googleapis.com/youtube/v3/";
    public YouTube(LocalVault store,HttpMessageHandler handler=null){
       vault=store;Account=store.Load<YtAccount>("account.dat");
       client=new HttpClient(handler??new HttpClientHandler{AllowAutoRedirect=false,UseCookies=false}){Timeout=TimeSpan.FromMinutes(3)};
    }
    public void Dispose(){client.Dispose();}
    static string Url64(byte[] b){return Convert.ToBase64String(b).TrimEnd('=').Replace('+','-').Replace('/','_');}
    static string RandomBytes(){var b=new byte[32];using(var rng=RandomNumberGenerator.Create())rng.GetBytes(b);return Url64(b);}
    static Json Parse(string s){return new JavaScriptSerializer().Deserialize<Json>(s);}
    static string Str(Json d,string key){return d.ContainsKey(key)?Convert.ToString(d[key]):"";}
    static string Form(params string[] pairs){return String.Join("&",Enumerable.Range(0,pairs.Length/2).Select(i=>pairs[i*2]+"="+Uri.EscapeDataString(pairs[i*2+1])));}
    static StringContent Payload(string content,string type="application/x-www-form-urlencoded"){return new StringContent(content,Encoding.UTF8,type);}
    async Task Token(string body,YtAccount a,CancellationToken ct){
       using(var resp=await client.PostAsync(tokenUri,Payload(body),ct)){
         if(!resp.IsSuccessStatusCode)throw new Exception("Google 로그인 갱신 실패 · 계정을 다시 연결하세요. ("+(int)resp.StatusCode+")");
         var data=Parse(await resp.Content.ReadAsStringAsync());access=Str(data,"access_token");expiry=DateTime.UtcNow.AddSeconds(Convert.ToInt32(data["expires_in"])-120);
         if(data.ContainsKey("refresh_token"))a.Refresh=Str(data,"refresh_token");
       }
    }
    public async Task Connect(string path,CancellationToken token){
       Json data=Parse(File.ReadAllText(path));
       if(!data.ContainsKey("installed"))throw new Exception("데스크톱 앱 유형의 OAuth 클라이언트 JSON이 필요합니다.");
       var app=(Json)data["installed"];
       var acc=new YtAccount{Id=Str(app,"client_id"),Secret=Str(app,"client_secret")};
       if(!acc.Id.EndsWith(".apps.googleusercontent.com")||acc.Secret=="")throw new Exception("OAuth 파일을 확인하세요.");
       var listener=new TcpListener(IPAddress.Loopback,0);listener.Start();
       var previous=Account;string state=RandomBytes(),verifier=RandomBytes(),challenge;
       using(var sha=SHA256.Create())challenge=Url64(sha.ComputeHash(Encoding.ASCII.GetBytes(verifier)));
       string redirect="http://127.0.0.1:"+((IPEndPoint)listener.LocalEndpoint).Port+"/";
       try{
         using(var timeout=CancellationTokenSource.CreateLinkedTokenSource(token)){
           timeout.CancelAfter(TimeSpan.FromMinutes(5));var ct=timeout.Token;
           using(ct.Register(listener.Stop)){
             string url="https://accounts.google.com/o/oauth2/v2/auth?"+Form("client_id",acc.Id,"redirect_uri",redirect,"response_type","code","scope","https://www.googleapis.com/auth/youtube.upload https://www.googleapis.com/auth/youtube.readonly","access_type","offline","prompt","consent select_account","state",state,"code_challenge",challenge,"code_challenge_method","S256");
             Process.Start(new ProcessStartInfo(url){UseShellExecute=true});
             string code=null;
             while(code==null){
               using(var socket=await listener.AcceptTcpClientAsync())using(ct.Register(socket.Close)){
                 var stream=socket.GetStream();
                 string line=await new StreamReader(stream).ReadLineAsync();
                 if(line==null||line.Length>16000||!line.StartsWith("GET /?"))continue;
                 var query=HttpUtility.ParseQueryString(new Uri(redirect+line.Split(' ')[1].Substring(1)).Query);
                 if(query["state"]!=state)continue;
                 var reply=Encoding.UTF8.GetBytes("HTTP/1.1 200 OK\r\nContent-Type: text/plain; charset=utf-8\r\nConnection: close\r\n\r\nBinCut Studio 창으로 돌아가 연결 결과를 확인하세요.");
                 await stream.WriteAsync(reply,0,reply.Length,ct);
                 code=query["code"];if(String.IsNullOrEmpty(code))throw new Exception("로그인이 승인되지 않았습니다.");
               }
             }
             await Token(Form("grant_type","authorization_code","client_id",acc.Id,"client_secret",acc.Secret,"code",code,"code_verifier",verifier,"redirect_uri",redirect),acc,ct);
             if(String.IsNullOrEmpty(acc.Refresh))throw new Exception("오프라인 연결을 승인한 뒤 다시 시도하세요.");
             Account=acc;await Identify(ct);vault.Save("account.dat",acc);
           }
         }
       }catch{Account=previous;access=null;throw;}finally{listener.Stop();}
    }
    public void Forget(){File.Delete(Path.Combine(vault.Root,"account.dat"));Account=new YtAccount();access=null;}
    async Task<HttpResponseMessage> Send(Func<HttpRequestMessage> make,CancellationToken ct){
       for(int n=0;;n++){
         if(String.IsNullOrEmpty(access)||DateTime.UtcNow>=expiry){
           if(String.IsNullOrEmpty(Account.Refresh))throw new Exception("먼저 Google 계정을 연결하세요.");
           await Token(Form("grant_type","refresh_token","client_id",Account.Id,"client_secret",Account.Secret,"refresh_token",Account.Refresh),Account,ct);
         }
         using(var req=make()){
           req.Headers.Authorization=new AuthenticationHeaderValue("Bearer",access);
           var resp=await client.SendAsync(req,ct);
           if(resp.StatusCode!=HttpStatusCode.Unauthorized||n!=0)return resp;
           resp.Dispose();access=null;
         }
       }
    }
    static async Task<string> Require(HttpResponseMessage resp){
       string s=await resp.Content.ReadAsStringAsync();
       if(!resp.IsSuccessStatusCode){
         string why=Regex.Match(s,"\"reason\"\\s*:\\s*\"([a-zA-Z0-9_]+)\"").Groups[1].Value;
         throw new Exception("YouTube "+(int)resp.StatusCode+" "+why+(why=="uploadLimitExceeded"||why=="quotaExceeded"?" · 일일 한도 이후 다시 시도하세요.":" · 연결 및 등록 정보를 확인하세요."));
       }return s;
    }
    async Task<Json[]> Items(string path,CancellationToken ct){
       using(var r=await Send(()=>new HttpRequestMessage(HttpMethod.Get,api+path),ct))return ((System.Collections.IEnumerable)Parse(await Require(r))["items"]).Cast<Json>().ToArray();
    }
    public async Task Identify(CancellationToken ct){
       var all=await Items("channels?part=snippet&mine=true",ct);
       if(all.Length!=1)throw new Exception("YouTube 채널 한 개를 선택해 다시 연결하세요.");
       string id=Str(all[0],"id");
       if(String.IsNullOrEmpty(id)||(!String.IsNullOrEmpty(Account.Channel)&&Account.Channel!=id))throw new Exception("연결 채널이 변경되었습니다. 다시 로그인하세요.");
       Account.Channel=id;Account.Name=Str((Json)all[0]["snippet"],"title");
    }
    public async Task Statistics(UploadList list,CancellationToken ct){
       await Identify(ct);
       var rows=list.Items.Where(x=>x.Done&&x.Channel==Account.Channel).ToList();
       for(int i=0;i<rows.Count;i+=50){
          var block=rows.Skip(i).Take(50).ToList();
          var found=await Items("videos?part=statistics,status&id="+String.Join(",",block.Select(x=>x.Video)),ct);
          foreach(var x in block){
             var row=found.FirstOrDefault(y=>Str(y,"id")==x.Video);
             if(row==null){x.Stats="조회 불가";continue;}
             var stats=(Json)row["statistics"];var st=(Json)row["status"];
             x.Stats="조회 "+Str(stats,"viewCount")+" · 좋아요 "+(stats.ContainsKey("likeCount")?Str(stats,"likeCount"):"–");
             x.State="완료 · "+Visibility(st);
          }
       }
    }
    static string Visibility(Json st){
       return st.ContainsKey("publishAt")?"예약":Str(st,"privacyStatus")=="public"?"공개":Str(st,"privacyStatus")=="unlisted"?"일부 공개":Str(st,"privacyStatus")=="private"?"비공개":"상태 확인";
    }
    static Uri CheckedUrl(string s){
       var u=new Uri(s);if(u.Scheme!="https"||!u.IsDefaultPort||!u.Host.EndsWith(".googleapis.com",StringComparison.OrdinalIgnoreCase)||u.UserInfo!="")throw new Exception("YouTube 업로드 주소 확인 실패");return u;
    }
    public async Task Upload(UploadItem x,UploadList queue,Action save,Action<string> report,CancellationToken ct){
       if(x.Done)return;
       if(String.IsNullOrEmpty(Account.Channel))throw new Exception("채널 연결이 필요합니다.");
       if(!String.IsNullOrEmpty(x.Channel)&&x.Channel!=Account.Channel)throw new Exception("다른 채널에서 시작한 업로드입니다.");
       using(var file=new FileStream(x.FileName,FileMode.Open,FileAccess.Read,FileShare.Read)){
         long length=file.Length;if(length==0)throw new Exception("빈 파일입니다.");
         string hash=await Task.Run(()=>UploadPlan.Digest(file,ct),ct);
         if(!String.IsNullOrEmpty(x.Hash)&&x.Hash!=hash)throw new Exception("업로드 도중 원본이 바뀌었습니다.");
         if(queue.Items.Any(y=>y!=x&&y.Hash==hash&&y.Channel==Account.Channel&&(y.Done||!String.IsNullOrEmpty(y.Session)))){
           x.State="중복 제외";x.Pick=false;save();return;
         }
         x.Channel=Account.Channel;x.Hash=hash;
         bool probe=!String.IsNullOrEmpty(x.Session);
         if(!probe){
           string body=UploadPlan.Body(x,queue);
           var url="https://www.googleapis.com/upload/youtube/v3/videos?uploadType=resumable&part=snippet,status&notifySubscribers="+(queue.Notify?"true":"false");
           using(var response=await Send(()=>{var r=new HttpRequestMessage(HttpMethod.Post,url);r.Content=Payload(body,"application/json");r.Headers.Add("X-Upload-Content-Type","video/mp4");r.Headers.Add("X-Upload-Content-Length",length.ToString());return r;},ct)){
              await Require(response);x.Session=CheckedUrl(response.Headers.Location.AbsoluteUri).AbsoluteUri;
              x.PendingMode=queue.Mode;x.PendingTime=x.When;x.PendingBody=body;x.State="전송 중";save();
           }
         }
         var address=CheckedUrl(x.Session);long offset=0;int errors=0,stuck=0;
         var buffer=new byte[8*1024*1024];
         while(true){
            ct.ThrowIfCancellationRequested();
            if(!probe&&x.PendingMode=="예약 공개")UploadPlan.Publish(x.PendingTime);
            int count=probe?0:(int)Math.Min(buffer.Length,length-offset);
            if(!probe){
              if(count<=0)throw new Exception("완료 상태를 YouTube Studio에서 확인하세요.");
              file.Position=offset;int read=0;
              while(read<count){int n=await file.ReadAsync(buffer,read,count-read,ct);if(n<=0)throw new EndOfStreamException();read+=n;}
              if(offset+count==length&&!x.FinalSent){x.FinalSent=true;save();}
            }
            int delay=0;
            try{
              using(var response=await Send(()=>{
                var req=new HttpRequestMessage(HttpMethod.Put,address);req.Content=new ByteArrayContent(buffer,0,count);
                req.Content.Headers.ContentType=new MediaTypeHeaderValue("video/mp4");
                req.Content.Headers.ContentRange=probe?new ContentRangeHeaderValue(length):new ContentRangeHeaderValue(offset,offset+count-1,length);return req;
              },ct)){
                 int code=(int)response.StatusCode;
                 if(code==308){
                    IEnumerable<string> values;long next=0;
                    if(response.Headers.TryGetValues("Range",out values)){
                       var match=Regex.Match(values.First(),@"^bytes=0-(\d+)$");if(!match.Success)throw new Exception("전송 범위 확인 실패");
                       next=long.Parse(match.Groups[1].Value)+1;
                    }
                    if(next<0||next>length||(!probe&&next>offset+count))throw new Exception("서버 전송 범위 오류");
                    if(next>offset){stuck=errors=0;}else if(++stuck>6)throw new Exception("전송이 지연됩니다. 다시 시작하세요.");
                    offset=next;probe=offset==length;
                    report("전송 중 "+(int)(100d*offset/length)+"%");
                    if(response.Headers.RetryAfter!=null&&response.Headers.RetryAfter.Delta.HasValue)await Task.Delay(response.Headers.RetryAfter.Delta.Value,ct);
                    continue;
                 }
                 if(code==404||code==410){
                    if(x.FinalSent)throw new Exception("세션 만료 · 최종 전송 여부를 YouTube Studio에서 먼저 확인하세요.");
                    x.Session=null;save();throw new Exception("세션 만료 · 다시 시작하면 새로 전송합니다.");
                 }
                 if(code>=500||code==429||code==408){
                    if(response.Headers.RetryAfter!=null&&response.Headers.RetryAfter.Delta.HasValue)delay=(int)response.Headers.RetryAfter.Delta.Value.TotalSeconds;
                 }else{
                    var result=Parse(await Require(response));var id=Str(result,"id");
                    if(!Regex.IsMatch(id,"^[A-Za-z0-9_-]{6,32}$"))throw new Exception("동영상 ID 확인 실패 · 다시 시작해 상태를 확인하세요.");
                    x.Video=id;x.Session=null;x.Pick=false;x.FinalSent=false;
                    string actual=result.ContainsKey("status")?Visibility((Json)result["status"]):"상태 확인";
                    x.State="완료 · "+actual;save();
                    if(actual!=(x.PendingMode=="예약 공개"?"예약":x.PendingMode))throw new Exception("YouTube가 요청한 공개 상태를 확인해 주지 않았습니다. Studio에서 확인하세요.");
                    return;
                 }
              }
            }catch(HttpRequestException){ct.ThrowIfCancellationRequested();}catch(TaskCanceledException){ct.ThrowIfCancellationRequested();}
            if(++errors>4)throw new Exception("재시도 한도 도달 · 다음 실행에서 이어 전송합니다.");
            probe=true;report("연결 재시도 "+errors+"/4");await Task.Delay(TimeSpan.FromSeconds(Math.Max(delay,1<<errors)),ct);
         }
       }
    }
 }
}


