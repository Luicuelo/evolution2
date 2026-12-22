@echo off
rem Compiles with an explicit JDK 17: the javac of the PATH is 1.8.
setlocal
cd /d "%~dp0"
if not defined JDK17 set "JDK17=C:\Program Files\Java\jdk-17.0.20.1"
if not defined JAVAFX set "JAVAFX=C:\Program Files\Java\javafx-sdk-21.0.8\lib"
if exist bin\evolution del /q bin\evolution\*.class
if exist bin-test\evolution del /q bin-test\evolution\*.class
"%JDK17%\bin\javac" -encoding UTF-8 -Xlint:all --module-path "%JAVAFX%" --add-modules javafx.controls -d bin src\evolution\*.java || exit /b 1
"%JDK17%\bin\javac" -encoding UTF-8 -Xlint:all -cp bin -d bin-test test\evolution\*.java || exit /b 1
