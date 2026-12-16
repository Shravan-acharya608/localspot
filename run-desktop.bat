@echo off
title Food Spot - JavaFX Desktop App
cd /d "%~dp0"
if exist "desktop\build\install\desktop\bin\desktop.bat" (
    echo Starting Food Spot JavaFX Desktop Application...
    call "desktop\build\install\desktop\bin\desktop.bat"
) else (
    echo Building and starting Food Spot JavaFX Desktop Application...
    call gradlew.bat --no-daemon :desktop:run
)
pause
