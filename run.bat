@echo off
echo CodeDNA - Code DNA Visualizer
echo ==============================
echo.
echo Compiling Java backend...
if not exist out mkdir out
javac -d out src\CodeDNA.java
if %ERRORLEVEL% NEQ 0 (echo Compilation failed. & pause & exit)
echo Starting server on http://localhost:8080 ...
start "" web\index.html
cd out && java CodeDNA
pause
