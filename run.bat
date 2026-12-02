@echo off
setlocal
cd /d "%~dp0"
if not exist "backend\out" mkdir "backend\out"
echo Compiling Notice Management System backend...
javac -d backend\out backend\src\nms\*.java
if errorlevel 1 (
  echo Compilation failed!
  pause
  exit /b 1
)
echo Starting server at http://127.0.0.1:8080 ...
java -Dnms.port=8080 -Dnms.baseDir=. -cp backend\out nms.Main
