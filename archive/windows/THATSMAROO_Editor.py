# -*- coding: utf-8 -*-
"""THATSMAROO 간편 영상 편집기
Requires Python 3.10+ and FFmpeg available in PATH.
"""
from pathlib import Path
import shutil, subprocess, threading, tkinter as tk
from tkinter import ttk, filedialog, messagebox

APP_TITLE = "THATSMAROO 간편 영상 편집기"


def parse_time(value: str) -> float:
    value = value.strip()
    if not value:
        raise ValueError("시작/종료 시간을 입력해 주세요.")
    if ":" not in value:
        x = float(value)
        if x < 0:
            raise ValueError("시간은 0 이상이어야 합니다.")
        return x
    parts = [float(p) for p in value.split(":")]
    if len(parts) == 2:
        mm, ss = parts
        total = mm * 60 + ss
    elif len(parts) == 3:
        hh, mm, ss = parts
        total = hh * 3600 + mm * 60 + ss
    else:
        raise ValueError("시간은 초 또는 MM:SS 또는 HH:MM:SS 형식으로 입력해 주세요.")
    if total < 0:
        raise ValueError("시간은 0 이상이어야 합니다.")
    return total


def ff_escape_path(path: Path) -> str:
    # Escape paths for FFmpeg filter options on Windows and Linux.
    s = str(path.resolve()).replace("\\", "/")
    s = s.replace(":", r"\:").replace("'", r"\'")
    return s


class EditorApp:
    def __init__(self, root):
        self.root = root
        root.title(APP_TITLE)
        root.geometry("760x610")
        root.minsize(700, 560)

        self.input_path = tk.StringVar()
        self.output_dir = tk.StringVar(value=str(Path.home() / "Videos"))
        self.start_time = tk.StringVar(value="00:00")
        self.end_time = tk.StringVar(value="00:15")
        self.mode = tk.StringVar(value="숏폼 9:16 (위아래 검은 여백)")
        self.top_caption = tk.StringVar(value="THATSMAROO | GTA 6")
        self.bottom_caption = tk.StringVar(value="오늘도 평화로운 GTA 라이프")
        self.output_name = tk.StringVar(value="THATSMAROO_edit.mp4")
        self.status = tk.StringVar(value="FFmpeg 확인 중...")
        self.busy = False

        self._build_ui()
        self.root.after(100, self._check_ffmpeg)

    def _build_ui(self):
        pad = {"padx": 12, "pady": 6}
        main = ttk.Frame(self.root, padding=14)
        main.pack(fill="both", expand=True)
        ttk.Label(main, text="THATSMAROO 영상 편집기", font=("Malgun Gothic", 18, "bold")).pack(anchor="w")
        ttk.Label(main, text="영상 구간 자르기 · 가로형 롱폼 · 검은 여백 세로형 숏폼", foreground="#555").pack(anchor="w", pady=(0, 12))

        file_frame = ttk.LabelFrame(main, text="1. 원본 영상", padding=10)
        file_frame.pack(fill="x", **pad)
        ttk.Entry(file_frame, textvariable=self.input_path).pack(side="left", fill="x", expand=True)
        ttk.Button(file_frame, text="파일 선택", command=self.choose_input).pack(side="left", padx=(8, 0))

        timing = ttk.LabelFrame(main, text="2. 편집 구간", padding=10)
        timing.pack(fill="x", **pad)
        ttk.Label(timing, text="시작 시간").grid(row=0, column=0, sticky="w")
        ttk.Entry(timing, textvariable=self.start_time, width=18).grid(row=0, column=1, padx=8, sticky="w")
        ttk.Label(timing, text="종료 시간").grid(row=0, column=2, sticky="w", padx=(18, 0))
        ttk.Entry(timing, textvariable=self.end_time, width=18).grid(row=0, column=3, padx=8, sticky="w")
        ttk.Label(timing, text="예: 00:30 또는 00:01:30 또는 초 단위 숫자").grid(row=1, column=0, columnspan=4, sticky="w", pady=(8, 0), foreground="#555")

        style = ttk.LabelFrame(main, text="3. 화면 및 자막", padding=10)
        style.pack(fill="x", **pad)
        ttk.Label(style, text="영상 형태").grid(row=0, column=0, sticky="w")
        combo = ttk.Combobox(style, textvariable=self.mode, state="readonly", width=34,
                             values=["롱폼 16:9 가로형", "숏폼 9:16 (위아래 검은 여백)"])
        combo.grid(row=0, column=1, sticky="w", padx=8, pady=4)
        ttk.Label(style, text="상단 문구").grid(row=1, column=0, sticky="w")
        ttk.Entry(style, textvariable=self.top_caption, width=56).grid(row=1, column=1, sticky="ew", padx=8, pady=4)
        ttk.Label(style, text="큰 강조 자막").grid(row=2, column=0, sticky="w")
        ttk.Entry(style, textvariable=self.bottom_caption, width=56).grid(row=2, column=1, sticky="ew", padx=8, pady=4)
        style.columnconfigure(1, weight=1)

        output = ttk.LabelFrame(main, text="4. 저장 위치", padding=10)
        output.pack(fill="x", **pad)
        ttk.Entry(output, textvariable=self.output_dir).pack(side="left", fill="x", expand=True)
        ttk.Button(output, text="폴더 선택", command=self.choose_output).pack(side="left", padx=(8, 0))
        ttk.Label(output, text="파일명").pack(side="left", padx=(16, 4))
        ttk.Entry(output, textvariable=self.output_name, width=28).pack(side="left")

        actions = ttk.Frame(main)
        actions.pack(fill="x", **pad)
        self.export_button = ttk.Button(actions, text="영상 편집 시작", command=self.export)
        self.export_button.pack(side="left")
        ttk.Label(actions, textvariable=self.status, foreground="#174a7e").pack(side="left", padx=14)
        ttk.Label(main, text="안내: 이 프로그램은 FFmpeg가 설치되어 있어야 합니다. 원본 파일은 수정하지 않습니다.", foreground="#666").pack(anchor="w", pady=(8, 0))

    def _check_ffmpeg(self):
        path = shutil.which("ffmpeg")
        if path:
            self.status.set("FFmpeg 준비 완료")
        else:
            self.status.set("FFmpeg를 찾을 수 없습니다. README 설치 안내를 확인하세요.")

    def choose_input(self):
        p = filedialog.askopenfilename(title="원본 영상 선택", filetypes=[("Video", "*.mp4 *.mov *.mkv *.avi *.m4v"), ("All files", "*.*")])
        if p:
            self.input_path.set(p)
            stem = Path(p).stem
            self.output_name.set(stem + "_THATSMAROO.mp4")

    def choose_output(self):
        p = filedialog.askdirectory(title="저장 폴더 선택")
        if p:
            self.output_dir.set(p)

    def export(self):
        if self.busy:
            return
        src = Path(self.input_path.get().strip())
        if not src.is_file():
            messagebox.showerror("파일 확인", "원본 영상 파일을 선택해 주세요.")
            return
        if not shutil.which("ffmpeg"):
            messagebox.showerror("FFmpeg 필요", "FFmpeg 설치 후 PATH에 등록해야 합니다. README를 참고해 주세요.")
            return
        try:
            start = parse_time(self.start_time.get())
            end = parse_time(self.end_time.get())
            if end <= start:
                raise ValueError("종료 시간은 시작 시간보다 뒤여야 합니다.")
        except Exception as e:
            messagebox.showerror("시간 입력 확인", str(e))
            return
        out_dir = Path(self.output_dir.get()).expanduser()
        name = self.output_name.get().strip()
        if not name:
            messagebox.showerror("파일명 확인", "저장할 파일명을 입력해 주세요.")
            return
        if not name.lower().endswith(".mp4"):
            name += ".mp4"
        out_dir.mkdir(parents=True, exist_ok=True)
        dest = out_dir / name
        if dest.exists() and not messagebox.askyesno("덮어쓰기", f"{dest.name} 파일이 이미 있습니다. 덮어쓸까요?"):
            return
        mode = self.mode.get()
        top_caption = self.top_caption.get()
        bottom_caption = self.bottom_caption.get()
        self.busy = True
        self.export_button.config(state="disabled")
        self.status.set("렌더링 중... 완료 메시지가 나올 때까지 창을 닫지 마세요.")
        threading.Thread(
            target=self._run_export,
            args=(src, dest, start, end-start, mode, top_caption, bottom_caption),
            daemon=True,
        ).start()

    def _run_export(self, src: Path, dest: Path, start: float, duration: float,
                    mode: str, top_caption: str, bottom_caption: str):
        temp_top = dest.parent / (dest.stem + "_top.txt")
        temp_bottom = dest.parent / (dest.stem + "_bottom.txt")
        try:
            temp_top.write_text(top_caption, encoding="utf-8")
            temp_bottom.write_text(bottom_caption, encoding="utf-8")
            top = ff_escape_path(temp_top)
            bottom = ff_escape_path(temp_bottom)
            font = r"C\:/Windows/Fonts/malgun.ttf"
            if mode.startswith("롱폼"):
                vf = (f"fps=30,scale=1920:1080:force_original_aspect_ratio=decrease,"
                      f"pad=1920:1080:(ow-iw)/2:(oh-ih)/2,"
                      f"drawtext=fontfile='{font}':textfile='{top}':fontcolor=white:fontsize=38:borderw=3:bordercolor=black:x=48:y=42,"
                      f"drawtext=fontfile='{font}':textfile='{bottom}':fontcolor=yellow:fontsize=58:borderw=4:bordercolor=black:box=1:boxcolor=black@0.45:boxborderw=16:x=(w-text_w)/2:y=h-145,format=yuv420p")
                cmd = ["ffmpeg", "-y", "-ss", str(start), "-i", str(src), "-t", str(duration), "-vf", vf,
                       "-map", "0:v:0", "-map", "0:a?", "-c:v", "libx264", "-preset", "veryfast", "-crf", "22",
                       "-r", "30", "-pix_fmt", "yuv420p", "-c:a", "aac", "-b:a", "160k", "-movflags", "+faststart", str(dest)]
            else:
                vf = (f"color=c=black:s=1080x1920:r=30:d={duration}[bg];"
                      f"[0:v]fps=30,scale=1080:608:force_original_aspect_ratio=decrease,"
                      f"pad=1080:608:(ow-iw)/2:(oh-ih)/2:black[fg];"
                      f"[bg][fg]overlay=0:(H-h)/2,"
                      f"drawtext=fontfile='{font}':textfile='{top}':fontcolor=white:fontsize=46:borderw=4:bordercolor=black:box=1:boxcolor=black@0.55:boxborderw=16:x=(w-text_w)/2:y=220,"
                      f"drawtext=fontfile='{font}':textfile='{bottom}':fontcolor=yellow:fontsize=64:borderw=5:bordercolor=black:box=1:boxcolor=black@0.55:boxborderw=18:x=(w-text_w)/2:y=1435,format=yuv420p[v]")
                cmd = ["ffmpeg", "-y", "-ss", str(start), "-i", str(src), "-t", str(duration), "-filter_complex", vf,
                       "-map", "[v]", "-map", "0:a?", "-c:v", "libx264", "-preset", "veryfast", "-crf", "23",
                       "-r", "30", "-pix_fmt", "yuv420p", "-c:a", "aac", "-b:a", "128k", "-movflags", "+faststart", str(dest)]
            proc = subprocess.run(cmd, stdout=subprocess.PIPE, stderr=subprocess.PIPE, text=True)
            if proc.returncode != 0:
                raise RuntimeError(proc.stderr[-2500:])
            self.root.after(0, lambda: self._done(dest))
        except Exception as e:
            msg = str(e)
            self.root.after(0, lambda m=msg: self._failed(m))
        finally:
            for p in (temp_top, temp_bottom):
                try: p.unlink(missing_ok=True)
                except Exception: pass

    def _done(self, dest):
        self.busy = False
        self.export_button.config(state="normal")
        self.status.set("완료: " + dest.name)
        messagebox.showinfo("편집 완료", f"영상 저장이 완료됐습니다.\n\n{dest}")

    def _failed(self, error):
        self.busy = False
        self.export_button.config(state="normal")
        self.status.set("렌더링 실패")
        messagebox.showerror("편집 오류", error)


if __name__ == "__main__":
    root = tk.Tk()
    try:
        ttk.Style().theme_use("clam")
    except Exception:
        pass
    app = EditorApp(root)
    root.mainloop()
