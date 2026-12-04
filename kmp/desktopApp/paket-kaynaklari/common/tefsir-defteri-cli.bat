@echo off
rem Tefsir Defteri komut satiri: kurulu paketin Javasiyla CLIi calistirir.
rem Konum: <kurulum>\app\resources (Windows). Ornek: tefsir-defteri-cli export defter.tdp
setlocal
set "DIZIN=%~dp0"
set "JAVA=%DIZIN%..\..\runtime\bin\java.exe"
if not exist "%JAVA%" set "JAVA=java"
"%JAVA%" -Djava.awt.headless=true -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 -Dslf4j.internal.verbosity=ERROR -cp "%DIZIN%..\*" com.vktx71.tefsirdefteri.cli.MainKt %*
exit /b %ERRORLEVEL%
