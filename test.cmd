@echo off
powershell.exe -NoProfile -File "%~dp0test.ps1" %*
exit /b %ERRORLEVEL%
