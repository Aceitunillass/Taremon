@echo off
setlocal
cd /d "%~dp0"
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0COMPILAR_TAREMON_0796.ps1"
set RC=%ERRORLEVEL%
echo.
if not "%RC%"=="0" echo Compilacion no completada. Revisa COMPILACION_LOGS.
pause
exit /b %RC%
