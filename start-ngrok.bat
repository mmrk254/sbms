@echo off
echo Starting ngrok tunnels from %USERPROFILE%\.ngrok2\ngrok.yml
ngrok start --all --config "%USERPROFILE%\.ngrok2\ngrok.yml"

