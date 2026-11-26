@echo off
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0verify-core.ps1"
exit /b %ERRORLEVEL%
