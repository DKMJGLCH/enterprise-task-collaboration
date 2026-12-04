@echo off
setlocal
chcp 65001 >nul
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0scripts\open-taskflow.ps1"
if errorlevel 1 (
    echo.
    echo TaskFlow failed to open. Please read the message above.
    pause
)
endlocal
