using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Linq;
using System.Threading;
using System.Threading.Tasks;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Markup;
using System.Windows.Media;
using System.Windows.Media.Imaging;
using System.IO;
using System.Reflection;
using Microsoft.Win32;
using Microsoft.VisualBasic.FileIO;

namespace Studio {
 partial class UploadWindow {
    Window win;DataGrid grid;UploadList queue;YouTube yt;LocalVault vault;CancellationTokenSource cancel;
    bool busy,loading,design;UploadItem current;
    public bool PowerOff;
    const string Key="queue.dat";
    T C<T>(string name)where T:class{return win.FindName(name) as T;}
    Button B(string name){return C<Button>(name);}
    TextBox TBox(string name){return C<TextBox>(name);}
    TextBlock L(string n){return C<TextBlock>(n);}
    bool Flag(string n){return C<CheckBox>(n).IsChecked==true;}
    void Say(string msg){L("Message").Text=msg;L("Message").ToolTip=msg;}
    void Bind(string name,Action action){B(name).Click+=(s,e)=>{try{action();}catch(Exception ex){Warn(ex);}};}
    void Warn(Exception ex){Say(ex is OperationCanceledException?"중지됨 · 같은 목록에서 이어 전송하세요.":ex is FormatException?"날짜와 시각 형식을 확인하세요. 예시  2026-12-31  /  12:00, 18:00":ex.Message);}
    bool Ask(string msg){return MessageBox.Show(win,msg,"BinCut  ·  YouTube",MessageBoxButton.YesNo,MessageBoxImage.Question,MessageBoxResult.No)==MessageBoxResult.Yes;}
    static void Open(string path){Process.Start(new ProcessStartInfo(path){UseShellExecute=true});}
    static string Mode(ComboBox box){return (string)((ComboBoxItem)box.SelectedItem).Content;}
    void Sync(){
       grid.CommitEdit(DataGridEditingUnit.Cell,true);grid.CommitEdit(DataGridEditingUnit.Row,true);
       queue.Day=TBox("Day").Text.Trim();queue.Times=TBox("Times").Text.Trim();
       queue.Template=TBox("Template").Text;queue.Tags=TBox("Tags").Text;
       queue.Audience=C<ComboBox>("Audience").SelectedIndex;queue.Mode=Mode(C<ComboBox>("Mode"));queue.Notify=Flag("Notify");
    }
    void Save(){if(!design)vault.Save(Key,queue);}
    List<UploadItem> Picks(){return queue.Items.Where(x=>!x.Done&&x.Pick).ToList();}
    void Info(){
       var list=Picks();L("Summary").Text="선택 "+list.Count+"편   /   전체 "+queue.Items.Count+"편     ·     전송 완료 "+queue.Items.Count(x=>x.Done)+"편";
       var dates=list.Where(x=>!String.IsNullOrWhiteSpace(x.When)).Select(x=>x.When).OrderBy(x=>x).ToList();
       L("Range").Text=dates.Count==0?"하루 1편씩 게시하려면 한 시각만 입력하세요.":dates.First()+" ~ "+dates.Last();
       GroupInfo();L("Identity").Text=String.IsNullOrEmpty(yt.Account.Channel)?"계정 연결 전  ·  일정 미리보기 가능":yt.Account.Name+"  ·  "+yt.Account.Channel;
    }
    void Update(){
       grid.Items.Refresh();Info();ShowItem();
    }
    void ShowItem(){
       current=grid.SelectedItem as UploadItem;loading=true;
       L("Selected").Text=current==null?"행을 선택하면 제목과 설명을 수정할 수 있습니다.":current.Name+"     "+current.State;
       L("Selected").ToolTip=current==null?null:current.FileName;
       TBox("Title").Text=current==null?"":current.Title;TBox("Description").Text=current==null?"":current.Description;
       TBox("Title").IsReadOnly=TBox("Description").IsReadOnly=current==null||current.Done||!String.IsNullOrEmpty(current.Session);
       loading=false;
    }
    static string Describe(UploadList q,UploadItem x){return q.Template.Replace("{제목}",x.Title).Replace("{파일명}",Path.GetFileNameWithoutExtension(x.Name));}
    void PickBest(){
       Sync();
       var selected=Picks();
       if(selected.Count<=10){Say("10편을 초과하는 영상을 먼저 체크하세요.");return;}
       if(selected.Any(x=>!String.IsNullOrEmpty(x.Session))){Say("전송 중단된 항목은 체크를 해제한 뒤 다시 시도하세요.");return;}
       var rank=new Dictionary<UploadItem,int>();
       var category=new Dictionary<UploadItem,string>();
       foreach(var group in selected.GroupBy(x=>Path.GetDirectoryName(x.FileName))){
          var file=Path.Combine(group.Key,"영상목록.csv");
          if(!File.Exists(file))continue;
          var lookup=group.ToDictionary(x=>Path.GetFileName(x.FileName),StringComparer.OrdinalIgnoreCase);
          using(var reader=new TextFieldParser(file,System.Text.Encoding.UTF8)){
             reader.SetDelimiters(",");reader.HasFieldsEnclosedInQuotes=true;
             var head=reader.ReadFields();if(head==null)continue;
             int f=Array.IndexOf(head,"파일명"),r=Array.IndexOf(head,"추천순위"),c=Array.IndexOf(head,"분류");
             if(f<0||r<0||c<0)continue;
             while(!reader.EndOfData){
                var cells=reader.ReadFields();UploadItem item;int score;
                if(cells==null||cells.Length<=Math.Max(f,Math.Max(r,c))||!lookup.TryGetValue(cells[f],out item)||!File.Exists(item.FileName))continue;
                rank[item]=int.TryParse(cells[r],out score)&&score>0?score:1000;
                category[item]=cells[c];
             }
          }
       }
       if(rank.Count!=selected.Count||rank.Values.All(r=>r==1000)){
          Say("체크한 영상의 추천 순위가 필요합니다. 영상목록.csv와 MP4가 함께 있는 폴더를 사용하세요.");return;
       }
       var chosen=new List<UploadItem>();
       var rest=selected.ToList();
       while(chosen.Count<10 && rest.Count>0){
          var next=rest.OrderBy(x=>rank[x]+chosen.Count(y=>category[x]==category[y])*3).First();
          chosen.Add(next);rest.Remove(next);
       }
       foreach(var x in selected)x.Pick=chosen.Contains(x);
       page=0;Update();grid.SelectedItem=Picks()[0];grid.ScrollIntoView(grid.SelectedItem);Save();
       Say("추천 순위와 유형을 반영해 10편을 체크했습니다. 예약은 일정을 다시 배정하세요. 전송 전 목록을 확인하세요.");
    }
    public static List<UploadItem> Import(UploadList q,IEnumerable<string> paths){
       var result=new List<UploadItem>();
       foreach(var g in paths.Where(p=>p.EndsWith(".mp4",StringComparison.OrdinalIgnoreCase)&&!p.EndsWith(".partial.mp4",StringComparison.OrdinalIgnoreCase)&&File.Exists(p)).GroupBy(p=>Path.GetDirectoryName(p))){
          var titles=new Dictionary<string,string>(StringComparer.OrdinalIgnoreCase);
          var csv=Path.Combine(g.Key,"영상목록.csv");
          if(File.Exists(csv))using(var reader=new TextFieldParser(csv,System.Text.Encoding.UTF8)){
             reader.SetDelimiters(",");reader.HasFieldsEnclosedInQuotes=true;
             var head=reader.ReadFields();if(head!=null){
               int a=Array.IndexOf(head,"파일명"),b=Array.IndexOf(head,"제목");
               if(a>=0&&b>=0)while(!reader.EndOfData){var r=reader.ReadFields();if(r!=null&&r.Length>Math.Max(a,b))titles[r[a]]=r[b];}
             }
          }
          foreach(string path in g.OrderBy(p=>p)){
             if(q.Items.Any(existing=>String.Equals(path,existing.FileName,StringComparison.OrdinalIgnoreCase)))continue;
             string title;if(!titles.TryGetValue(Path.GetFileName(path),out title))title=Path.GetFileNameWithoutExtension(path).Replace('_',' ');
             var x=new UploadItem{FileName=path,Title=title,State="대기",Pick=true};x.Description=Describe(q,x);
             q.Items.Add(x);result.Add(x);
          }
       }
       return result;
    }
    void Add(IEnumerable<string> files){
       Sync();var added=Import(queue,files);Update();
       if(added.Count>0){grid.SelectedItem=added[0];grid.ScrollIntoView(added[0]);}
       Save();Say(added.Count+"편 추가 · 중복 경로 제외 · 제목과 설명은 행을 선택해 수정하세요.");
    }
    void Plan(){
       Sync();var selected=Picks().Where(x=>String.IsNullOrEmpty(x.Session)).ToList();
       if(selected.Count==0)throw new Exception("일정을 배정할 영상을 체크하세요.");
       var slots=UploadPlan.Schedule(queue.Day,queue.Times,selected.Count);UploadPlan.Publish(slots.First());
       for(int i=0;i<selected.Count;i++)selected[i].When=slots[i];
       Update();Save();Say("일정 배정 완료 · 날짜 셀을 두 번 클릭해 개별 변경할 수 있습니다. 아직 전송되지 않았습니다.");
    }
    void Enable(bool active){
       busy=!active;B("Cancel").Visibility=web&&active?Visibility.Collapsed:Visibility.Visible;C<DockPanel>("Controls").IsEnabled=B("Begin").IsEnabled=active;B("Cancel").IsEnabled=!active;
    }
    async void Run(Func<CancellationToken,Task> action){
       if(busy)return;Enable(false);
       using(cancel=new CancellationTokenSource()){
         try{await action(cancel.Token);}
         catch(Exception ex){Warn(ex);}
         finally{Enable(true);Update();try{Save();if(PowerOff)win.Close();}catch(Exception ex){PowerOff=false;Warn(ex);}}
       }
    }
    void Login(){
       var file=new OpenFileDialog{Filter="Google Desktop OAuth |*.json",Title="Google Cloud에서 받은 데스크톱 앱용 클라이언트 JSON 선택"};
       if(file.ShowDialog(win)!=true)return;
       StartLogin(file.FileName);
    }
    void StartLogin(string filename){
       Run(async ct=>{
         Say("브라우저에서 업로드할 YouTube 채널을 선택하세요. 5분 동안 기다립니다.");
         await yt.Connect(filename,ct);Say("연결 완료 · "+yt.Account.Name);
       });
    }
    void Reset(){
       if(current==null||String.IsNullOrEmpty(current.Session)||current.Done)return;
       if(!Ask("현재 영상의 서버 전송 기록을 초기화할까요? 먼저 YouTube Studio에서 같은 영상이 없는지 확인하세요. 이미 업로드된 영상은 삭제되지 않습니다."))return;
       current.Session=current.Hash=current.Channel=current.PendingBody=current.PendingTime=current.PendingMode=null;current.FinalSent=false;current.State="대기";Save();Update();
    }
    public static void Validate(UploadList q,List<UploadItem> list,string channel){
       if(list.Count==0)throw new Exception("전송할 영상을 체크하세요.");
       var dates=new HashSet<string>(q.Items.Where(x=>!list.Contains(x)&&x.Channel==channel&&x.PendingMode=="예약 공개"&&(x.Done||!String.IsNullOrEmpty(x.Session))).Select(x=>x.PendingTime));
       foreach(var x in list){
         if(!File.Exists(x.FileName))throw new Exception("파일을 찾지 못했습니다. "+x.Name);
         if(!String.IsNullOrEmpty(x.Session)){
            if(x.Channel!=channel||x.PendingMode!=q.Mode)throw new Exception(x.Name+" · 기존 채널과 공개 설정("+x.PendingMode+")으로 재개하세요.");
            if(x.PendingMode=="예약 공개")x.When=x.PendingTime;
            if(!x.FinalSent&&x.PendingBody!=UploadPlan.Body(x,q))throw new Exception("중단된 영상의 태그나 아동용 설정을 원래대로 복구하거나 중단 기록을 초기화하세요.");
         }else UploadPlan.Body(x,q);
         if(q.Mode=="예약 공개"&&!dates.Add(x.When))throw new Exception(x.When+" · 기존 일정과 중복됩니다. 시각을 변경하세요.");
       }
    }
    void Begin(bool preapproved){
       Sync();var list=Picks();
       string channel=yt.Account.Channel;
       if(String.IsNullOrEmpty(channel))throw new Exception("Google 연결 버튼으로 채널을 먼저 연결하세요.");
       if(queue.Mode=="예약 공개"&&list.Any(x=>String.IsNullOrEmpty(x.When)&&String.IsNullOrEmpty(x.Session)))Plan();
       Validate(queue,list,channel);
       bool power=Flag("Power");string resume=list.Any(x=>!String.IsNullOrEmpty(x.Session))?"\n중단된 전송은 처음 등록한 제목, 설명과 공개 설정을 유지합니다.":"";
       Info();if(!preapproved&&!Ask(yt.Account.Name+" 채널에 "+list.Count+"편을 "+queue.Mode+"로 전송할까요?\n"+(queue.Mode=="예약 공개"?L("Range").Text+" (한국 시간)\n":"")+Mode(C<ComboBox>("Audience"))+resume+(power?"\n전부 성공하면 120초 후 PC를 종료합니다.":"")))return;
       C<CheckBox>("Power").IsChecked=false;Save();
       Run(async ct=>{
          Say("채널 확인 중…");await yt.Identify(ct);
          int count=0;foreach(var row in list){
             ct.ThrowIfCancellationRequested();grid.SelectedItem=row;grid.ScrollIntoView(row);
             string label=(++count)+" / "+list.Count+"   "+row.Name+"   ·   ";Say(label+"중복 확인 중");
             try{await yt.Upload(row,queue,()=>{Save();Update();},s=>Say(label+s),ct);}
             catch{if(!row.Done)row.State="중단 · 재시도";throw;}
          }
          int done=list.Count(x=>x.Done);Say("완료 "+done+"편 · 중복 제외 "+(list.Count-done)+"편");
          if(power&&done==list.Count)PowerOff=true;
       });
    }
    public static void Setup(Window owner){
       if(MessageBox.Show(owner,"1. Google Cloud에서 프로젝트를 만들고 YouTube Data API v3를 사용 설정하세요.\n2. Google Auth Platform에서 대상 사용자를 설정하세요. 테스트 상태라면 내 Google 계정을 테스트 사용자로 추가하세요.\n3. 클라이언트에서 데스크톱 앱 유형을 만들고 JSON을 다운로드하세요.\n4. BinCut의 Google 연결에서 이 파일을 고르고 브라우저에서 채널을 승인하세요.\n\nJSON은 다른 사람과 공유하지 마세요. Google Cloud를 열까요?","최초 연결 안내",MessageBoxButton.YesNo)==MessageBoxResult.Yes)Open("https://console.cloud.google.com/apis/library/youtube.googleapis.com");
    }
    public UploadWindow(Window owner,string dir,bool checking=false,string sourceFolder=null){
       design=checking;vault=new LocalVault(dir);queue=vault.Load<UploadList>(Key);yt=new YouTube(vault);
       using(var stream=Assembly.GetExecutingAssembly().GetManifestResourceStream("Upload.xaml"))win=(Window)XamlReader.Load(stream);
       if(owner!=null){win.Owner=owner;win.Icon=owner.Icon;}
       win.Width=Math.Min(win.Width,SystemParameters.WorkArea.Width);win.Height=Math.Min(win.Height,SystemParameters.WorkArea.Height);
       grid=C<DataGrid>("Grid");grid.ItemsSource=queue.Items;
       TBox("Template").Text=queue.Template;TBox("Tags").Text=queue.Tags;
       TBox("Day").Text=String.IsNullOrEmpty(queue.Day)?UploadPlan.Korea.AddDays(1).ToString("yyyy-MM-dd"):queue.Day;TBox("Times").Text=queue.Times;
       C<CheckBox>("Notify").IsChecked=queue.Notify;C<ComboBox>("Audience").SelectedIndex=queue.Audience;
       C<ComboBox>("Mode").SelectionChanged+=(s,e)=>{bool on=Mode(C<ComboBox>("Mode"))=="예약 공개";C<StackPanel>("Timing").Visibility=on?Visibility.Visible:Visibility.Collapsed;grid.Columns[2].Visibility=on&&!web?Visibility.Visible:Visibility.Collapsed;FitTitle();};
       C<ComboBox>("Mode").SelectedIndex=Math.Max(0,Array.IndexOf(new[]{"비공개","예약 공개","일부 공개","공개"},queue.Mode));
       grid.SelectionChanged+=(s,e)=>ShowItem();
       grid.BeginningEdit+=(s,e)=>{var x=(UploadItem)e.Row.Item;if(x.Done||!String.IsNullOrEmpty(x.Session))e.Cancel=true;};
       grid.AddHandler(CheckBox.ClickEvent,new RoutedEventHandler((s,e)=>{var cb=e.OriginalSource as CheckBox;if(cb!=null&&cb.DataContext is UploadItem&&((UploadItem)cb.DataContext).Done)cb.IsChecked=false;Info();}));
       TBox("Title").TextChanged+=(s,e)=>{if(current!=null&&!loading)current.Title=TBox("Title").Text;};
       TBox("Title").LostFocus+=(s,e)=>{if(!busy&&grid.SelectedItem!=null)grid.Items.Refresh();};
       TBox("Description").TextChanged+=(s,e)=>{if(current!=null&&!loading)current.Description=TBox("Description").Text;};
       Bind("Plan",Plan);Bind("Begin",()=>{if(web)Open("https://studio.youtube.com/");else if(String.IsNullOrEmpty(yt.Account.Channel))Guide();else Begin(false);});Bind("Cancel",()=>{if(cancel!=null)cancel.Cancel();});
       Bind("Login",Login);Bind("Setup",Guide);Bind("Studio",()=>Open("https://studio.youtube.com/"));
       Bind("Terms",()=>Open("https://www.youtube.com/t/terms"));
       Bind("Privacy",()=>{if(Ask("계정 연결 정보와 영상 경로, 전송 내역은 이 Windows 계정으로 암호화해 저장합니다. 선택한 영상과 입력한 정보는 전송 시 YouTube로 보냅니다. 연결 해제 시 로컬 인증 정보와 대기열을 지웁니다.\nGoogle 계정의 앱 권한 관리도 열까요?"))Open("https://myaccount.google.com/connections");});
       Bind("Forget",()=>{if(Ask("로컬 계정 연결, 대기열과 중복 방지 기록을 모두 지울까요? 원본과 YouTube 영상은 유지됩니다. Google 권한 관리도 열립니다.")){
         yt.Forget();queue.Items.Clear();queue.Template="{제목}\n\n#Shorts";queue.Tags="";TBox("Template").Text=queue.Template;TBox("Tags").Clear();Save();Update();Open("https://myaccount.google.com/connections");}});
       Bind("Stats",()=>Run(async ct=>{await yt.Statistics(queue,ct);Say("현재 채널의 게시 상태와 통계를 갱신했습니다.");}));
       Bind("Watch",()=>{if(current!=null&&File.Exists(current.FileName))Open(current.FileName);});
       Bind("Link",()=>{if(current!=null&&current.Done)Open("https://www.youtube.com/watch?v="+current.Video);});
       Bind("Apply",()=>{Sync();foreach(var x in Picks().Where(x=>String.IsNullOrEmpty(x.Session)))x.Description=Describe(queue,x);Update();});
       Bind("SelectAll",()=>{foreach(var x in queue.Items)x.Pick=!x.Done;Update();});
       Bind("None",()=>{foreach(var x in queue.Items)x.Pick=false;Update();});
       Bind("Remove",()=>{queue.Items.RemoveAll(x=>x.Pick&&!x.Done&&String.IsNullOrEmpty(x.Session));Update();Save();Say("대기 중인 체크 항목만 뺐습니다. 원본 영상은 보존됩니다.");});
       Bind("Reset",Reset);
       Bind("AddFiles",()=>{var dlg=new OpenFileDialog{Multiselect=true,Filter="MP4 영상|*.mp4"};if(dlg.ShowDialog(win)==true)Add(dlg.FileNames);});
       Bind("AddFolder",()=>{using(var dlg=new System.Windows.Forms.FolderBrowserDialog())if(dlg.ShowDialog()==System.Windows.Forms.DialogResult.OK)Add(Directory.GetFiles(dlg.SelectedPath,"*.mp4"));});
       win.Drop+=(s,e)=>{if(!busy&&e.Data.GetDataPresent(DataFormats.FileDrop))try{Add(((string[])e.Data.GetData(DataFormats.FileDrop)).SelectMany(path=>Directory.Exists(path)?Directory.GetFiles(path,"*.mp4"):new[]{path}));}catch(Exception ex){Warn(ex);}};
       win.Closing+=(s,e)=>{if(busy){e.Cancel=true;Say("먼저 전송 중지를 누르세요.");return;}try{Sync();Save();}catch(Exception ex){Warn(ex);}};
       if(owner==null)C<CheckBox>("Power").Visibility=Visibility.Collapsed;
       Quick(sourceFolder);win.Closed+=(s,e)=>yt.Dispose();if(queue.Items.Count>0)grid.SelectedIndex=0;Update();
    }
    public void Show(List<UploadItem> batch=null,bool power=false,string approved=null){
       if(batch!=null)win.Loaded+=(s,e)=>{
          ModeTab(false);
          try{
            foreach(var item in queue.Items)item.Pick=false;
            foreach(var item in batch){item.Pick=true;item.State="대기";item.Description=Describe(queue,item);queue.Items.Add(item);}
            Update();C<CheckBox>("Power").IsChecked=power;
            if(approved!=yt.Account.Channel+"|"+LocalVault.Encode(new{queue.Mode,queue.Day,queue.Times,queue.Template,queue.Tags,queue.Audience,queue.Notify}))throw new Exception("채널 또는 설정이 변경되어 자동 전송을 중지했습니다. 목록을 확인하세요.");
            if(queue.Mode=="예약 공개")Plan();
            Begin(true);
          }catch(Exception ex){Warn(ex);}
       };
       win.ShowDialog();
    }
    public void Check(string dir,string path){
       win.ShowInTaskbar=false;win.WindowStartupLocation=WindowStartupLocation.Manual;win.Left=-18000;
       win.Loaded+=(s,e)=>{
          try{
            if(String.Equals(recent,dir,StringComparison.OrdinalIgnoreCase))LoadLatest();else Add(Directory.GetFiles(dir,"*.mp4"));if(path.Contains("best10"))PickBest();if(!path.Contains("manual")){ModeTab(false);Preset(3);}
            win.UpdateLayout();var bmp=new RenderTargetBitmap((int)win.ActualWidth,(int)win.ActualHeight,96,96,PixelFormats.Pbgra32);bmp.Render(win);
            var png=new PngBitmapEncoder();png.Frames.Add(BitmapFrame.Create(bmp));using(var f=File.Create(path))png.Save(f);
            var groups=Enumerable.Range(0,(Picks().Count+14)/15).Select(i=>Group(Picks(),i)).ToList();
            if(!groups.SelectMany(x=>x).SequenceEqual(Picks()))throw new Exception("batch failed");
            File.WriteAllText(path+".txt",queue.Items.Count+" "+L("Range").Text+" "+String.Join(",",groups.Select(x=>x.Count))+" "+recent);
          }catch(Exception ex){File.WriteAllText(path+".log",ex.ToString());}finally{win.Close();}
       };win.ShowDialog();
    }
 }
}






