@echo off
title Food Spot - Complete Launcher
cd /d "%~dp0"
echo [1/3] Launching Food Spot Spring Boot Backend in a separate window...
start "Food Spot Backend" cmd /c "call "%~dp0run-backend.bat""

echo [2/3] Waiting for backend health check on http://localhost:8080/actuator/health ...
powershell -NoProfile -Command "$deadline = (Get-Date).AddSeconds(60); while ((Get-Date) -lt $deadline) { try { $r = Invoke-WebRequest -UseBasicParsing -Uri 'http://localhost:8080/actuator/health' -TimeoutSec 2; if ($r.StatusCode -eq 200) { Write-Host 'Backend is UP!'; exit 0 } } catch {}; Start-Sleep -Seconds 2 }; Write-Host 'Timed out waiting for backend; launching desktop anyway.'; exit 0"

echo [3/3] Launching Food Spot JavaFX Desktop Client...
call "%~dp0run-desktop.bat"
pause
