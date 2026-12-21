using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Drawing;
using System.Globalization;
using System.IO;
using System.Linq;
using System.Text;
using System.Windows.Forms;

namespace ThatsMarooAutoEditor
{
    internal sealed partial class EditorForm
    {
        private readonly Button longButton = new Button();

        private Form LongDialog(string caption, int height)
        {
            Form box = new Form { Text = caption, ClientSize = new Size(474, height),
                StartPosition = FormStartPosition.CenterParent, FormBorderStyle = FormBorderStyle.FixedDialog,
                MinimizeBox = false, MaximizeBox = false, BackColor = BackColor, ForeColor = ForeColor,
                Font = new Font("Malgun Gothic", 10) };
            Button ok = new Button { Text = caption, DialogResult = DialogResult.OK,
                BackColor = Color.FromArgb(147,202,55), ForeColor = Color.Black, FlatStyle = FlatStyle.Flat };
            ok.SetBounds(252,height-58,202,40);
            Button cancel = new Button { Text = "취소", DialogResult = DialogResult.Cancel, FlatStyle = FlatStyle.Flat };
            cancel.SetBounds(20,height-58,112,40);
            box.Controls.AddRange(new Control[] { ok, cancel });
            box.CancelButton = cancel;
            return box;
        }

        private bool LongOptions(out int minimum, out bool quietOnly, out bool idle)
        {
            using (Form box = LongDialog("정지 구간 찾기", 280))
            {
                Label info = new Label { Text = "화면이 거의 멈춘 최소 시간(초)", AutoSize = true, Location = new Point(20,24) };
                NumericUpDown seconds = new NumericUpDown { Minimum=3, Maximum=120, Value=5, Location=new Point(345,21), Width=90 };
                CheckBox quiet = new CheckBox { Text = "소리가 작은 구간만 정리 (대화 보호)", Checked=true, AutoSize=true, Location=new Point(20,69) };
                Label note = new Label { Text="앞뒤로 1초씩 남깁니다. 분석 후 제외할 구간을 고르면\r\n원본 화면 비율로 한 편의 MP4를 저장합니다.", Location=new Point(20,110), Size=new Size(440,52) };
                CheckBox small = new CheckBox { Text = "작은 움직임 허용 (게임 대기 화면)", AutoSize=true, Location=new Point(20,107) };
                note.Top = 151;
                box.Controls.AddRange(new Control[] { info, seconds, quiet, small, note });
                bool accepted = box.ShowDialog(this) == DialogResult.OK;
                minimum = (int)seconds.Value;
                quietOnly = quiet.Checked;
                idle = small.Checked;
                return accepted;
            }
        }

        private static string RangeLabel(Highlight h)
        {
            return TimeSpan.FromSeconds(h.Start).ToString(@"hh\:mm\:ss") + "  –  " +
                TimeSpan.FromSeconds(h.Start+h.Duration).ToString(@"hh\:mm\:ss") + "     " + h.Duration + "초";
        }

        private List<Highlight> ReviewLong(List<Highlight> cuts)
        {
            using (Form box = LongDialog("선택 구간 빼고 저장", 410))
            {
                var list = new CheckedListBox { CheckOnClick=true, BackColor=BackColor, ForeColor=ForeColor };
                list.SetBounds(20,62,434,275);
                foreach (var cut in cuts) list.Items.Add(RangeLabel(cut),true);
                box.Controls.Add(new Label { Text="체크한 시간만 삭제합니다. 남기려면 체크를 해제하세요.", AutoSize=true, Location=new Point(20,22) });
                box.Controls.Add(list);
                if (box.ShowDialog(this) != DialogResult.OK) return new List<Highlight>();
                return list.CheckedIndices.Cast<int>().Select(i=>cuts[i]).ToList();
            }
        }

        private static bool SceneMoved(byte[] a, byte[] b, double mean, double fraction)
        {
            int total = 0, changed = 0;
            for (int i=0; i<a.Length; i++) {
                int delta = Math.Abs(a[i]-b[i]);
                total += delta;
                if (delta>12) changed++;
            }
            return total > a.Length*mean || changed > a.Length*fraction;
        }

        private List<Highlight> ScanLong(string source, double duration, int minimum, List<double> levels, bool idle = false)
        {
            var cuts = new List<Highlight>();
            string args = "-nostdin -v error -i " + Quote(source) +
                " -map 0:v:0 -an -vf fps=2,scale=96:54:flags=area,format=gray -f rawvideo pipe:1";
            using (var proc = Process.Start(NewProcessInfo(ffmpeg,args,true,true)))
            using (var reader = new BinaryReader(proc.StandardOutput.BaseStream))
            {
                var errors = proc.StandardError.ReadToEndAsync();
                byte[] previous = null, anchor = null;
                int frame = 0, begin = 0;
                while (true)
                {
                    byte[] pixels = reader.ReadBytes(96*54);
                    bool end = pixels.Length == 0;
                    if (!end && pixels.Length != 96*54) throw new IOException("화면 분석 데이터가 끊겼습니다.");
                    if (anchor == null) anchor = pixels;
                    bool moved = !end && previous != null &&
                        (SceneMoved(previous, pixels, idle ? 6 : 1.7, idle ? 0.10 : 0.025)
                        || SceneMoved(anchor, pixels, idle ? 10 : 4, idle ? 0.16 : 0.06));
                    bool audible = levels!=null && (frame/2>=levels.Count || levels[frame/2]>0.005);
                    if (end || moved || audible)
                    {
                        int start=(begin+1)/2, stop=frame/2;
                        if (stop-start>=minimum)
                            cuts.Add(new Highlight { Start=start+1, Duration=stop-start-2 });
                        begin=audible ? frame+1 : frame;
                        anchor=audible ? null : pixels;
                    }
                    if (end) break;
                    // Refresh the reference periodically as lighting changes in an idle scene.
                    if (idle && !audible && (frame-begin)%16 == 0) anchor = pixels;
                    previous=pixels;
                    if (frame%30==0) SetStatus("정지 화면 분석 중  ·  "+Math.Min(99,(int)(50.0*frame/duration))+"%");
                    frame++;
                }
                proc.WaitForExit();
                if (proc.ExitCode!=0 || frame<2) throw new IOException("화면 분석 실패\n"+errors.Result);
            }
            return cuts;
        }

        private void RenderLong(string source, string output, List<Highlight> cuts, bool audio)
        {
            Directory.CreateDirectory(output);
            string script=Path.Combine(output,"cuts.ffscript");
            string temp=Path.Combine(output,"long.partial.mp4");
            string remove=String.Join("+",cuts.Select(c=>"gte(t,"+c.Start+")*lt(t,"+(c.Start+c.Duration)+")"));
            string shift=String.Join("+",cuts.Select(c=>c.Duration+"*gte(T,"+(c.Start+c.Duration)+")"));
            string graph="[0:v:0]select='not("+remove+")',setpts='PTS-("+shift+")/TB',pad=ceil(iw/2)*2:ceil(ih/2)*2[v]";
            if (audio) graph+=";[0:a:0]aresample=48000:async=1:first_pts=0,asetnsamples=n=960:p=0,aselect='not("+remove+")',asetpts=N/SR/TB[a]";
            try
            {
                File.WriteAllText(script,graph,Encoding.ASCII);
                RunFfmpeg("-nostdin -v error -y -i "+Quote(source)+" -filter_complex_script "+Quote(script)+
                    " -map \"[v]\" "+(audio ? "-map \"[a]\" " : "-an ")+EncoderArgs().Replace(" -r 30","")+
                    " -movflags +faststart "+Quote(temp));
                File.WriteAllLines(Path.Combine(output,"제외한_원본_구간.txt"),cuts.Select(RangeLabel),Encoding.UTF8);
                File.Move(temp,Path.Combine(output,"BinCut_롱폼.mp4"));
            }
            finally { File.Delete(script); File.Delete(temp); }
        }

        private void ProcessLong(string source,string output,int minimum,bool quietOnly,bool idle)
        {
            try
            {
                double duration; bool audio;
                Probe(ffmpeg,source,out duration,out audio);
                SetStatus("롱폼 분석 중 · 소리 확인");
                var levels=audio && quietOnly ? AnalyzeAudio(ffmpeg,source,duration,false) : null;
                var cuts=ScanLong(source,duration,minimum,levels,idle);
                string message="조건에 맞는 정지 구간이 없습니다.";
                if (cuts.Count>0)
                {
                    cuts=(List<Highlight>)Invoke(new Func<List<Highlight>>(()=>ReviewLong(cuts)));
                    message="편집을 취소했습니다.";
                    if(cuts.Count>0)
                    {
                        SetStatus("롱폼 저장 중 · "+cuts.Count+"개 구간 제외");
                        RenderLong(source,output,cuts,audio);
                        message="롱폼 저장 완료 · "+cuts.Sum(c=>c.Duration)+"초 단축";
                    }
                }
                BeginInvoke(new MethodInvoker(delegate {
                    busy=false; progress.Visible=false; startButton.Enabled=longButton.Enabled=true;
                    statusLabel.Text=message;
                    if(cuts.Count>0) MessageBox.Show(this,message+"\n\n"+output,"BinCut");
                }));
            }
            catch(Exception ex) { BeginInvoke(new MethodInvoker(()=>Fail(ex.Message))); }
        }
    }
}
