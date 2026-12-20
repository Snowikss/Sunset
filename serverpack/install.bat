@echo off
cd /d "%~dp0"
set FORGE=1.20.1-47.4.0
if not exist run.bat (
  powershell -Command "Invoke-WebRequest -Uri https://maven.minecraftforge.net/net/minecraftforge/forge/%FORGE%/forge-%FORGE%-installer.jar -OutFile forge-installer.jar"
  java -jar forge-installer.jar --installServer
  del forge-installer.jar
)
echo eula=true> eula.txt
echo Done. Start with start.bat
pause
