@echo off
rem Opens the window. Options: --width 800 --height 800 --cell-size 1
setlocal
if not defined JDK17 set "JDK17=C:\Program Files\Java\jdk-17.0.20.1"
if not defined JAVAFX set "JAVAFX=C:\Program Files\Java\javafx-sdk-21.0.8\lib"
if not exist "%~dp0bin\evolution\Evolution.class" call "%~dp0build.cmd" || exit /b 1
"%JDK17%\bin\java" --module-path "%JAVAFX%" --add-modules javafx.controls -cp "%~dp0bin" evolution.Evolution %*
