@echo off
title Food Spot - Spring Boot Backend
cd /d "%~dp0"
if exist "backend\build\install\backend\bin\backend.bat" (
    echo Starting Food Spot Spring Boot Backend on http://localhost:8080 ...
    call "backend\build\install\backend\bin\backend.bat"
) else (
    echo Building and starting Food Spot Spring Boot Backend on http://localhost:8080 ...
    call gradlew.bat --no-daemon :backend:run
)
pause
