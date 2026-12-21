@echo off
setlocal
echo BinCut 1.1.1 - original build PC only
echo This will copy your PRIVATE signing key to the clipboard for GitHub Actions.
echo Disable clipboard history and sync first. Never paste it into chat or a file.
echo Paste ONLY in the Secret field of ThatsMaroo/Bincut on github.com.
echo Name: BINCUT_DEBUG_KEYSTORE_BASE64
if not exist "%USERPROFILE%\.android\debug.keystore" (
 echo Original debug.keystore not found. No changes made.
 pause
 exit /b 1
)
choice /M "Open GitHub and copy this PC's debug key"
if errorlevel 2 exit /b
start "" "https://github.com/ThatsMaroo/Bincut/settings/secrets/actions/new"
powershell.exe -NoProfile -Command "$ErrorActionPreference='Stop'; $data=[Convert]::ToBase64String([IO.File]::ReadAllBytes((Join-Path $env:USERPROFILE '.android\debug.keystore'))); Set-Clipboard -Value $data; Read-Host 'After Add secret, press Enter here to clear clipboard'; if ((Get-Clipboard -Raw).Trim() -eq $data) {Set-Clipboard -Value ' '}"
if errorlevel 1 (
 echo Clipboard operation failed. Clear clipboard manually.
 pause
 exit /b 1
)
start "" "https://github.com/ThatsMaroo/Bincut/actions/workflows/bincut.yml"
