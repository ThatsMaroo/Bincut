@echo off
setlocal
set "BC_DIR=%~dp0"
powershell.exe -NoProfile -Command "$ErrorActionPreference='Stop'; $dir=$env:BC_DIR; $out=Join-Path $dir 'BinCut-Studio-2.3-Windows-x64.zip'; $sha='A6B8D03FDE79396EE5A1B36D8C6BAAD18E74E3254F653C2DDA3332050C0DBA7A'; if(Test-Path -LiteralPath $out){if((Get-FileHash -LiteralPath $out).Hash -ne $sha){throw 'An existing ZIP differs from version 2.3. Please move it before retrying.'}; Write-Host 'Verified' $out; exit 0}; $tmp=$out+'.'+[guid]::NewGuid()+'.tmp'; [Net.ServicePointManager]::SecurityProtocol=[Net.SecurityProtocolType]::Tls12; $web=New-Object Net.WebClient; try{$stream=[IO.File]::Open($tmp,[IO.FileMode]::CreateNew); try{foreach($i in 1..34){$name='Studio-2.3/part'+$i.ToString('00'); $local=Join-Path $dir $name; Write-Host ('BinCut Studio 2.3  '+$i+' / 34'); if(Test-Path -LiteralPath $local){$data=[IO.File]::ReadAllBytes($local)}else{for($n=1;$n -le 3;$n++){try{$data=$web.DownloadData('https://raw.githubusercontent.com/ThatsMaroo/Bincut/downloads/'+$name); break}catch{if($n -eq 3){throw}; Start-Sleep -Seconds 2}}}; $stream.Write($data,0,$data.Length)}}finally{$stream.Dispose()}; if((Get-FileHash -LiteralPath $tmp).Hash -ne $sha){throw 'SHA-256 mismatch. Please try again.'}; [IO.File]::Move($tmp,$out); Write-Host 'Verified' $out}finally{$web.Dispose();if([IO.File]::Exists($tmp)){[IO.File]::Delete($tmp)}}"
if errorlevel 1 (
 echo Download failed. Check your connection and folder permissions.
 pause
 exit /b 1
)
echo Extract the ZIP and open BinCut Studio.exe.
pause

