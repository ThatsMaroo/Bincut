@echo off
setlocal
pushd "%~dp0" || exit /b 1
set "CSC=%WINDIR%\Microsoft.NET\Framework64\v4.0.30319\csc.exe"
if not exist "%CSC%" (
    echo Install the 64-bit .NET Framework 4.8 developer tools.
    popd
    exit /b 1
)
for %%I in (BinCut_*.ico) do set "ICON=%%~fI"
if not defined ICON (
    echo Missing BinCut icon.
    popd
    exit /b 1
)
"%CSC%" /nologo /codepage:65001 /target:winexe /platform:x64 /optimize+ /out:BinCut.exe /win32icon:"%ICON%" /reference:System.Drawing.dll /reference:System.Windows.Forms.dll /reference:System.Core.dll BinCut.cs LongForm.cs
set "RESULT=%ERRORLEVEL%"
if "%RESULT%"=="0" echo Built BinCut.exe
popd
exit /b %RESULT%
