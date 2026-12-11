@echo off
setlocal

if exist "%ProgramFiles%\Android\Android Studio\jbr\bin\java.exe" (
    set "JAVA_HOME=%ProgramFiles%\Android\Android Studio\jbr"
) else if exist "%ProgramFiles%\Android\Android Studio\jre\bin\java.exe" (
    set "JAVA_HOME=%ProgramFiles%\Android\Android Studio\jre"
) else (
    echo Android Studio의 Java 실행 환경을 찾지 못했습니다.
    echo Android Studio를 설치한 뒤 다시 실행해 주세요.
    pause
    exit /b 1
)

set "PATH=%JAVA_HOME%\bin;%PATH%"
call "%~dp0gradlew.bat" assembleDebug
if errorlevel 1 (
    echo.
    echo APK 빌드에 실패했습니다. Android Studio 및 인터넷 연결을 확인해 주세요.
    pause
    exit /b 1
)

copy /Y "%~dp0app\build\outputs\apk\debug\app-debug.apk" "%~dp0BinCut-debug.apk" >nul
if errorlevel 1 (
    echo APK를 프로젝트 폴더에 복사하지 못했습니다.
    pause
    exit /b 1
)

echo.
echo 빌드 완료: %~dp0BinCut-debug.apk
pause
