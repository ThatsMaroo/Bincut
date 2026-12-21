param(
    [Parameter(Mandatory=$true)][string]$Bundle,
    [string]$Output,
    [string]$JavaHome=$env:JAVA_HOME
)
$ErrorActionPreference='Stop'
$root=(Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$keyDir=Join-Path $root '.bincut-tools/play-upload'
$key=Join-Path $keyDir 'upload.p12'
$passwordFile=Join-Path $keyDir 'password.dpapi'
if (!(Test-Path $key) -or !(Test-Path $passwordFile)) { throw '로컬 업로드 키를 찾을 수 없습니다.' }
if (!$JavaHome) { throw 'JDK의 JAVA_HOME 또는 -JavaHome을 지정하세요.' }
$signer=Join-Path $JavaHome 'bin/jarsigner.exe'
if (!$Output) { $Output=Join-Path $keyDir (([System.IO.Path]::GetFileNameWithoutExtension($Bundle)) + '-signed.aab') }
if (Test-Path $Output) { throw '출력 파일이 이미 있습니다. 다른 경로를 지정하세요.' }
$secure=ConvertTo-SecureString ([System.IO.File]::ReadAllText($passwordFile))
$ptr=[Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure)
try {
    $env:BINCUT_KEY_PASS=[Runtime.InteropServices.Marshal]::PtrToStringBSTR($ptr)
    & $signer -keystore $key -storetype PKCS12 -storepass:env BINCUT_KEY_PASS -keypass:env BINCUT_KEY_PASS `
        -sigalg SHA256withRSA -digestalg SHA-256 -signedjar $Output (Resolve-Path $Bundle).Path bincut-upload
    if ($LASTEXITCODE -ne 0) { throw 'AAB 서명에 실패했습니다.' }
    & $signer -verify $Output
    if ($LASTEXITCODE -ne 0) { throw 'AAB 서명 검증에 실패했습니다.' }
    Write-Output "서명 완료: $Output"
} finally {
    Remove-Item Env:BINCUT_KEY_PASS -ErrorAction SilentlyContinue
    [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ptr)
    $secure.Dispose()
}
