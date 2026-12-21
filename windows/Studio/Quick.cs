using System;
using System.Collections.Generic;
using System.Linq;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Input;
using System.Windows.Media;
using System.IO;
using System.Diagnostics;
using System.Threading;
using System.Web.Script.Serialization;
namespace Studio{
 partial class UploadWindow {
   bool web;
   int page;
   string recent;
   Point origin;
   bool pressed;
   static string[] MP4(string dir){
     try{return Directory.GetFiles(dir,"*.mp4").Where(x=>!x.EndsWith(".partial.mp4",StringComparison.OrdinalIgnoreCase)&&!String.Equals(Path.GetFileName(x),"Mix.mp4",StringComparison.OrdinalIgnoreCase)).OrderBy(x=>x).ToArray();}
     catch{return new string[0];}
   }
   static IEnumerable<string> Folders(string parent){
     try{return Directory.GetDirectories(parent);}catch{return new string[0];}
   }
   public static string Latest(string custom=null){
      var desktop=Environment.GetFolderPath(Environment.SpecialFolder.DesktopDirectory);
      var video=Environment.GetFolderPath(Environment.SpecialFolder.MyVideos);
      var dirs=new List<string>();
      foreach(var root in new[]{desktop,Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.UserProfile),"OneDrive","Desktop"),video}){
         dirs.AddRange(Folders(root).Where(d=>File.Exists(Path.Combine(d,"영상목록.csv"))));
      }
      foreach(var root in new[]{custom,Path.Combine(video,"BinCut Studio")}.Where(x=>!String.IsNullOrWhiteSpace(x))){
        dirs.AddRange(Folders(root).Where(x=>Path.GetFileName(x).StartsWith("BinCut_")&&File.Exists(Path.Combine(x,"Short_01.mp4"))));
      }
      return dirs.Distinct().OrderByDescending(x=>Directory.GetLastWriteTimeUtc(x)).FirstOrDefault(x=>MP4(x).Length>0);
   }
   void LoadLatest(){
     if(recent==null){B("AddFolder").RaiseEvent(new RoutedEventArgs(Button.ClickEvent));return;}
     var paths=MP4(recent);
     if(paths.Length==0)throw new Exception("폴더가 변경되었습니다. 폴더 추가를 눌러주세요.");
     Sync();var add=Import(queue,paths);
     var group=new HashSet<string>(paths,StringComparer.OrdinalIgnoreCase);
     foreach(var item in queue.Items)item.Pick=!item.Done&&group.Contains(item.FileName);
     var first=Picks().FirstOrDefault();if(first!=null){grid.SelectedItem=first;grid.ScrollIntoView(first);}
     page=0;Update();Save();Say("현재 폴더에서 "+Picks().Count+"편 선택 · 전송 완료 영상은 제외했습니다.");
   }
   static Brush BrushOf(string hex){return (Brush)new BrushConverter().ConvertFromString(hex);}
   void FitTitle(){
      if(grid.ActualWidth<100)return;
      double rest=grid.Columns.Where((c,i)=>i!=1&&c.Visibility==Visibility.Visible).Sum(c=>c.Width.Value);
      grid.Columns[1].Width=new DataGridLength(Math.Max(175,grid.ActualWidth-rest-20));
   }
   void ModeTab(bool manual){
     web=manual;
     C<StackPanel>("Simple").Visibility=web?Visibility.Visible:Visibility.Collapsed;
     C<StackPanel>("Advanced").Visibility=web?Visibility.Collapsed:Visibility.Visible;
     foreach(var n in new[]{"Auto","Web"}){
        bool selected=web==(n=="Web");B(n).Background=BrushOf(selected?"#BBF565":"#2C333A");B(n).Foreground=BrushOf(selected?"#12180C":"#F0F5FA");
     }
     grid.Columns[2].Visibility=!web&&C<ComboBox>("Mode").SelectedIndex==1?Visibility.Visible:Visibility.Collapsed;
     grid.Columns[4].Visibility=web?Visibility.Collapsed:Visibility.Visible;
     FitTitle();
     B("Cancel").Visibility=web&&!busy?Visibility.Collapsed:Visibility.Visible;
     B("Begin").Content=web?"YouTube Studio 열기   ↗":"선택 영상 업로드  ↗";
     if(web)Say("Google Cloud 설정 없이 사용합니다. 체크한 영상만 최대 15개씩 드래그하세요.");
     else Say("공개 방식을 고르고 시청자층을 확인하세요. 실제 전송 전 한 번 더 확인합니다.");
     Info();
   }
   public static List<UploadItem> Group(List<UploadItem> selected,int page){return selected.Skip(page*15).Take(15).ToList();}
   void GroupInfo(){
      if(B("ConnectNow")==null)return;
      B("ConnectNow").Content=String.IsNullOrEmpty(yt.Account.Channel)?"Google 연결 시작":"✓  "+yt.Account.Name+"   ·   연결됨";
      var sel=Picks();int pages=Math.Max(1,(sel.Count+14)/15);page=Math.Min(page,pages-1);
      var g=Group(sel,page);
      B("Prev").IsEnabled=page>0;B("Next").IsEnabled=page<pages-1;
      L("GroupTitle").Text=sel.Count==0?"먼저 영상을 추가하세요.":(page+1)+" / "+pages+" 묶음     ·     선택 순서 "+(page*15+1)+"~"+(page*15+g.Count);
      L("DragLabel").Text=g.Count==0?"영상 선택 대기":g.Count+"편 한 번에 옮기기";
      C<Border>("Drag").ToolTip=String.Join("\n",g.Select(x=>x.Name));
   }
   void Page(int delta){
      page+=delta;GroupInfo();var first=Group(Picks(),page).FirstOrDefault();if(first!=null){grid.SelectedItem=first;grid.ScrollIntoView(first);}
   }
   void DragBatch(){
      var g=Group(Picks(),page);if(g.Count==0){Say("먼저 영상을 체크하세요.");return;}
      if(g.Any(x=>!File.Exists(x.FileName)||!String.IsNullOrEmpty(x.Session))){Say("파일 위치를 확인하고 전송 중인 항목을 제외하세요.");return;}
      var paths=g.Select(x=>Path.GetFullPath(x.FileName)).ToArray();
      var data=new DataObject(DataFormats.FileDrop,paths);
      DragDrop.DoDragDrop(C<Border>("Drag"),data,DragDropEffects.Copy);
      Say("Studio 창에서 파일 목록을 확인한 뒤 다음 묶음으로 이동하세요.");
   }
   void Preset(int count){
      C<ComboBox>("Mode").SelectedIndex=1;
      TBox("Day").Text=UploadPlan.Korea.AddDays(1).ToString("yyyy-MM-dd");
      TBox("Times").Text=new[]{"","18:00","12:00, 18:00","12:00, 18:00, 22:00"}[count];
      if(Picks().Count>0)Plan();else{Sync();Save();Say("하루 "+count+"편으로 설정했습니다. 영상을 추가하면 전송 전에 자동 배정됩니다.");}
   }
   public static IEnumerable<string> Credentials(){
      var profile=Environment.GetFolderPath(Environment.SpecialFolder.UserProfile);
      foreach(var dir in new[]{Path.Combine(profile,"Downloads"),Environment.GetFolderPath(Environment.SpecialFolder.DesktopDirectory),Path.Combine(profile,"OneDrive","Desktop")}.Distinct(StringComparer.OrdinalIgnoreCase)){
         string[] files;try{files=Directory.GetFiles(dir,"client_secret*.json");}catch{continue;}
         foreach(var path in files){
            bool valid=false;
            try{if(new FileInfo(path).Length>65536)continue;
                var data=new JavaScriptSerializer().Deserialize<Dictionary<string,object>>(File.ReadAllText(path));valid=data!=null&&data.ContainsKey("installed");
            }catch{}
            if(valid)yield return path;
         }
      }
   }
   void Guide(){
      ModeTab(false);
      var box=new Window{Owner=win,WindowStartupLocation=WindowStartupLocation.CenterOwner,Title="Google 연결 도우미",Width=535,Height=575,Background=BrushOf("#171B21"),Foreground=Brushes.White,ResizeMode=ResizeMode.NoResize};
      var pane=new StackPanel{Margin=new Thickness(24)};box.Content=new ScrollViewer{Content=pane,VerticalScrollBarVisibility=ScrollBarVisibility.Auto};
      Action<string,int> line=(s,size)=>pane.Children.Add(new TextBlock{Text=s,TextWrapping=TextWrapping.Wrap,FontSize=size,Foreground=size>16?BrushOf("#BDF96B"):BrushOf("#D1D8DE"),Margin=new Thickness(3,6,3,6)});
      Action<string,Action> button=(s,click)=>{var b=new Button{Content=s,Style=(Style)win.FindResource(typeof(Button)),HorizontalContentAlignment=HorizontalAlignment.Left};b.Click+=(a,e)=>{try{click();}catch(Exception ex){MessageBox.Show(box,ex.Message);}};pane.Children.Add(b);};
      line("처음 한 번만 설정하세요",21);
      line("이미 연결 파일을 받았다면 4단계부터 시작하세요. 모든 단계에서 같은 Google Cloud 프로젝트를 사용하세요.",13);
      button("1    YouTube Data API v3 열기   ↗",()=>Open("https://console.cloud.google.com/apis/library/youtube.googleapis.com"));
      line("프로젝트를 선택하거나 만든 다음 ‘사용’을 누르세요.",13);
      button("2    Google 인증 설정 열기   ↗",()=>Open("https://console.cloud.google.com/auth/audience"));
      line("처음이라면 앱 이름과 이메일을 입력하세요. 외부 테스트 상태라면 업로드할 Google 계정을 테스트 사용자로 추가하세요.",13);
      button("3    데스크톱 앱 만들기   ↗",()=>Open("https://console.cloud.google.com/auth/clients"));
      line("클라이언트 만들기 → 데스크톱 앱 → 만들기 → JSON 다운로드. 파일 이름을 그대로 두세요.",13);
      button("4    다운로드한 연결 파일 자동 찾기",()=>{var files=Credentials().OrderByDescending(File.GetLastWriteTimeUtc).ToList();
         if(files.Count==0){MessageBox.Show(box,"다운로드 폴더와 바탕화면에서 데스크톱 앱용 JSON을 찾지 못했습니다. 아래 ‘직접 선택’을 사용하세요.");return;}
         string file=files[0];if(MessageBox.Show(box,"이 연결 파일로 로그인할까요?\n"+file+"\n본인이 만든 프로젝트인지 확인하세요.","Google 연결",MessageBoxButton.YesNo,MessageBoxImage.Question,MessageBoxResult.No)==MessageBoxResult.Yes){box.Close();StartLogin(file);}});
      button("JSON 파일 직접 선택",()=>{box.Close();Login();});
      line("로그인 후 브라우저에서 채널을 선택하세요. 연결 파일은 공유하지 마세요.",12);box.ShowDialog();
   }
   void Quick(string sourceFolder){
      grid.SizeChanged+=(s,e)=>FitTitle();
      recent=Latest(sourceFolder);
      if(recent!=null){B("Recent").Content="＋ 최근 쇼츠 "+MP4(recent).Length+"편";B("Recent").ToolTip=recent;L("Hint").Text=Path.GetFileName(recent);}
      else B("Recent").Content="쇼츠 폴더 선택";
      Bind("Recent",LoadLatest);Bind("Best",PickBest);
      Bind("Web",()=>ModeTab(true));Bind("Auto",()=>ModeTab(false));
      Bind("ConnectNow",Guide);Bind("OpenWeb",()=>Open("https://studio.youtube.com/"));
      Bind("One",()=>Preset(1));Bind("Two",()=>Preset(2));Bind("Three",()=>Preset(3));
      Bind("Prev",()=>Page(-1));Bind("Next",()=>Page(1));
      Bind("CopyTitle",()=>{if(current!=null){Clipboard.SetText(current.Title??"");Say("제목 복사 완료");}});
      Bind("CopyDesc",()=>{if(current!=null){Clipboard.SetText(current.Description??"");Say("설명 복사 완료");}});
      var drag=C<Border>("Drag");
      drag.MouseLeftButtonDown+=(s,e)=>{origin=e.GetPosition(drag);pressed=true;};
      drag.MouseLeftButtonUp+=(s,e)=>pressed=false;
      drag.MouseMove+=(s,e)=>{if(pressed&&e.LeftButton==MouseButtonState.Pressed&&(origin-e.GetPosition(drag)).Length>5){pressed=false;try{DragBatch();}catch(Exception ex){Warn(ex);}}};
      ModeTab(String.IsNullOrEmpty(yt.Account.Channel));
   }
 }
}


