@echo off
chcp 65001 >nul
cd /d "%~dp0"
set "BIN="
if exist "%ProgramFiles%\Java\jdk-22\bin\javac.exe" set "BIN=%ProgramFiles%\Java\jdk-22\bin\"
"%BIN%javac" -version >nul 2>&1 || (echo Khong tim thay JDK. Hay cai JDK 22. & pause & exit /b 1)
"%BIN%javac" --release 22 -encoding UTF-8 -d target\bat-client -sourcepath src\main\java src\main\java\client\ClientGUI.java || (pause & exit /b 1)
"%BIN%java" -Dstdout.encoding=UTF-8 -cp target\bat-client client.ClientGUI
pause
