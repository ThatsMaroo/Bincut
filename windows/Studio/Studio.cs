using System;
using System.IO;
using System.Linq;
using System.Collections.Generic;
using System.Diagnostics;
using System.Reflection;
using System.Threading;
using System.Threading.Tasks;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Markup;
using System.Windows.Media;
using System.Windows.Media.Imaging;
using System.Windows.Threading;
using System.Xml.Serialization;
using Microsoft.Win32;
[assembly:AssemblyTitle("BinCut Studio")]
[assembly:AssemblyVersion("2.3.0.0")]
namespace Studio {
class App {
 Window w;
 T Get<T>(string name) where T:class{return w.FindName(name) as T;}
 Button Btn(string name){return Get<Button>(name);}
 TextBlock Label(string name){return Get<TextBlock>(name);}
 TextBox Box(string n){return Get<TextBox>(n);}
 Slider Slider(string n){return Get<Slider>(n);}
 ComboBox Combo(string n){return Get<ComboBox>(n);}
 CheckBox Flag(string n){return Get<CheckBox>(n);}
 bool On(string n){return Flag(n).IsChecked==true;}
 static Brush ColorOf(string c){return (Brush)new BrushConverter().ConvertFromString(c);}
 void Active(string n,bool active){Btn(n).Background=ColorOf(active?"#3C512B":"#292E35");Btn(n).Foreground=ColorOf(active?"#CBFF82":"#D4DAE2");}
 void Click(string n,Action action){Btn(n).Click+=(s,e)=>{try{action();}catch(Exception ex){Error(ex);}};}
 void Status(string text){Label("Status").Text=text;Label("Status").ToolTip=text;}
 public static string Data=Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),"BinCutStudio");
 void Error(Exception ex){
   if(ex is OperationCanceledException){Status("작업 취소 · 이미 저장한 파일은 유지됩니다.");return;}
   try{Directory.CreateDirectory(Data);File.AppendAllText(Path.Combine(Data,"error.log"),DateTime.Now+"\n"+ex+"\n");}catch{}
   string msg=ex.Message;Status("처리 실패 · "+msg.Split('\n')[0]);
   MessageBox.Show(w,(msg.Length>600?msg.Substring(msg.Length-600):msg)+"\n\n기록 위치  "+Data,"BinCut Studio",MessageBoxButton.OK,MessageBoxImage.Warning);
 }
 static void Write<T>(string p,T value){using(var f=File.Create(p+".tmp"))new XmlSerializer(typeof(T)).Serialize(f,value);if(File.Exists(p))File.Replace(p+".tmp",p,null);else File.Move(p+".tmp",p);}
 static T Read<T>(string p){using(var f=File.OpenRead(p))return (T)new XmlSerializer(typeof(T)).Deserialize(f);}
 List<Job> jobs=new List<Job>(); Job job; Cut cut;
 string folder=Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.MyVideos),"BinCut Studio"),logo="";
 bool full,busy,outputs,playing,sync,paused,updating;
 int version; Engine engine,preview; double until;
 ListBox files,rows; MediaElement movie; Image still; Slider seek; ProgressBar bar;
 DispatcherTimer timer=new DispatcherTimer{Interval=TimeSpan.FromMilliseconds(100)};
 string[] colors={"C1FF55","FFFFFF","FFDC47","70DCFF","FF8173"};
 int Int(string n,int min,int max){int x;if(!int.TryParse(Box(n).Text,out x)||x<min||x>max)throw new Exception(min+"~"+max+" 사이의 정수를 입력하세요.");return x;}
 Options Settings(){
  return new Options{Full=full,Folder=folder,Logo=logo,Title=Box("Title").Text.Trim(),Credit=Box("Credit").Text.Trim(),Badge=Box("Badge").Text.Trim(),
    Length=Int("Length",10,300),Count=Int("Count",1,30),Minimum=Int("Minimum",3,120),Focus=Combo("Focus").SelectedIndex,Encoder=Combo("Encoder").SelectedIndex,
    Font=((ComboBoxItem)Combo("Font").SelectedItem).Content.ToString(),Color=colors[Combo("Accent").SelectedIndex],Size=new[]{1080,1440,2160}[Combo("Size").SelectedIndex],
    Rate=new[]{0,30,60}[Combo("Rate").SelectedIndex],Quality=Combo("Quality").SelectedIndex,Caption=Combo("Caption").SelectedIndex,
    Zoom=(int)Slider("Zoom").Value,X=(int)Slider("X").Value,Y=(int)Slider("Y").Value,FontSize=(int)Slider("FontSize").Value,Align=(int)Slider("Align").Value,
    Quotes=On("Quotes"),Idle=On("Idle"),Quiet=On("Quiet"),Silence=On("Silence"),Repeat=On("Repeat"),Pop=On("Pop"),AutoTitle=On("AutoTitle"),Top=On("Top"),Combine=On("Combine")};
 }
 void Restore(Options o,bool project){
  if(project){folder=o.Folder;Label("PathLabel").Text=folder;}
  logo=o.Logo;Btn("Logo").Content=String.IsNullOrEmpty(logo)?"로고 선택":"로고 변경";
  Box("Title").Text=o.Title;Box("Credit").Text=o.Credit;Box("Badge").Text=o.Badge;
  Box("Count").Text=o.Count.ToString();Box("Length").Text=o.Length.ToString();Box("Minimum").Text=o.Minimum.ToString();
  Combo("Focus").SelectedIndex=o.Focus;Combo("Encoder").SelectedIndex=o.Encoder;Combo("Accent").SelectedIndex=Array.IndexOf(colors,o.Color);
  Combo("Size").SelectedIndex=Array.IndexOf(new[]{1080,1440,2160},o.Size);Combo("Rate").SelectedIndex=Array.IndexOf(new[]{0,30,60},o.Rate);
  Combo("Quality").SelectedIndex=o.Quality;Combo("Caption").SelectedIndex=o.Caption;
  Combo("Font").SelectedIndex=Array.IndexOf(new[]{"맑은 고딕","Malgun Gothic","Arial","Segoe UI"},o.Font);
  Slider("Zoom").Value=o.Zoom;Slider("X").Value=o.X;Slider("Y").Value=o.Y;Slider("FontSize").Value=o.FontSize;Slider("Align").Value=o.Align;
  Flag("Idle").IsChecked=o.Idle;Flag("Quiet").IsChecked=o.Quiet;Flag("Silence").IsChecked=o.Silence;Flag("Repeat").IsChecked=o.Repeat;Flag("Pop").IsChecked=o.Pop;
  Flag("Quotes").IsChecked=o.Quotes;Flag("Top").IsChecked=o.Top;Flag("Combine").IsChecked=o.Combine;Flag("AutoTitle").IsChecked=o.AutoTitle;
  Mode(o.Full);
 }
 void Mode(bool value){
   Btn("Sample").Visibility=value?Visibility.Collapsed:Visibility.Visible;
   Flag("SendAfter").IsEnabled=!value;if(value)Flag("SendAfter").IsChecked=false;full=value;Active("Short",!full);Active("Long",full);
   Get<StackPanel>("ShortPanel").Visibility=full?Visibility.Collapsed:Visibility.Visible;Get<StackPanel>("LongPanel").Visibility=full?Visibility.Visible:Visibility.Collapsed;
   Combo("Size").IsEnabled=!full;Btn("Analyze").Content=full?"삭제 후보 분석":"하이라이트 분석";ShowRows();Refresh();
 }
 Dictionary<string,BitmapImage> cache=new Dictionary<string,BitmapImage>();
 SemaphoreSlim previews=new SemaphoreSlim(2);
 Image Thumb(string path){
   var img=new Image{Height=92,Stretch=Stretch.UniformToFill,Margin=new Thickness(0,0,0,6),ClipToBounds=true};
   if(cache.ContainsKey(path))img.Source=cache[path];else img.Loaded+=async (s,e)=>{
      if(img.Source!=null)return;
      await previews.WaitAsync();
      try{
        if(!img.IsLoaded)return;
        var data=await Task.Run(()=>{var eng=new Engine();using(var stream=new MemoryStream()){
          eng.Run("-v error -ss 0.1 -i "+Engine.Q(path)+" -an -frames:v 1 -vf scale=352:-2 -f image2pipe -vcodec mjpeg -",null,r=>r.BaseStream.CopyTo(stream));
          return stream.ToArray();}});
        var bmp=new BitmapImage();bmp.BeginInit();bmp.CacheOption=BitmapCacheOption.OnLoad;bmp.StreamSource=new MemoryStream(data);bmp.EndInit();bmp.Freeze();
        if(cache.Count>250)cache.Clear();img.Source=cache[path]=bmp;
      }catch{}finally{previews.Release();}
   };return img;
 }
 void Library(bool results){
   outputs=results;Active("Inputs",!results);Active("Outputs",results);files.Items.Clear();
   if(results){
      if(Directory.Exists(folder))foreach(var f in new DirectoryInfo(folder).GetDirectories("BinCut_*").OrderByDescending(d=>d.CreationTimeUtc).Take(150).SelectMany(d=>d.GetFiles("*.mp4")).Where(f=>!f.Name.EndsWith(".partial.mp4"))){
       var item=new ListBoxItem{Content=new TextBlock{Text=f.Name+"\n"+f.LastWriteTime.ToString("MM.dd  HH:mm")+"   ·   "+(f.Length/1048576d).ToString("0.0")+" MB",TextTrimming=TextTrimming.CharacterEllipsis},Tag=f.FullName,ToolTip=f.FullName};var result=new StackPanel();var desc=(TextBlock)item.Content;item.Content=null;result.Children.Add(Thumb(f.FullName));result.Children.Add(desc);item.Content=result;files.Items.Add(item);
      }
      Status("작품 "+files.Items.Count+"개 · 두 번 클릭하면 재생합니다.");
   }else{
    foreach(var j in jobs){
      var panel=new StackPanel();panel.Children.Add(Thumb(j.Source));panel.Children.Add(new TextBlock{Text=j.Name,TextTrimming=TextTrimming.CharacterEllipsis,Foreground=Brushes.White,FontWeight=FontWeights.SemiBold});
      panel.Children.Add(new TextBlock{Text=Engine.Time(j.Seconds)+"  ·  "+j.H+"p",FontSize=11,Foreground=ColorOf("#ACB6C0")});
      var item=new ListBoxItem{Content=panel,Tag=j,ToolTip=j.Source};files.Items.Add(item);if(j==job)files.SelectedItem=item;
    }
   }
 }
 void Select(Job j){
   Halt();job=j;version++;if(preview!=null)preview.Cancel();movie.Close();still.Source=null;Get<Border>("Matte").Visibility=Visibility.Visible;
   Combo("Mic").Items.Clear();
   if(j!=null){for(int i=0;i<Math.Min(64,j.Tracks);i++)Combo("Mic").Items.Add("트랙 "+(i+1)+(i==0?" · 기본":" · 분석 전용"));Combo("Mic").SelectedIndex=j.Mic;}
   Get<StackPanel>("Welcome").Visibility=j==null?Visibility.Visible:Visibility.Collapsed;
   Label("Info").Text=j==null?"미리보기":j.W+" × "+j.H+"   ·   "+Engine.N(j.Fps)+" fps   ·   "+j.Name;
   Label("Info").ToolTip=j==null?"":j.Source;
   if(j!=null){movie.Source=new Uri(j.Source);movie.Pause();seek.Maximum=j.Seconds;seek.Value=0;Status("원본 재생 · 결과 구도 확인은 자막 합성 전 화면입니다.");}
   ShowRows();Refresh();
 }
 List<Cut> Current {get{return job==null?new List<Cut>():job.Rows(full);}}
 void ShowRows(){
   rows.Items.Clear();cut=null;FillCut();
   foreach(var c in Current){
      var check=new CheckBox{IsChecked=c.Use,Content=Engine.Time(c.A)+"  →  "+Engine.Time(c.B)+"     "+c.Why,Margin=new Thickness(2,0,0,0)};
      var item=new ListBoxItem{Tag=c,Content=check,ToolTip=c.Title};
      check.Click+=(s,e)=>{c.Use=check.IsChecked==true;rows.SelectedItem=item;Stats();};
      rows.Items.Add(item);
   }
   if(rows.Items.Count>0)rows.SelectedIndex=0;
   Stats();
 }
 void FillCut(){
   updating=true;Box("A").Text=cut==null?"":Engine.N(cut.A);Box("B").Text=cut==null?"":Engine.N(cut.B);
   Box("Individual").Text=cut==null?"":cut.Title;Box("Individual").IsEnabled=cut!=null;
   updating=false;
 }
 void Stats(){
   var list=Current.Where(c=>c.Use).ToList();double sum=list.Sum(c=>c.Length);
   Label("Summary").Text=full?"삭제 "+list.Count+"개 · "+Engine.Time(job==null?0:job.Seconds)+" → "+Engine.Time(job==null?0:job.Seconds-sum):"저장할 구간   "+list.Count+"개 · "+Engine.Time(sum);
   var m=Get<Canvas>("Marks");m.Children.Clear();if(job==null||job.Seconds<=0)return;
   foreach(var c in list){var r=new System.Windows.Shapes.Rectangle{Width=Math.Max(1,m.ActualWidth*c.Length/job.Seconds),Height=36,Fill=ColorOf(full?"#714239":"#435D28"),RadiusX=3,RadiusY=3};Canvas.SetLeft(r,m.ActualWidth*c.A/job.Seconds);m.Children.Add(r);}
   var wave=job.Wave;if(wave!=null&&wave.Length>0){
     double step=m.ActualWidth/wave.Length,max=wave.Max()+.00001;
     var path=new StreamGeometry();using(var ctx=path.Open()){
        for(int i=0;i<wave.Length;i++){double v=16*Math.Sqrt(wave[i]/max);
          ctx.BeginFigure(new Point(i*step,18-v),false,false);ctx.LineTo(new Point(i*step,18+v),true,false);}
     }
     path.Freeze();m.Children.Add(new System.Windows.Shapes.Path{Data=path,Stroke=ColorOf("#98A6B4"),StrokeThickness=Math.Min(3,step*.60),Opacity=.72});
   }
 }
 void Halt(){playing=false;until=0;movie.Pause();Btn("Play").Content="▶  재생";}
 void Play(bool range){
   if(job==null)return;if(playing&&!range){Halt();Refresh();return;}
   if(range&&cut!=null){seek.Value=cut.A;until=cut.B;}else until=0;
   if(seek.Value>=job.Seconds-.05)seek.Value=0;
   version++;if(preview!=null)preview.Cancel();Get<Border>("Matte").Visibility=Visibility.Collapsed;movie.Position=TimeSpan.FromSeconds(seek.Value);movie.Play();playing=true;Btn("Play").Content="Ⅱ  정지";
 }
 async void Refresh(){
    if(job==null||busy||playing||pending)return;
    int id=++version;if(preview!=null)preview.Cancel();var e=preview=new Engine();
    try{
       await Task.Delay(230);if(id!=version)return;
       var o=Settings();var j=job;var c=cut;double at=seek.Value;
       var data=await Task.Run(()=>e.Preview(j,o,c,at));
       if(id!=version)return;
       var image=new BitmapImage();image.BeginInit();image.CacheOption=BitmapCacheOption.OnLoad;image.StreamSource=new MemoryStream(data);image.EndInit();image.Freeze();
       still.Source=image;Get<Border>("Matte").Visibility=Visibility.Visible;
    }catch(Exception ex){if(id==version)Status("구도 미리보기 · "+ex.Message);}
 }
 async void Sample(){
    if(job==null||busy||pending)return;
    try{
      var o=Settings();o.Size=540;o.Rate=30;o.Quality=0;o.Encoder=0;
      var j=job;double at=seek.Value;
      if(at>=j.Seconds-.1)at=Math.Max(0,j.Seconds-5);
      var c=new Cut{A=at,B=Math.Min(at+5,j.Seconds),Title=cut==null?null:cut.Title};
      string dir=Engine.Tmp(),file=null;
      try{
        await Work(e=>file=e.Render(j,o,c,null,dir,1),()=>{
          var screen=new MediaElement{LoadedBehavior=MediaState.Manual,UnloadedBehavior=MediaState.Close,Source=new Uri(file),Stretch=Stretch.Uniform};
          var box=new Window{Title="BinCut  ·  5초 시안",Owner=w,Width=430,Height=Math.Min(SystemParameters.WorkArea.Height-40,780),Background=Brushes.Black,Content=screen,WindowStartupLocation=WindowStartupLocation.CenterOwner};
          screen.MediaEnded+=(x,y)=>{screen.Position=TimeSpan.Zero;screen.Play();};
          screen.MediaFailed+=(x,y)=>{Status("Windows 미디어 구성 요소가 필요합니다.");box.Close();};
          box.Loaded+=(x,y)=>screen.Play();box.Closed+=(x,y)=>screen.Close();Status("저해상도 시안 · 본편에는 선택한 화질을 적용합니다.");box.ShowDialog();
        });
      }finally{Engine.Clean(dir);}
    }catch(Exception ex){Error(ex);}
 }
 void Import(){
   var dlg=new OpenFileDialog{Multiselect=true,Filter="동영상|*.mp4;*.mkv;*.mov;*.webm;*.avi;*.m4v;*.ts;*.mts|전체|*.*"};
   if(dlg.ShowDialog(w)==true)Add(dlg.FileNames);
 }
 async void Add(string[] paths){
   if(busy)return;
   var add=new List<Job>();await Work(e=>{foreach(var p in paths){
     if(!File.Exists(p)||jobs.Any(x=>x.Source==p))continue;e.Report("원본 확인 · "+Path.GetFileName(p),-1);
     var j=new Job{Source=p};e.Probe(j);add.Add(j);
   }},()=>{jobs.AddRange(add);Select(add.FirstOrDefault()??job);Library(false);});
 }
 void ProjectFile(bool save,bool preset){
   string filter=preset?"BinCut 스타일|*.bcstyle":"BinCut 프로젝트|*.bincut";
   if(save){
     var d=new SaveFileDialog{Filter=filter,FileName=preset?"BinCut 스타일":"BinCut 프로젝트"};
     if(d.ShowDialog(w)!=true)return;
     if(preset)Write(d.FileName,Settings());else Write(d.FileName,new Project{Jobs=jobs,Settings=Settings()});
     Status("저장 완료 · "+d.FileName);
   }else{
     var d=new OpenFileDialog{Filter=filter};if(d.ShowDialog(w)!=true)return;
     if(preset)Restore(Read<Options>(d.FileName),false);
     else{var p=Read<Project>(d.FileName);if(p.Jobs.Any(j=>!File.Exists(j.Source)))throw new Exception("원본 파일이 이동되었습니다. 원래 경로로 복원해 주세요.");
       jobs=p.Jobs;Select(jobs.FirstOrDefault());Restore(p.Settings,true);Library(false);}
   }
 }


 void Busy(bool b){
   busy=b;
   foreach(string id in new[]{"Inspector","Timeline","Library","Projects","Folder","Export","Refresh","Start","Sample"})Get<UIElement>(id).IsEnabled=!b;
   Btn("Pause").IsEnabled=Btn("Cancel").IsEnabled=b;
   Btn("Pause").Content="다음 단계 대기";paused=false;
   bar.Value=0;bar.IsIndeterminate=b;
 }
 async Task Work(Action<Engine> action,Action complete){
   if(busy||pending)return;Halt();version++;if(preview!=null)preview.Cancel();
   Busy(true);var e=engine=new Engine();string stage="준비 중";var watch=Stopwatch.StartNew();
   e.Report=(s,v)=>{w.Dispatcher.BeginInvoke(new Action(()=>{
     if(!busy||engine!=e)return;
     if(s!=""){stage=s;watch.Restart();}
     if(paused)return;
     bar.IsIndeterminate=v<0;bar.Value=Math.Max(0,Math.Min(1,v));
     string estimate=v>.02&&watch.Elapsed.TotalSeconds>3?"   ·   약 "+Engine.Time(watch.Elapsed.TotalSeconds*(1-v)/v)+" 남음":"";
     Status(stage+(v>0?"   ·   "+(int)(v*100)+"%"+estimate:""));
   }));};
   try{await Task.Run(()=>action(e));e.Check();Busy(false);complete();}
   catch(Exception ex){Busy(false);Error(ex);}
 }
 void CheckCuts(Job j,List<Cut> list){
   double end=0;foreach(var c in list.OrderBy(x=>x.A)){
     if(double.IsNaN(c.A)||double.IsNaN(c.B)||c.A<0||c.B>j.Seconds+.001||c.Length<.099)throw new Exception("구간의 시작과 끝을 확인해 주세요.");
     if(full&&c.A<end)throw new Exception("겹친 삭제 후보를 먼저 정리해 주세요.");end=c.B;
   }
 }
 async void StartTask(bool export){try{await RunTask(export);}catch(Exception ex){Error(ex);}}
 async Task RunTask(bool export){
    if(job==null){Import();return;}
    var o=Settings();var work=On("All")?jobs.ToList():new List<Job>{job};
    if(!export){
       if(work.Any(j=>j.Rows(full).Count>0)&&MessageBox.Show(w,"기존 구간을 새 분석 결과로 바꿀까요?","재분석",MessageBoxButton.YesNo)!=MessageBoxResult.Yes)return;
       var results=new Dictionary<Job,List<Cut>>();
       await Work(e=>{foreach(var j in work){e.Check();results[j]=e.Analyze(j,o);}},
         ()=>{foreach(var pair in results){var dest=pair.Key.Rows(full);dest.Clear();dest.AddRange(pair.Value);}ShowRows();Status(!full&&o.Focus==4?"BEST "+results.Values.Sum(x=>x.Count)+"편 추천 · 구간을 선택해 제목과 시작·끝을 확인하세요.":work.Count+"개 분석 완료 · "+(full?"체크된 구간이 삭제됩니다.":"체크된 구간만 저장합니다."));});
       return;
    }
    var tasks=work.ToDictionary(j=>j,j=>j.Rows(full).Where(x=>x.Use).OrderBy(x=>x.A).ToList());
    foreach(var j in work){
       CheckCuts(j,tasks[j]);if(!full&&j.Shorts.Count>0&&tasks[j].Count==0)throw new Exception(j.Name+" · 저장할 구간을 선택해 주세요.");
    }
    if(full&&work.Any(j=>tasks[j].Count==0)&&MessageBox.Show(w,"삭제 구간이 없는 원본은 전체 길이로 저장합니다. 계속할까요?","롱폼 내보내기",MessageBoxButton.YesNo)!=MessageBoxResult.Yes)return;
    bool auto=!full&&On("SendAfter");string approved=null;
    var uploads=new List<UploadItem>();
    if(auto){
      var store=new LocalVault(UploadRoot);var acct=store.Load<YtAccount>("account.dat");var settings=store.Load<UploadList>("queue.dat");
      if(String.IsNullOrEmpty(acct.Channel)||settings.Audience==0){MessageBox.Show(w,"YouTube 창에서 Google 계정과 아동용 여부를 설정한 뒤 다시 내보내세요.");UploadPanel();return;}
      if(settings.Mode=="예약 공개")UploadPlan.Publish(UploadPlan.Schedule(settings.Day,settings.Times,1)[0]);
      if(MessageBox.Show(w,acct.Name+" 채널에 이번에 내보내는 개별 숏폼을 모두 자동 전송할까요?\n"+settings.Mode+" · "+(settings.Audience==1?"아동용 아님":"아동용")+(settings.Mode=="예약 공개"?"\n"+settings.Day+"부터 한국 시간 "+settings.Times:"")+"\n편집 제목과 저장된 설명 양식, 공통 태그를 사용합니다. 모음 영상은 제외합니다.\nYouTube 서비스 약관과 저작권을 준수해야 합니다.","YouTube 자동 업로드",MessageBoxButton.YesNo,MessageBoxImage.Question,MessageBoxResult.No)!=MessageBoxResult.Yes)return;
      approved=acct.Channel+"|"+LocalVault.Encode(new{settings.Mode,settings.Day,settings.Times,settings.Template,settings.Tags,settings.Audience,settings.Notify});
      Flag("SendAfter").IsChecked=false;
    }
    bool shutdown=On("Shutdown");Flag("Shutdown").IsChecked=false;
    if(shutdown&&MessageBox.Show(w,"이번 내보내기가 성공하면 120초 뒤 Windows가 종료됩니다. 저장하지 않은 문서를 확인하세요. 종료를 예약할까요?","종료 확인",MessageBoxButton.YesNo,MessageBoxImage.Warning,MessageBoxResult.No)!=MessageBoxResult.Yes)shutdown=false;
    Directory.CreateDirectory(folder);var created=new Dictionary<Job,List<Cut>>();int total=0;
    await Work(e=>{
       int number=0;
       foreach(var j in work){
         e.Check();number++;
         string dir=Path.Combine(o.Folder,"BinCut_"+DateTime.Now.ToString("yyyyMMdd_HHmmss_fff")+"_"+number+"_"+Guid.NewGuid().ToString("N").Substring(0,5));
         Directory.CreateDirectory(dir);
         var list=tasks[j];
         if(!o.Full&&list.Count==0){list=e.Analyze(j,o);created[j]=list;}
         var clips=new List<string>();
         if(o.Full){clips.Add(e.Render(j,o,null,list,dir,1));}
         else{int index=0;foreach(var c in list){e.Check();clips.Add(e.Render(j,o,c,null,dir,++index));}if(o.Combine)e.Join(dir,clips);}
         if(!o.Full)Engine.Catalog(dir,j,o,list,clips);
         if(auto)for(int i=0;i<clips.Count;i++){
           string title=Engine.Heading(j,o,list[i]).Replace("|"," ").Trim();
           if(title=="")title=Path.GetFileNameWithoutExtension(j.Name);
           string suffix=clips.Count>1?" #"+(i+1):"";
           uploads.Add(new UploadItem{FileName=clips[i],Title=title.Substring(0,Math.Min(title.Length,100-suffix.Length))+suffix});
         }
         total+=clips.Count;
         File.WriteAllLines(Path.Combine(dir,"구간.txt"),new[]{j.Name,o.Full?"제외한 구간":"저장한 구간"}.Concat(list.Select(c=>Engine.Time(c.A)+" - "+Engine.Time(c.B)+"  "+c.Why)));
       }
    },()=>{
       foreach(var pair in created)pair.Key.Shorts=pair.Value;
       ShowRows();Library(true);bar.Value=1;Status(total+"편 저장 완료 · 작품을 두 번 클릭해 재생하세요.");
       if(auto)UploadPanel(uploads,shutdown,approved);else if(shutdown)Countdown();
    });
 }
 void Countdown(){deadline=DateTime.Now.AddSeconds(120);Btn("Cancel").IsEnabled=true;Btn("Cancel").Content="종료 취소";pending=true;Status("120초 후 PC 종료 예정");}
 bool pending;DateTime deadline;
 string UploadRoot{get{return Path.Combine(Data,"YouTube");}}
 void UploadPanel(List<UploadItem> clips=null,bool shutdown=false,string approved=null){
    if(busy||pending)return;
    Halt();Directory.CreateDirectory(UploadRoot);
    using(var guard=new FileStream(Path.Combine(UploadRoot,"queue.lock"),FileMode.OpenOrCreate,FileAccess.ReadWrite,FileShare.None)){
      var panel=new UploadWindow(w,UploadRoot,false,folder);
      panel.Show(clips,shutdown,approved);
      if(panel.PowerOff)Countdown();
    }
 }
 void Connect(){
   Click("Youtube",()=>UploadPanel());
   files=Get<ListBox>("Files");rows=Get<ListBox>("Cuts");movie=Get<MediaElement>("Movie");still=Get<Image>("Still");seek=Slider("Seek");bar=Get<ProgressBar>("Progress");
   var logoImage=new BitmapImage(new Uri(Path.Combine(Engine.Root,"bincut_icon.png")));w.Icon=Get<Image>("Brand").Source=Get<Image>("BigLogo").Source=logoImage;
   Label("PathLabel").Text=folder;
   Combo("Mic").SelectionChanged+=(s,e)=>{if(job!=null&&Combo("Mic").SelectedIndex>=0)job.Mic=Combo("Mic").SelectedIndex;};
   Click("Sample",Sample);Click("Import",Import);Click("Start",Import);Click("Inputs",()=>Library(false));Click("Outputs",()=>Library(true));
   Click("Short",()=>Mode(false));Click("Long",()=>Mode(true));Click("Save",()=>ProjectFile(true,false));Click("Open",()=>ProjectFile(false,false));Click("Preset",()=>ProjectFile(true,true));Click("Apply",()=>ProjectFile(false,true));
   Click("RemoveJob",()=>{if(outputs||job==null)return;jobs.Remove(job);Select(jobs.FirstOrDefault());Library(false);});
   Click("Browse",()=>{Directory.CreateDirectory(folder);Process.Start("explorer.exe",Engine.Q(folder));});
   Click("Folder",()=>{using(var d=new System.Windows.Forms.FolderBrowserDialog{SelectedPath=folder})if(d.ShowDialog()==System.Windows.Forms.DialogResult.OK){folder=d.SelectedPath;Label("PathLabel").Text=folder;Status(folder);if(outputs)Library(true);}});
   Click("Logo",()=>{var d=new OpenFileDialog{Filter="로고|*.png;*.jpg;*.jpeg;*.bmp"};if(d.ShowDialog(w)==true){logo=d.FileName;Btn("Logo").Content="로고 변경";Refresh();}});
   Click("ClearLogo",()=>{logo="";Btn("Logo").Content="로고 선택";Refresh();});
   Click("Srt",()=>{if(job==null)return;var d=new OpenFileDialog{Filter="UTF-8 자막|*.srt"};if(d.ShowDialog(w)==true){job.Srt=d.FileName;Combo("Caption").SelectedIndex=3;Status("자막 연결 · "+job.Srt);}});
   files.SelectionChanged+=(s,e)=>{var i=files.SelectedItem as ListBoxItem;if(i!=null&&!outputs&&job!=i.Tag)Select((Job)i.Tag);};
   files.MouseDoubleClick+=(s,e)=>{var item=files.SelectedItem as ListBoxItem;if(item!=null&&outputs)Process.Start(new ProcessStartInfo((string)item.Tag){UseShellExecute=true});};
   w.Drop+=(s,e)=>{if(!busy&&e.Data.GetDataPresent(DataFormats.FileDrop))Add((string[])e.Data.GetData(DataFormats.FileDrop));};
   rows.SelectionChanged+=(s,e)=>{var i=rows.SelectedItem as ListBoxItem;if(i==null)return;cut=(Cut)i.Tag;FillCut();Halt();seek.Value=cut.A;Refresh();};
   Get<Canvas>("Marks").SizeChanged+=(s,e)=>Stats();
   Box("Individual").TextChanged+=(s,e)=>{if(!updating&&cut!=null){cut.Title=Box("Individual").Text;Refresh();}};
   foreach(string n in new[]{"Badge","Credit","Title"})Box(n).TextChanged+=(s,e)=>Refresh();
   foreach(string n in new[]{"Zoom","X","Y"})Slider(n).ValueChanged+=(s,e)=>Refresh();
   foreach(string n in new[]{"Font","Accent"})Combo(n).SelectionChanged+=(s,e)=>Refresh();
   Flag("Top").Click+=(s,e)=>Refresh();
   Click("Manual",()=>{if(job==null)return;var c=new Cut{A=Math.Min(seek.Value,Math.Max(0,job.Seconds-.2)),Why="직접 지정"};c.B=Math.Min(job.Seconds,c.A+(full?5:Int("Length",10,300)));Current.Add(c);ShowRows();rows.SelectedIndex=rows.Items.Count-1;rows.ScrollIntoView(rows.SelectedItem);});
   Click("DeleteCut",()=>{if(cut!=null){Current.Remove(cut);ShowRows();}});
   Click("In",()=>Box("A").Text=Engine.N(seek.Value));Click("Out",()=>Box("B").Text=Engine.N(seek.Value));
   Click("Trim",()=>{if(cut==null)return;double a,b;if(!double.TryParse(Box("A").Text,out a)||!double.TryParse(Box("B").Text,out b))throw new Exception("시작과 끝은 초 단위로 입력하세요.");
      CheckCuts(job,new List<Cut>{new Cut{A=a,B=b}});int index=rows.SelectedIndex;cut.A=a;cut.B=b;ShowRows();rows.SelectedIndex=index;});
   Click("Play",()=>Play(false));Click("PlayCut",()=>Play(true));Click("Back",()=>seek.Value-=1);Click("Next",()=>seek.Value+=1);Click("Refresh",()=>{Halt();Refresh();});
   seek.ValueChanged+=(s,e)=>{Label("Time").Text=Engine.Time(seek.Value);if(!sync&&job!=null){movie.Position=TimeSpan.FromSeconds(seek.Value);if(!playing)Refresh();}};
   movie.MediaEnded+=(s,e)=>{Halt();seek.Value=0;Refresh();};
   movie.MediaFailed+=(s,e)=>{Halt();Status("Windows 재생 코덱 미지원 · 타임라인의 정지 미리보기와 내보내기는 사용할 수 있습니다.");Refresh();};
   timer.Tick+=(s,e)=>{
      if(pending){
        int left=(int)Math.Ceiling((deadline-DateTime.Now).TotalSeconds);Status(left+"초 뒤 PC 종료 예정 · 취소하려면 오른쪽 버튼을 누르세요.");
        if(left<=0){pending=false;try{Process.Start(new ProcessStartInfo(Path.Combine(Environment.SystemDirectory,"shutdown.exe"),"/s /t 0"){UseShellExecute=false,CreateNoWindow=true});}catch(Exception ex){Error(ex);}}
      }
      if(!playing)return;sync=true;seek.Value=movie.Position.TotalSeconds;sync=false;if(until>0&&seek.Value>=until){Halt();Refresh();}};timer.Start();
   Click("Analyze",()=>StartTask(false));Click("Export",()=>{if(!pending)StartTask(true);});
   Click("Cancel",()=>{if(pending){pending=false;Btn("Cancel").IsEnabled=false;Btn("Cancel").Content="취소";Status("종료 예약 취소 요청");}else if(busy)engine.Cancel();});
   Click("Pause",()=>{if(!busy)return;paused=!paused;if(paused)engine.Gate.Reset();else engine.Gate.Set();Btn("Pause").Content=paused?"계속":"다음 단계 대기";Status(paused?"현재 처리 단계가 끝나면 대기합니다.":"작업 재개");});
   w.Closing+=(s,e)=>{if(busy){e.Cancel=true;Status("진행 중인 작업을 먼저 취소하세요.");return;}if(preview!=null)preview.Cancel();movie.Close();timer.Stop();};
   Library(false);Mode(false);
 }
 [STAThread] static void Main(string[] args){
    var app=new Application();Thread.CurrentThread.CurrentCulture=System.Globalization.CultureInfo.InvariantCulture;
    try{
      if(args.Length==3&&args[0]=="--youtube-check"){new UploadWindow(null,Path.Combine(Path.GetDirectoryName(args[1]),"test-only"),true).Check(args[2],args[1]);return;}
      if(args.Length==1&&args[0]=="--youtube"){
         string root=Path.Combine(Data,"YouTube");Directory.CreateDirectory(root);
         using(var guard=new FileStream(Path.Combine(root,"queue.lock"),FileMode.OpenOrCreate,FileAccess.ReadWrite,FileShare.None)){
            var panel=new UploadWindow(null,root);panel.Show();
            if(panel.PowerOff)MessageBox.Show("전송 완료 · 간편 실행에서는 PC가 자동 종료되지 않습니다.");
         }
         return;
      }
      var ui=new App();
      using(var stream=Assembly.GetExecutingAssembly().GetManifestResourceStream("Studio.xaml"))ui.w=(Window)XamlReader.Load(stream);
      ui.Connect();var w=ui.w;w.Width=Math.Min(w.Width,SystemParameters.WorkArea.Width);w.Height=Math.Min(w.Height,SystemParameters.WorkArea.Height);
      if(args.Length>=2&&args[0]=="--check"){
        w.Width=1360;w.Height=850;w.ShowInTaskbar=false;w.Left=-20000;w.WindowStartupLocation=WindowStartupLocation.Manual;
        w.Loaded+=async (s,e)=>{
          try{
            if(args.Length>=3){
              var j=new Job{Source=Path.GetFullPath(args[2])};var eng=new Engine();eng.Probe(j);ui.jobs.Add(j);
              ui.Box("Title").Text="";
              j.Shorts=eng.Analyze(j,ui.Settings());ui.Select(j);ui.Library(false);
              Write(args[1]+".bincut",new Project{Jobs=ui.jobs,Settings=ui.Settings()});
              ui.Restore(Read<Project>(args[1]+".bincut").Settings,true);
              await Task.Delay(2800);
            }
            w.UpdateLayout();var bmp=new RenderTargetBitmap((int)w.ActualWidth,(int)w.ActualHeight,96,96,PixelFormats.Pbgra32);bmp.Render(w);
            var png=new PngBitmapEncoder();png.Frames.Add(BitmapFrame.Create(bmp));using(var f=File.Create(args[1]))png.Save(f);
          }catch(Exception ex){File.WriteAllText(args[1]+".log",ex.ToString());Environment.ExitCode=1;}finally{w.Close();}
        };
      }else if(args.Length>0)w.Loaded+=(s,e)=>ui.Add(args);
      app.Run(w);
    }catch(Exception ex){if(args.Length>=2&&args[0].EndsWith("check"))File.WriteAllText(args[1]+".log",ex.ToString());else MessageBox.Show(ex.ToString(),"BinCut Studio");Environment.ExitCode=1;}
 }
}
}





