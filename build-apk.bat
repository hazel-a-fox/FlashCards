@echo off
setlocal
cd /d "%~dp0"

echo ============================================
echo   FlashCards - проверка и сборка APK
echo ============================================
echo.

if not exist "gradlew.bat" (
  echo Gradle Wrapper пока не создан. Запускаю подготовку...
  powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0prepare-windows.ps1"
  if errorlevel 1 goto failed
)

if not exist "local.properties" (
  if defined ANDROID_HOME (
    echo sdk.dir=%ANDROID_HOME:\=/%>local.properties
  ) else if defined ANDROID_SDK_ROOT (
    echo sdk.dir=%ANDROID_SDK_ROOT:\=/%>local.properties
  ) else if exist "%LOCALAPPDATA%\Android\Sdk" (
    echo sdk.dir=%LOCALAPPDATA:\=/%/Android/Sdk>local.properties
  ) else (
    echo Android SDK не найден.
    echo Установите Android Studio и Android SDK Platform 35,
    echo затем откройте этот проект в Android Studio один раз.
    goto failed
  )
)

echo Запускаю unit-тесты и сборку debug APK...
call gradlew.bat --no-daemon :app:testDebugUnitTest :app:assembleDebug
if errorlevel 1 goto failed

if not exist "app\build\outputs\apk\debug\app-debug.apk" (
  echo Gradle завершился, но APK не найден в ожидаемой папке.
  goto failed
)

echo.
echo ============================================
echo   ГОТОВО! APK успешно собран.
echo ============================================
echo Файл:
echo %CD%\app\build\outputs\apk\debug\app-debug.apk
echo.
explorer "%CD%\app\build\outputs\apk\debug"
pause
exit /b 0

:failed
echo.
echo Сборка не завершена. Текст ошибки находится выше.
echo Если ошибка непонятна, пришлите мне её текст или скриншот.
pause
exit /b 1
