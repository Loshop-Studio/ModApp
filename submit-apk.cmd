@echo off
setlocal DisableDelayedExpansion
if "%~1"=="" (
  echo Drag your official APK onto this file, or run submit-apk.cmd "path to.apk".
  pause
  exit /b 2
)
python "%~dp0tools\official.py" "%~f1" --push
set "result=%errorlevel%"
if not "%result%"=="0" echo Submission failed. Check the message above.
pause
exit /b %result%
