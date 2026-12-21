@echo off
setlocal
pushd "%~dp0"
set "F=%windir%\Microsoft.NET\Framework64\v4.0.30319"
set "D=%~1"
if not defined D set "D=%CD%\build"
if not exist "%D%" mkdir "%D%"
for %%i in (..\BinCut_*.ico) do set "ICO=%%~fi"
"%F%\csc.exe" /nologo /target:winexe /platform:x64 /optimize+ /codepage:65001 /lib:"%F%\WPF" /r:PresentationCore.dll,PresentationFramework.dll,WindowsBase.dll,System.Xaml.dll,System.Drawing.dll,System.Windows.Forms.dll,System.Xml.dll,System.Core.dll,System.Net.Http.dll,System.Web.Extensions.dll,System.Web.dll,System.Security.dll,Microsoft.VisualBasic.dll /resource:Studio.xaml,Studio.xaml /resource:Upload.xaml,Upload.xaml /win32icon:"%ICO%" /out:"%D%\BinCut Studio.exe" Studio.cs Engine.cs Highlights.cs YouTube.cs UploadWindow.cs Quick.cs
if errorlevel 1 exit /b 1
"%F%\csc.exe" /nologo /target:winexe /platform:x64 /codepage:65001 /r:System.Windows.Forms.dll /win32icon:"%ICO%" /out:"%D%\YouTube.exe" YouTubeStart.cs
if errorlevel 1 exit /b 1
copy /y ..\bincut_icon.png "%D%\" >nul
popd




