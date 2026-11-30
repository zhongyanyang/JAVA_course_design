@echo off
powershell.exe -NoProfile -File "%~dp0run-server.ps1" %*
exit /b %ERRORLEVEL%
