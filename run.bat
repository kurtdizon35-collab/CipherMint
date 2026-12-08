@echo off
setlocal
cd /d "%~dp0"
set "EXAM_JAVA_BIN=%ProgramFiles%\Java\jdk-24\bin"
if defined JAVA_HOME set "EXAM_JAVA_BIN=%JAVA_HOME%\bin"
if not exist "%EXAM_JAVA_BIN%\javac.exe" (
    echo JDK not found. Set JAVA_HOME to a JDK 17 or newer installation.
    pause
    exit /b 1
)
"%EXAM_JAVA_BIN%\javac.exe" -encoding UTF-8 -d out src\*.java
if errorlevel 1 (
    pause
    exit /b 1
)
if /I "%~1"=="--compile-only" exit /b 0
"%EXAM_JAVA_BIN%\java.exe" --enable-native-access=ALL-UNNAMED -cp "out;lib/*" CipherMint
if errorlevel 1 pause
