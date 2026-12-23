@echo off
cd /d "%~dp0"
set FORGE=1.20.1-47.4.0
if not exist run.bat (
  powershell -Command "Invoke-WebRequest -Uri https://maven.minecraftforge.net/net/minecraftforge/forge/%FORGE%/forge-%FORGE%-installer.jar -OutFile forge-installer.jar"
  java -jar forge-installer.jar --installServer
  del forge-installer.jar
)
powershell -NoProfile -Command "$ProgressPreference='SilentlyContinue'; Get-Content mods.txt | Where-Object { $_ } | ForEach-Object { $s,$f,$u = $_ -split ' ',3; if (-not (Test-Path -LiteralPath $f) -or (Get-FileHash -LiteralPath $f -Algorithm SHA1).Hash -ne $s) { Write-Host $f; Invoke-WebRequest -UseBasicParsing -Uri $u -OutFile $f; if ((Get-FileHash -LiteralPath $f -Algorithm SHA1).Hash -ne $s) { Remove-Item -LiteralPath $f; Write-Host 'Checksum error'; exit 1 } } }"
if errorlevel 1 (
  echo Download failed. Run install.bat again.
  pause
  exit /b 1
)
echo eula=true> eula.txt
echo Done. Start with start.bat
pause
