@echo off
rem Builds and runs the checks of the rules.
setlocal
if not defined JDK17 set "JDK17=C:\Program Files\Java\jdk-17.0.20.1"
call "%~dp0build.cmd" || exit /b 1
"%JDK17%\bin\java" -cp "%~dp0bin;%~dp0bin-test" evolution.Checks
