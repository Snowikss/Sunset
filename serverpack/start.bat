@echo off
cd /d "%~dp0"
if not exist run.bat call install.bat
call run.bat nogui
pause
