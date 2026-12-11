@echo off
cd /d "%~dp0"
if not exist "BinCut.exe" (
    echo BinCut.exe 파일이 없습니다. 압축을 다시 풀어 주세요.
    pause
    exit /b 1
)
start "" "BinCut.exe"
