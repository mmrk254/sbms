$ErrorActionPreference = "Stop"

try {
    $resp = Invoke-RestMethod -Uri "http://127.0.0.1:4040/api/tunnels" -Method Get
} catch {
    Write-Host "ngrok API not reachable. Start ngrok first with: ngrok start --all"
    exit 1
}

$spring = $resp.tunnels | Where-Object { $_.name -eq "springboot" } | Select-Object -First 1
$chatbot = $resp.tunnels | Where-Object { $_.name -eq "chatbot" } | Select-Object -First 1

Write-Host ""
Write-Host "Active ngrok tunnels:"
Write-Host "Spring Boot (8080): $($spring.public_url)"
Write-Host "Chatbot (5000):     $($chatbot.public_url)"
Write-Host ""
Write-Host "If URL changed, update these app constants:"
Write-Host "- sbms/app/src/main/java/com/example/sbms/api/ApiClient.java"
Write-Host "- sbms/app/src/main/java/com/example/sbms/ChatbotActivity.java"
Write-Host ""

