@echo off
setlocal
powershell.exe -NoLogo -NoProfile -ExecutionPolicy Bypass -File "%~dp0run-server.ps1" %*
set "status=%ERRORLEVEL%"
if not "%status%"=="0" (
    echo.
    echo Server startup failed. See the error above.
    pause
)
exit /b %status%
