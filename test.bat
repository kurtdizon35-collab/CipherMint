@echo off
setlocal
cd /d "%~dp0"
set "EXAM_JAVA_BIN=%ProgramFiles%\Java\jdk-24\bin"
if defined JAVA_HOME set "EXAM_JAVA_BIN=%JAVA_HOME%\bin"
"%EXAM_JAVA_BIN%\javac.exe" -encoding UTF-8 -d out src\*.java
if errorlevel 1 exit /b 1
"%EXAM_JAVA_BIN%\javac.exe" -encoding UTF-8 -cp out -d out\tests tests\*.java
if errorlevel 1 exit /b 1
"%EXAM_JAVA_BIN%\java.exe" --enable-native-access=ALL-UNNAMED -Djava.awt.headless=true -cp "out;out\tests;lib/*" ExamBankTests
if errorlevel 1 exit /b 1
"%EXAM_JAVA_BIN%\java.exe" --enable-native-access=ALL-UNNAMED -Djava.awt.headless=true -cp "out;out\tests;lib/*" CipherMintStoreTests
if errorlevel 1 exit /b 1
"%EXAM_JAVA_BIN%\java.exe" -Djava.awt.headless=true -cp "out;out\tests;lib/*" QuestionEditorTests
if errorlevel 1 exit /b 1
"%EXAM_JAVA_BIN%\java.exe" --enable-native-access=ALL-UNNAMED -Djava.awt.headless=true -cp "out;out\tests;lib/*" SecureFileShareTests
exit /b %errorlevel%
