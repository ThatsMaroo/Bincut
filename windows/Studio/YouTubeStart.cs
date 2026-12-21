using System;
using System.Diagnostics;
using System.IO;
using System.Windows.Forms;
class YouTubeStart {
    [STAThread] static void Main(){
        try{
            string dir=AppDomain.CurrentDomain.BaseDirectory;
            Process.Start(new ProcessStartInfo(Path.Combine(dir,"BinCut Studio.exe"),"--youtube"){WorkingDirectory=dir,UseShellExecute=false});
        }catch(Exception ex){MessageBox.Show("압축을 모두 풀고 BinCut Studio.exe와 같은 폴더에서 실행하세요.\n"+ex.Message);}
    }
}
