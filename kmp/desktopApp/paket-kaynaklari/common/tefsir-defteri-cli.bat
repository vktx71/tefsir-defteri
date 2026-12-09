@echo off
rem Tefsir Defteri komut satiri: kurulu paketin Javasiyla CLIi calistirir.
rem Konum: <kurulum> koku (Windows paketinde buraya kopyalanir) ya da <kurulum>\app\resources.
rem Ornek: tefsir-defteri-cli export defter.tdp
rem Java sirasi: paketteki runtime\bin\java.exe, sonra JAVA_HOME, en son PATH.
setlocal
set "DIZIN=%~dp0"
if exist "%DIZIN%runtime\bin\java.exe" (
  set "JAVA=%DIZIN%runtime\bin\java.exe"
  set "SINIF=%DIZIN%app\*"
) else (
  set "JAVA=%DIZIN%..\..\runtime\bin\java.exe"
  set "SINIF=%DIZIN%..\*"
)
if not exist "%JAVA%" if defined JAVA_HOME set "JAVA=%JAVA_HOME%\bin\java.exe"
if not exist "%JAVA%" set "JAVA=java"
"%JAVA%" -Djava.awt.headless=true -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 -Dslf4j.internal.verbosity=ERROR -cp "%SINIF%" com.vktx71.tefsirdefteri.cli.MainKt %*
exit /b %ERRORLEVEL%
