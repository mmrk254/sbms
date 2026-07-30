@echo off
echo Starting ngrok in a new window...
start "ngrok tunnels" cmd /k ngrok start --all --config "%USERPROFILE%\.ngrok2\ngrok.yml"

echo Waiting for ngrok API...
timeout /t 4 /nobreak >nul

echo Syncing ngrok URLs into Android source...
powershell -ExecutionPolicy Bypass -File "%~dp0sync-ngrok-urls.ps1"

echo.
echo Done. Rebuild/reinstall app if URLs changed.

