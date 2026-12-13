using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Globalization;
using System.IO;
using System.Linq;
using System.Runtime.InteropServices;
using System.Text;
using System.Text.RegularExpressions;
using System.Threading;
using System.Windows.Forms;

namespace ThatsMarooAutoEditor
{
    internal sealed class Highlight
    {
        public int Start;
        public int Duration;
        public double Score;
    }

    internal sealed partial class EditorForm : Form
    {
        private const int SampleRate = 8000;
        private const string BundledFfmpeg = @"C:\Program Files\Live2D Cubism 5.3\tools\ffmpeg\ffmpeg.exe";
        private readonly TextBox sourceBox = new TextBox();
        private readonly TextBox outputBox = new TextBox();
        private readonly TextBox titleBox = new TextBox();
        private readonly TextBox watermarkBox = new TextBox();
        private readonly NumericUpDown countBox = new NumericUpDown();
        private readonly NumericUpDown clipLengthBox = new NumericUpDown();
        private readonly ComboBox speechModeBox = new ComboBox();
        private readonly Button startButton = new Button();
        private readonly Label statusLabel = new Label();
        private readonly ProgressBar progress = new ProgressBar();
        private string ffmpeg;
        private string videoEncoder = "h264_mf";
        private string audioEncoder = "aac";
        private bool busy;

        public EditorForm()
        {
            Text = "BinCut | 자동 영상 편집";
            StartPosition = FormStartPosition.CenterScreen;
            ClientSize = new Size(860, 590);
            MinimumSize = new Size(820, 560);
            BackColor = Color.FromArgb(17, 19, 21);
            ForeColor = Color.FromArgb(238, 241, 242);
            Font = new Font("Segoe UI", 9F, FontStyle.Regular);
            try { this.Icon = System.Drawing.Icon.ExtractAssociatedIcon(Application.ExecutablePath); }
            catch { }
            BuildUi();
            ffmpeg = FindFfmpeg();
            if (ffmpeg == null)
                statusLabel.Text = "FFmpeg를 찾지 못했습니다.";
            else
                CheckEncoders();
        }

        private void BuildUi()
        {
            Panel header = new Panel();
            header.Location = new Point(0, 0);
            header.Size = new Size(860, 116);
            header.BackColor = Color.FromArgb(24, 27, 29);
            Controls.Add(header);

            Panel accent = new Panel();
            accent.Location = new Point(0, 0);
            accent.Size = new Size(6, 116);
            accent.BackColor = Color.FromArgb(118, 185, 0);
            header.Controls.Add(accent);

            Label eyebrow = new Label();
            eyebrow.Text = "BINCUT  /  CREATOR STUDIO";
            eyebrow.Font = new Font("Segoe UI", 8.5F, FontStyle.Bold);
            eyebrow.ForeColor = Color.FromArgb(147, 202, 55);
            eyebrow.Location = new Point(28, 17);
            eyebrow.Size = new Size(500, 20);
            header.Controls.Add(eyebrow);

            Label title = new Label();
            title.Text = "BinCut 자동 편집";
            title.Font = new Font("Malgun Gothic", 22F, FontStyle.Bold);
            title.ForeColor = Color.White;
            title.Location = new Point(25, 37);
            title.Size = new Size(500, 40);
            header.Controls.Add(title);

            Label intro = new Label();
            intro.Text = "숏폼 하이라이트를 만들거나 롱폼에서 멈춘 구간을 정리하세요.";
            intro.ForeColor = Color.FromArgb(166, 174, 177);
            intro.Location = new Point(29, 79);
            intro.Size = new Size(600, 24);
            header.Controls.Add(intro);

            Label badge = new Label();
            badge.Text = "SHORTS  /  LONG FORM";
            badge.Font = new Font("Segoe UI", 8F, FontStyle.Bold);
            badge.ForeColor = Color.FromArgb(147, 202, 55);
            badge.BackColor = Color.FromArgb(35, 44, 25);
            badge.TextAlign = ContentAlignment.MiddleCenter;
            badge.Location = new Point(672, 42);
            badge.Size = new Size(150, 30);
            header.Controls.Add(badge);

            Panel fileCard = CreateCard("01   미디어 소스", 22, 132, 816, 154);
            AddPathRow(fileCard, "원본 영상", sourceBox, "찾아보기", 45, BrowseInput);
            sourceBox.AllowDrop = true;
            sourceBox.DragEnter += delegate(object sender, DragEventArgs args)
            {
                if (args.Data.GetDataPresent(DataFormats.FileDrop)) args.Effect = DragDropEffects.Copy;
            };
            sourceBox.DragDrop += delegate(object sender, DragEventArgs args)
            {
                string[] files = args.Data.GetData(DataFormats.FileDrop) as string[];
                if (files != null && files.Length > 0) sourceBox.Text = files[0];
            };
            AddPathRow(fileCard, "저장 위치", outputBox, "폴더 선택", 96, BrowseOutput);
            outputBox.Text = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.MyVideos), "BinCut");

            Panel settings = CreateCard("02   숏폼 설정", 22, 300, 816, 174);
            Label countLabel = MakeLabel("숏폼 개수", 22, 48, 80, 25);
            settings.Controls.Add(countLabel);
            StyleNumeric(countBox, 22, 76, 80, 38);
            countBox.Minimum = 1;
            countBox.Maximum = 30;
            countBox.Value = 5;
            settings.Controls.Add(countBox);

            Label lengthLabel = MakeLabel("클립 길이 (초)", 112, 48, 110, 25);
            settings.Controls.Add(lengthLabel);
            StyleNumeric(clipLengthBox, 112, 76, 110, 38);
            clipLengthBox.Minimum = 10;
            clipLengthBox.Maximum = 300;
            clipLengthBox.Increment = 5;
            clipLengthBox.Value = 15;
            settings.Controls.Add(clipLengthBox);

            Label modeLabel = MakeLabel("하이라이트 기준", 240, 48, 155, 25);
            settings.Controls.Add(modeLabel);
            speechModeBox.Location = new Point(240, 76);
            speechModeBox.Size = new Size(175, 38);
            speechModeBox.DropDownStyle = ComboBoxStyle.DropDownList;
            speechModeBox.Items.Add("전체 활동 장면");
            speechModeBox.Items.Add("음성 구간 우선");
            speechModeBox.SelectedIndex = 0;
            speechModeBox.BackColor = Color.FromArgb(18, 21, 23);
            speechModeBox.ForeColor = Color.FromArgb(241, 244, 245);
            speechModeBox.FlatStyle = FlatStyle.Flat;
            speechModeBox.Font = new Font("Segoe UI", 9.5F, FontStyle.Regular);
            settings.Controls.Add(speechModeBox);

            Label captionLabel = MakeLabel("숏폼 제목", 435, 48, 110, 25);
            settings.Controls.Add(captionLabel);
            titleBox.Text = "오늘의 하이라이트";
            StyleTextBox(titleBox, 435, 76, 360, 38);
            settings.Controls.Add(titleBox);

            Label watermarkLabel = MakeLabel("영상 네임태그", 22, 131, 86, 25);
            settings.Controls.Add(watermarkLabel);
            watermarkBox.Text = "@thatsmaroo";
            StyleTextBox(watermarkBox, 112, 124, 340, 36);
            settings.Controls.Add(watermarkBox);

            Label format = new Label();
            format.Text = "10초~5분 직접 설정  ·  하단에 흐린 B 로고";
            format.ForeColor = Color.FromArgb(147, 202, 55);
            format.Location = new Point(470, 129);
            format.Size = new Size(325, 28);
            settings.Controls.Add(format);

            startButton.Text = "숏폼 만들기";
            startButton.Font = new Font("Malgun Gothic", 11F, FontStyle.Bold);
            startButton.BackColor = Color.FromArgb(118, 185, 0);
            startButton.ForeColor = Color.FromArgb(16, 19, 19);
            startButton.FlatStyle = FlatStyle.Flat;
            startButton.FlatAppearance.BorderSize = 0;
            startButton.FlatAppearance.MouseOverBackColor = Color.FromArgb(140, 211, 22);
            startButton.Cursor = Cursors.Hand;
            startButton.Location = new Point(22, 493);
            startButton.Size = new Size(225, 48);
            startButton.Click += StartEditing;
            Controls.Add(startButton);
            longButton.Text = "롱폼 정리";
            longButton.SetBounds(259, 493, 158, 48);
            longButton.Font = startButton.Font;
            longButton.FlatStyle = FlatStyle.Flat;
            longButton.ForeColor = Color.FromArgb(166, 221, 70);
            longButton.Cursor = Cursors.Hand;
            longButton.Click += StartEditing;
            Controls.Add(longButton);

            statusLabel.Text = "FFmpeg 확인 중...";
            statusLabel.Location = new Point(432, 493);
            statusLabel.Size = new Size(399, 48);
            statusLabel.TextAlign = ContentAlignment.MiddleLeft;
            statusLabel.ForeColor = Color.FromArgb(190, 198, 201);
            Controls.Add(statusLabel);

            progress.Location = new Point(22, 551);
            progress.Size = new Size(816, 7);
            progress.Visible = false;
            progress.BackColor = Color.FromArgb(36, 40, 42);
            progress.ForeColor = Color.FromArgb(118, 185, 0);
            Controls.Add(progress);

            Label foot = new Label();
            foot.Text = "원본은 보존됩니다. 결과는 선택한 폴더 안에 새 프로젝트 폴더로 저장됩니다.";
            foot.Location = new Point(22, 562);
            foot.Size = new Size(816, 20);
            foot.ForeColor = Color.FromArgb(122, 132, 135);
            Controls.Add(foot);
        }

        [DllImport("dwmapi.dll")]
        private static extern int DwmSetWindowAttribute(IntPtr hwnd, int attribute, ref int value, int valueSize);

        protected override void OnHandleCreated(EventArgs e)
        {
            base.OnHandleCreated(e);
            try
            {
                int dark = 1;
                int caption = ColorTranslator.ToWin32(Color.FromArgb(24, 27, 29));
                int text = ColorTranslator.ToWin32(Color.FromArgb(238, 241, 242));
                int border = ColorTranslator.ToWin32(Color.FromArgb(44, 50, 52));
                DwmSetWindowAttribute(Handle, 20, ref dark, sizeof(int));
                DwmSetWindowAttribute(Handle, 35, ref caption, sizeof(int));
                DwmSetWindowAttribute(Handle, 36, ref text, sizeof(int));
                DwmSetWindowAttribute(Handle, 34, ref border, sizeof(int));
            }
            catch { }
        }

        private Panel CreateCard(string caption, int x, int y, int width, int height)
        {
            Panel panel = new Panel();
            panel.Location = new Point(x, y);
            panel.Size = new Size(width, height);
            panel.BackColor = Color.FromArgb(27, 31, 33);
            panel.BorderStyle = BorderStyle.FixedSingle;
            Controls.Add(panel);
            Label label = new Label();
            label.Text = caption;
            label.Font = new Font("Malgun Gothic", 10F, FontStyle.Bold);
            label.ForeColor = Color.FromArgb(240, 243, 244);
            label.Location = new Point(20, 11);
            label.Size = new Size(width - 40, 27);
            panel.Controls.Add(label);
            return panel;
        }

        private Label MakeLabel(string text, int x, int y, int width, int height)
        {
            Label label = new Label();
            label.Text = text;
            label.Location = new Point(x, y);
            label.Size = new Size(width, height);
            label.ForeColor = Color.FromArgb(176, 184, 187);
            return label;
        }

        private void StyleTextBox(TextBox box, int x, int y, int width, int height)
        {
            box.Location = new Point(x, y);
            box.Size = new Size(width, height);
            box.BackColor = Color.FromArgb(18, 21, 23);
            box.ForeColor = Color.FromArgb(241, 244, 245);
            box.BorderStyle = BorderStyle.FixedSingle;
            box.Font = new Font("Segoe UI", 10F, FontStyle.Regular);
        }

        private void StyleNumeric(NumericUpDown box, int x, int y, int width, int height)
        {
            box.Location = new Point(x, y);
            box.Size = new Size(width, height);
            box.BackColor = Color.FromArgb(18, 21, 23);
            box.ForeColor = Color.FromArgb(241, 244, 245);
            box.BorderStyle = BorderStyle.FixedSingle;
            box.Font = new Font("Segoe UI", 11F, FontStyle.Bold);
        }

        private void AddPathRow(Control parent, string caption, TextBox box, string buttonText, int top, EventHandler handler)
        {
            Label label = new Label();
            label.Text = caption;
            label.Location = new Point(16, top + 4);
            label.Size = new Size(80, 25);
            parent.Controls.Add(label);
            box.Location = new Point(120, top);
            box.Size = new Size(535, 34);
            box.BackColor = Color.FromArgb(18, 21, 23);
            box.ForeColor = Color.FromArgb(241, 244, 245);
            box.BorderStyle = BorderStyle.FixedSingle;
            box.Font = new Font("Segoe UI", 9.5F, FontStyle.Regular);
            parent.Controls.Add(box);
            Button button = new Button();
            button.Text = buttonText;
            button.Location = new Point(670, top - 1);
            button.Size = new Size(120, 36);
            button.BackColor = Color.FromArgb(39, 45, 47);
            button.ForeColor = Color.FromArgb(226, 231, 233);
            button.FlatStyle = FlatStyle.Flat;
            button.FlatAppearance.BorderColor = Color.FromArgb(64, 73, 76);
            button.FlatAppearance.MouseOverBackColor = Color.FromArgb(52, 61, 63);
            button.Cursor = Cursors.Hand;
            button.Click += handler;
            parent.Controls.Add(button);
        }

        private static string FindFfmpeg()
        {
            string beside = Path.Combine(AppDomain.CurrentDomain.BaseDirectory, "ffmpeg.exe");
            if (File.Exists(beside)) return beside;
            string inSubfolder = Path.Combine(AppDomain.CurrentDomain.BaseDirectory, "ffmpeg", "ffmpeg.exe");
            if (File.Exists(inSubfolder)) return inSubfolder;
            string onPath = FindOnPath("ffmpeg.exe");
            if (onPath != null) return onPath;
            if (File.Exists(BundledFfmpeg)) return BundledFfmpeg;
            return null;
        }

        private static string FindOnPath(string fileName)
        {
            string path = Environment.GetEnvironmentVariable("PATH") ?? "";
            foreach (string directory in path.Split(Path.PathSeparator))
            {
                try
                {
                    string candidate = Path.Combine(directory.Trim('"'), fileName);
                    if (File.Exists(candidate)) return candidate;
                }
                catch { }
            }
            return null;
        }

        private void CheckEncoders()
        {
            try
            {
                string listing = RunCapture(ffmpeg, "-hide_banner -encoders", 20000);
                if (listing.Contains("h264_mf")) videoEncoder = "h264_mf";
                else if (listing.Contains("libx264")) videoEncoder = "libx264";
                else throw new InvalidOperationException("H.264 인코더를 찾지 못했습니다.");
                if (listing.Contains("aac")) audioEncoder = "aac";
                else if (listing.Contains("aac_mf")) audioEncoder = "aac_mf";
                statusLabel.Text = "준비 완료 · 영상 파일을 선택하세요";
            }
            catch (Exception ex)
            {
                ffmpeg = null;
                statusLabel.Text = "FFmpeg 확인 실패: " + ex.Message;
            }
        }

        private void BrowseInput(object sender, EventArgs e)
        {
            using (OpenFileDialog dialog = new OpenFileDialog())
            {
                dialog.Title = "편집할 원본 영상 선택";
                dialog.Filter = "영상 파일|*.mp4;*.mov;*.mkv;*.avi;*.m4v|모든 파일|*.*";
                if (dialog.ShowDialog(this) == DialogResult.OK) sourceBox.Text = dialog.FileName;
            }
        }

        private void BrowseOutput(object sender, EventArgs e)
        {
            using (FolderBrowserDialog dialog = new FolderBrowserDialog())
            {
                dialog.Description = "결과를 저장할 폴더 선택";
                if (dialog.ShowDialog(this) == DialogResult.OK) outputBox.Text = dialog.SelectedPath;
            }
        }

        private void StartEditing(object sender, EventArgs e)
        {
            if (busy) return;
            string source = sourceBox.Text.Trim();
            if (!File.Exists(source))
            {
                MessageBox.Show(this, "편집할 영상 파일을 선택해 주세요.", "원본 영상", MessageBoxButtons.OK, MessageBoxIcon.Warning);
                return;
            }
            if (ffmpeg == null)
            {
                MessageBox.Show(this, "FFmpeg를 찾지 못했습니다. FFmpeg를 설치하거나 PATH에 등록해 주세요.", "FFmpeg", MessageBoxButtons.OK, MessageBoxIcon.Error);
                return;
            }
            string root = outputBox.Text.Trim();
            if (root.Length == 0)
            {
                MessageBox.Show(this, "결과 저장 위치를 선택해 주세요.", "저장 위치", MessageBoxButtons.OK, MessageBoxIcon.Warning);
                return;
            }
            bool longForm = sender == longButton;
            int minimum = 5;
            bool quietOnly = true;
            bool idle = false;
            if (longForm && !LongOptions(out minimum, out quietOnly, out idle)) return;
            int count = Decimal.ToInt32(countBox.Value);
            int clipLength = Decimal.ToInt32(clipLengthBox.Value);
            bool speechFocus = speechModeBox.SelectedIndex == 1;
            string prefix = titleBox.Text.Trim();
            if (prefix.Length == 0) prefix = "하이라이트";
            string watermark = watermarkBox.Text.Trim();

            string output = Path.Combine(root, Path.GetFileNameWithoutExtension(source) + "_편집결과_" + DateTime.Now.ToString("yyyyMMdd_HHmmss", CultureInfo.InvariantCulture));
            try { if (!longForm) Directory.CreateDirectory(output); }
            catch (Exception ex)
            {
                MessageBox.Show(this, ex.Message, "저장 위치", MessageBoxButtons.OK, MessageBoxIcon.Error);
                return;
            }
            busy = true;
            longButton.Enabled = false;
            startButton.Enabled = false;
            progress.Style = ProgressBarStyle.Marquee;
            progress.MarqueeAnimationSpeed = 18;
            progress.Visible = true;
            statusLabel.Text = speechFocus ? "음성 구간 분석을 시작합니다..." : "음향 활동 분석을 시작합니다...";
            if (longForm) statusLabel.Text = "롱폼 분석 준비 중…";
            Thread worker = new Thread(delegate() {
                if (longForm) ProcessLong(source, output, minimum, quietOnly, idle);
                else ProcessVideo(source, output, count, prefix, watermark, clipLength, speechFocus);
            });
            worker.IsBackground = true;
            worker.Start();
        }

        private void ProcessVideo(string source, string output, int count, string titlePrefix, string watermark, int clipLength, bool speechFocus)
        {
            try
            {
                double mediaDuration;
                bool hasAudio;
                Probe(ffmpeg, source, out mediaDuration, out hasAudio);
                if (mediaDuration < 10) throw new InvalidOperationException("숏폼을 만들려면 원본 영상이 10초 이상이어야 합니다.");

                List<double> levels = new List<double>();
                if (hasAudio)
                {
                    SetStatus(speechFocus ? "음성 대역 분석 중... 영상 길이에 따라 시간이 걸릴 수 있습니다." : "음향 활동 분석 중... 영상 길이에 따라 시간이 걸릴 수 있습니다.");
                    levels = AnalyzeAudio(ffmpeg, source, mediaDuration, speechFocus);
                    if (speechFocus && levels.Max() < 0.002)
                    {
                        SetStatus("뚜렷한 음성 구간이 없어 전체 음향 기준으로 전환합니다.");
                        levels = AnalyzeAudio(ffmpeg, source, mediaDuration, false);
                    }
                }
                List<Highlight> clips = ChooseHighlights(levels, mediaDuration, count, clipLength);
                if (clips.Count == 0) throw new InvalidOperationException("편집할 구간을 찾지 못했습니다.");

                List<string> rendered = new List<string>();
                for (int i = 0; i < clips.Count; i++)
                {
                    Highlight clip = clips[i];
                    string title = titlePrefix + " #" + (i + 1).ToString("00", CultureInfo.InvariantCulture);
                    string name = "숏폼_" + (i + 1).ToString("00", CultureInfo.InvariantCulture) + "_" +
                        (clip.Start / 60).ToString("00", CultureInfo.InvariantCulture) + "분" +
                        (clip.Start % 60).ToString("00", CultureInfo.InvariantCulture) + "초.mp4";
                    string destination = Path.Combine(output, name);
                    SetStatus("숏폼 렌더링 중... " + (i + 1) + "/" + clips.Count);
                    RenderShort(source, destination, clip, title, watermark);
                    rendered.Add(destination);
                }

                SetStatus("숏폼 모음 영상을 만드는 중...");
                string compilation = MakeCompilation(output, rendered);
                WriteManifest(output, source, mediaDuration, clips, rendered, compilation, speechFocus, clipLength);
                BeginInvoke(new MethodInvoker(delegate() { Complete(output, clips.Count); }));
            }
            catch (Exception ex)
            {
                string message = ex.Message;
                try { BeginInvoke(new MethodInvoker(delegate() { Fail(message); })); }
                catch { }
            }
        }

        private void RenderShort(string source, string destination, Highlight clip, string title, string watermark)
        {
            string overlayImage = Path.ChangeExtension(destination, ".overlay.png");
            CreateOverlayImage(overlayImage, title, watermark);
            string filter = "[0:v]fps=30,split=2[bg][fg];" +
                "[bg]scale=1080:1920:force_original_aspect_ratio=increase,crop=1080:1920,gblur=sigma=24[bg2];" +
                "[fg]scale=1080:608:force_original_aspect_ratio=decrease,pad=1080:608:(ow-iw)/2:(oh-ih)/2:color=black[fg2];" +
                "[bg2][fg2]overlay=0:656[base];" +
                "[base][1:v]overlay=0:0,format=yuv420p[outv]";
            string args = "-hide_banner -loglevel error -y -ss " + clip.Start.ToString(CultureInfo.InvariantCulture) +
                " -i " + Quote(source) + " -loop 1 -framerate 30 -i " + Quote(overlayImage) +
                " -t " + clip.Duration.ToString(CultureInfo.InvariantCulture) +
                " -filter_complex " + Quote(filter) + " -map \"[outv]\" -map \"0:a?\"" + EncoderArgs() +
                " -movflags +faststart " + Quote(destination);
            try { RunFfmpeg(args); }
            finally { if (File.Exists(overlayImage)) File.Delete(overlayImage); }
        }

        private static void CreateOverlayImage(string path, string title, string watermark)
        {
            using (Bitmap image = new Bitmap(1080, 1920, System.Drawing.Imaging.PixelFormat.Format32bppArgb))
            using (Graphics graphics = Graphics.FromImage(image))
            {
                graphics.Clear(Color.Transparent);
                graphics.SmoothingMode = SmoothingMode.AntiAlias;
                graphics.TextRenderingHint = System.Drawing.Text.TextRenderingHint.AntiAliasGridFit;
                float fontSize = 54F;
                Font titleFont = new Font("Malgun Gothic", fontSize, FontStyle.Bold, GraphicsUnit.Pixel);
                while (graphics.MeasureString(title, titleFont).Width > 1000F && fontSize > 32F)
                {
                    titleFont.Dispose();
                    fontSize -= 2F;
                    titleFont = new Font("Malgun Gothic", fontSize, FontStyle.Bold, GraphicsUnit.Pixel);
                }
                using (titleFont)
                using (StringFormat centered = new StringFormat())
                using (GraphicsPath titlePath = new GraphicsPath())
                using (Pen outline = new Pen(Color.FromArgb(235, 0, 0, 0), 8F))
                {
                    centered.Alignment = StringAlignment.Center;
                    centered.LineAlignment = StringAlignment.Center;
                    RectangleF titleRect = new RectangleF(30F, 42F, 1020F, 118F);
                    titlePath.AddString(title, titleFont.FontFamily, (int)FontStyle.Bold, fontSize, titleRect, centered);
                    outline.LineJoin = LineJoin.Round;
                    graphics.DrawPath(outline, titlePath);
                    graphics.FillPath(Brushes.White, titlePath);
                }
                if (!String.IsNullOrWhiteSpace(watermark))
                {
                    RectangleF tagRect = new RectangleF(300F, 1580F, 480F, 68F);
                    using (SolidBrush tagBackground = new SolidBrush(Color.FromArgb(145, 5, 9, 6)))
                        FillRoundedRectangle(graphics, tagBackground, tagRect, 24F);
                    using (Font watermarkFont = new Font("Malgun Gothic", 29F, FontStyle.Bold, GraphicsUnit.Pixel))
                    using (StringFormat centeredTag = new StringFormat())
                    {
                        centeredTag.Alignment = StringAlignment.Center;
                        centeredTag.LineAlignment = StringAlignment.Center;
                        graphics.DrawString(watermark, watermarkFont, Brushes.White, tagRect, centeredTag);
                    }
                }
                string logoPath = Path.Combine(AppDomain.CurrentDomain.BaseDirectory, "bincut_icon.png");
                if (File.Exists(logoPath))
                {
                    using (Image logo = Image.FromFile(logoPath))
                    using (System.Drawing.Imaging.ImageAttributes faded = new System.Drawing.Imaging.ImageAttributes())
                    {
                        System.Drawing.Imaging.ColorMatrix matrix = new System.Drawing.Imaging.ColorMatrix();
                        matrix.Matrix33 = 0.12F;
                        faded.SetColorMatrix(matrix, System.Drawing.Imaging.ColorMatrixFlag.Default, System.Drawing.Imaging.ColorAdjustType.Bitmap);
                        Rectangle logoRect = new Rectangle(475, 1665, 130, 130);
                        graphics.DrawImage(logo, logoRect, 0, 0, logo.Width, logo.Height, GraphicsUnit.Pixel, faded);
                    }
                }
                image.Save(path, System.Drawing.Imaging.ImageFormat.Png);
            }
        }

        private static void FillRoundedRectangle(Graphics graphics, Brush brush, RectangleF rect, float radius)
        {
            float diameter = radius * 2F;
            using (GraphicsPath path = new GraphicsPath())
            {
                path.AddArc(rect.X, rect.Y, diameter, diameter, 180F, 90F);
                path.AddArc(rect.Right - diameter, rect.Y, diameter, diameter, 270F, 90F);
                path.AddArc(rect.Right - diameter, rect.Bottom - diameter, diameter, diameter, 0F, 90F);
                path.AddArc(rect.X, rect.Bottom - diameter, diameter, diameter, 90F, 90F);
                path.CloseFigure();
                graphics.FillPath(brush, path);
            }
        }

        private string EncoderArgs()
        {
            string video = videoEncoder == "h264_mf" ? " -c:v h264_mf -b:v 8M" : " -c:v libx264 -preset veryfast -crf 22";
            return video + " -pix_fmt yuv420p -r 30 -c:a " + audioEncoder + " -b:a 192k";
        }

        private string MakeCompilation(string output, List<string> shorts)
        {
            string list = Path.Combine(output, "_concat_list.txt");
            StringBuilder data = new StringBuilder();
            foreach (string path in shorts)
            {
                string normalized = Path.GetFullPath(path).Replace('\\', '/').Replace("'", "'\\''");
                data.Append("file '").Append(normalized).Append("'\n");
            }
            File.WriteAllText(list, data.ToString(), new UTF8Encoding(false));
            string destination = Path.Combine(output, "하이라이트_모음.mp4");
            try
            {
                RunFfmpeg("-hide_banner -loglevel error -y -f concat -safe 0 -i " + Quote(list) +
                    " -c copy -movflags +faststart " + Quote(destination));
            }
            finally { if (File.Exists(list)) File.Delete(list); }
            return destination;
        }

        private static List<Highlight> ChooseHighlights(List<double> levels, double duration, int count, int requestedLength)
        {
            int clipLength = Math.Max(10, Math.Min(300, requestedLength));
            clipLength = Math.Min(clipLength, (int)Math.Floor(duration));
            if (clipLength < 10) return new List<Highlight>();
            int maxStart = Math.Max(0, (int)Math.Floor(duration - clipLength));
            if (levels.Count == 0 || levels.Max() < 0.001)
            {
                List<Highlight> even = new List<Highlight>();
                int slots = Math.Min(count, Math.Max(1, (int)(duration / clipLength)));
                for (int i = 0; i < slots; i++)
                {
                    int start = slots == 1 ? maxStart / 2 : (int)Math.Round((double)i * maxStart / (slots - 1));
                    int length = Math.Min(clipLength, (int)Math.Floor(duration - start));
                    if (length >= 10) even.Add(new Highlight { Start = start, Duration = length, Score = 0 });
                }
                return even;
            }

            List<Highlight> ranked = new List<Highlight>();
            for (int start = 0; start <= maxStart; start += 3)
            {
                int end = Math.Min(levels.Count, start + clipLength);
                if (end <= start) continue;
                List<double> window = levels.GetRange(start, end - start);
                double mean = window.Average();
                List<double> ordered = new List<double>(window);
                ordered.Sort();
                double p80 = ordered[Math.Min(ordered.Count - 1, (int)(ordered.Count * 0.8))];
                double p90 = ordered[Math.Min(ordered.Count - 1, (int)(ordered.Count * 0.9))];
                double threshold = Math.Max(0.002, p80 * 0.25);
                int activeSeconds = window.Count(level => level >= threshold);
                double score = mean * 0.70 + p90 * 0.22 + (p90 - mean) * 0.08;
                score += activeSeconds * 0.000001;
                ranked.Add(new Highlight { Start = start, Duration = clipLength, Score = score });
            }
            ranked = ranked.OrderByDescending(h => h.Score).ToList();
            List<Highlight> selected = new List<Highlight>();
            int[] gaps = new int[] { Math.Max(10, clipLength / 2), 4, 0 };
            foreach (int gap in gaps)
            {
                foreach (Highlight candidate in ranked)
                {
                    bool separated = selected.All(s =>
                        candidate.Start >= s.Start + s.Duration + gap ||
                        s.Start >= candidate.Start + candidate.Duration + gap);
                    if (separated) selected.Add(candidate);
                    if (selected.Count >= count) break;
                }
                if (selected.Count >= count) break;
            }
            return selected.OrderByDescending(h => h.Score).Take(count).ToList();
        }

        private static void Probe(string ffmpeg, string source, out double duration, out bool hasAudio)
        {
            ProcessStartInfo info = NewProcessInfo(ffmpeg, "-hide_banner -i " + Quote(source), true, true);
            using (Process process = Process.Start(info))
            {
                string stdout = "";
                string stderr = "";
                Thread outReader = new Thread(delegate() { stdout = process.StandardOutput.ReadToEnd(); });
                Thread errReader = new Thread(delegate() { stderr = process.StandardError.ReadToEnd(); });
                outReader.Start(); errReader.Start(); process.WaitForExit(); outReader.Join(); errReader.Join();
                string text = stdout + "\n" + stderr;
                Match match = Regex.Match(text, @"Duration:\s*(\d+):(\d+):(\d+(?:\.\d+)?)");
                if (!match.Success) throw new InvalidOperationException("영상 길이를 읽지 못했습니다. FFmpeg가 지원하는 파일인지 확인해 주세요.");
                duration = Int32.Parse(match.Groups[1].Value, CultureInfo.InvariantCulture) * 3600 +
                    Int32.Parse(match.Groups[2].Value, CultureInfo.InvariantCulture) * 60 +
                    Double.Parse(match.Groups[3].Value, CultureInfo.InvariantCulture);
                hasAudio = Regex.IsMatch(text, @"\bAudio:\s*");
                if (duration <= 0) throw new InvalidOperationException("영상 길이가 0초입니다.");
            }
        }

        private static List<double> AnalyzeAudio(string ffmpeg, string source, double duration, bool speechFocus)
        {
            string voiceFilter = speechFocus ? " -af \"highpass=f=100,lowpass=f=3500\"" : "";
            string args = "-hide_banner -loglevel error -i " + Quote(source) + " -vn" + voiceFilter +
                " -ac 1 -ar " + SampleRate + " -f s16le pipe:1";
            Process process = Process.Start(NewProcessInfo(ffmpeg, args, true, true));
            List<double> result = new List<double>();
            string error = "";
            Thread errorReader = new Thread(delegate() { error = process.StandardError.ReadToEnd(); });
            errorReader.Start();
            Stream stream = process.StandardOutput.BaseStream;
            byte[] buffer = new byte[SampleRate * 2];
            try
            {
                while (true)
                {
                    int total = 0;
                    while (total < buffer.Length)
                    {
                        int read = stream.Read(buffer, total, buffer.Length - total);
                        if (read <= 0) break;
                        total += read;
                    }
                    if (total == 0) break;
                    long squares = 0;
                    int samples = total / 2;
                    for (int i = 0; i < samples; i++)
                    {
                        short sample = BitConverter.ToInt16(buffer, i * 2);
                        squares += (long)sample * sample;
                    }
                    result.Add(samples == 0 ? 0 : Math.Sqrt((double)squares / samples) / 32768.0);
                    if (total < buffer.Length) break;
                }
            }
            finally { stream.Close(); }
            process.WaitForExit();
            errorReader.Join();
            int exitCode = process.ExitCode;
            process.Dispose();
            if (exitCode != 0 || result.Count == 0) throw new InvalidOperationException("오디오를 분석하지 못했습니다.\n" + error);
            int expected = Math.Max(1, (int)Math.Ceiling(duration));
            while (result.Count < expected) result.Add(0);
            return result;
        }

        private static string RunCapture(string executable, string args, int timeoutMs)
        {
            using (Process process = Process.Start(NewProcessInfo(executable, args, true, true)))
            {
                string stdout = ""; string stderr = "";
                Thread outReader = new Thread(delegate() { stdout = process.StandardOutput.ReadToEnd(); });
                Thread errReader = new Thread(delegate() { stderr = process.StandardError.ReadToEnd(); });
                outReader.Start(); errReader.Start();
                if (!process.WaitForExit(timeoutMs))
                {
                    try { process.Kill(); } catch { }
                    throw new TimeoutException("FFmpeg 응답 시간이 초과됐습니다.");
                }
                outReader.Join(); errReader.Join();
                return stdout + "\n" + stderr;
            }
        }

        private static ProcessStartInfo NewProcessInfo(string executable, string args, bool stdout, bool stderr)
        {
            return new ProcessStartInfo
            {
                FileName = executable,
                Arguments = args,
                UseShellExecute = false,
                CreateNoWindow = true,
                RedirectStandardOutput = stdout,
                RedirectStandardError = stderr
            };
        }

        private void RunFfmpeg(string args)
        {
            using (Process process = Process.Start(NewProcessInfo(ffmpeg, args, false, true)))
            {
                string error = "";
                Thread reader = new Thread(delegate() { error = process.StandardError.ReadToEnd(); });
                reader.Start(); process.WaitForExit(); reader.Join();
                if (process.ExitCode != 0) throw new InvalidOperationException(error.Length == 0 ? "FFmpeg 렌더링에 실패했습니다." : error);
            }
        }

        private static string Quote(string value)
        {
            return "\"" + value.Replace("\"", "\\\"") + "\"";
        }

        private static string EscapeFilterPath(string value)
        {
            return Path.GetFullPath(value).Replace('\\', '/').Replace(":", "\\:").Replace("'", "\\'");
        }

        private static string[] VideoArgs(string encoder)
        {
            if (encoder == "h264_mf") return new string[] { "-c:v", "h264_mf", "-b:v", "8M", "-pix_fmt", "yuv420p", "-r", "30" };
            return new string[] { "-c:v", "libx264", "-preset", "veryfast", "-crf", "22", "-pix_fmt", "yuv420p", "-r", "30" };
        }

        private static void WriteManifest(string output, string source, double duration, List<Highlight> clips, List<string> rendered, string compilation, bool speechFocus, int clipLength)
        {
            StringBuilder text = new StringBuilder();
            text.AppendLine("BinCut 자동 편집 결과");
            text.AppendLine("원본: " + Path.GetFileName(source));
            text.AppendLine("원본 길이(초): " + duration.ToString("0.00", CultureInfo.InvariantCulture));
            text.AppendLine("선정 기준: " + (speechFocus ? "말소리 대역 활동 우선" : "전체 음향 활동 우선"));
            text.AppendLine("클립 길이 설정: " + clipLength + "초 (원본 길이에 따라 짧아질 수 있음)");
            text.AppendLine("모음 영상: " + Path.GetFileName(compilation));
            text.AppendLine();
            for (int i = 0; i < clips.Count; i++)
            {
                text.AppendLine(Path.GetFileName(rendered[i]) + " | 시작 " + clips[i].Start + "초 | 길이 " + clips[i].Duration + "초");
            }
            File.WriteAllText(Path.Combine(output, "편집정보.txt"), text.ToString(), new UTF8Encoding(false));
        }

        private void SetStatus(string text)
        {
            try { BeginInvoke(new MethodInvoker(delegate() { statusLabel.Text = text; })); }
            catch { }
        }

        private void Complete(string output, int count)
        {
            longButton.Enabled = true;
            busy = false;
            progress.Visible = false;
            startButton.Enabled = true;
            statusLabel.Text = "완료 · 숏폼 " + count + "편과 모음 영상 저장";
            MessageBox.Show(this, "숏폼 " + count + "편과 하이라이트 모음 영상을 저장했습니다.\n\n" + output,
                "자동 편집 완료", MessageBoxButtons.OK, MessageBoxIcon.Information);
        }

        private void Fail(string error)
        {
            longButton.Enabled = true;
            busy = false;
            progress.Visible = false;
            startButton.Enabled = true;
            statusLabel.Text = "자동 편집 중 오류가 발생했습니다.";
            MessageBox.Show(this, error, "편집 오류", MessageBoxButtons.OK, MessageBoxIcon.Error);
        }
    }

    internal static class Program
    {
        [STAThread]
        private static void Main()
        {
            Application.EnableVisualStyles();
            Application.SetCompatibleTextRenderingDefault(false);
            Application.Run(new EditorForm());
        }
    }
}
