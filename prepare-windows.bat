@echo off
setlocal
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0prepare-windows.ps1"
if errorlevel 1 (
  echo.
  echo Подготовка не завершена. Прочитайте сообщение об ошибке выше.
  pause
  exit /b 1
)
echo.
pause
