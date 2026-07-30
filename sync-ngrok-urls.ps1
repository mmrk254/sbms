$ErrorActionPreference = "Stop"

function Get-TunnelUrl {
    param(
        [Parameter(Mandatory = $true)][array]$Tunnels,
        [Parameter(Mandatory = $true)][string]$Name,
        [Parameter(Mandatory = $true)][int]$Port
    )
    $named = $Tunnels | Where-Object { $_.name -eq $Name } | Select-Object -First 1
    if ($named -and $named.public_url) { return $named.public_url }

    $byPort = $Tunnels | Where-Object { $_.config -and $_.config.addr -match "(:|^)$Port$" } | Select-Object -First 1
    if ($byPort -and $byPort.public_url) { return $byPort.public_url }

    return $null
}

function Replace-InFile {
    param(
        [Parameter(Mandatory = $true)][string]$Path,
        [Parameter(Mandatory = $true)][string]$Pattern,
        [Parameter(Mandatory = $true)][string]$Replacement
    )
    $text = [System.IO.File]::ReadAllText($Path)
    $updated = [System.Text.RegularExpressions.Regex]::Replace($text, $Pattern, $Replacement)
    if ($updated -ne $text) {
        [System.IO.File]::WriteAllText($Path, $updated)
        Write-Host "Updated: $Path"
    } else {
        Write-Host "No change: $Path"
    }
}

$repoRoot = $PSScriptRoot

try {
    $resp = Invoke-RestMethod -Uri "http://127.0.0.1:4040/api/tunnels" -Method Get
} catch {
    Write-Host "ngrok API unavailable on http://127.0.0.1:4040. Start ngrok first with: ngrok start --all"
    exit 1
}

$spring = Get-TunnelUrl -Tunnels $resp.tunnels -Name "springboot" -Port 8080

if (-not $spring) {
    Write-Host "Could not detect Spring tunnel (8080)."
    Write-Host "Detected tunnels:"
    $resp.tunnels | ForEach-Object { Write-Host " - $($_.name) -> $($_.public_url) (addr: $($_.config.addr))" }
    exit 1
}

if (-not $spring.EndsWith("/")) { $spring = "$spring/" }

$springNoSlash = $spring.TrimEnd("/")

$apiClient = Join-Path $repoRoot "sbms\app\src\main\java\com\example\sbms\api\ApiClient.java"
$login = Join-Path $repoRoot "sbms\app\src\main\java\com\example\sbms\LoginActivity.java"
$register = Join-Path $repoRoot "sbms\app\src\main\java\com\example\sbms\RegisterActivity.java"
$chatbotActivity = Join-Path $repoRoot "sbms\app\src\main\java\com\example\sbms\ChatbotActivity.java"
$chatActivity = Join-Path $repoRoot "sbms\app\src\main\java\com\example\sbms\activity\ChatActivity.java"
$productDetail = Join-Path $repoRoot "sbms\app\src\main\java\com\example\sbms\activity\ProductDetailActivity.java"

Replace-InFile -Path $apiClient `
    -Pattern 'return\s+"https://[^"]+/?";' `
    -Replacement ('return "' + $spring + '";')

Replace-InFile -Path $login `
    -Pattern 'else\s+return\s+"https://[^"]+/api/auth/";' `
    -Replacement ('else return "' + $spring + 'api/auth/";')

Replace-InFile -Path $register `
    -Pattern 'else\s+return\s+"https://[^"]+/api/auth/";' `
    -Replacement ('else return "' + $spring + 'api/auth/";')

Replace-InFile -Path $chatbotActivity `
    -Pattern 'AUTH_BASE_URL_DEVICE\s*=\s*"https://[^"]+/api/auth/";' `
    -Replacement ('AUTH_BASE_URL_DEVICE = "' + $spring + 'api/auth/";')

Replace-InFile -Path $chatbotActivity `
    -Pattern 'CHATBOT_BASE_URL_DEVICE\s*=\s*"https://[^"]+/";' `
    -Replacement ('CHATBOT_BASE_URL_DEVICE = "' + $spring + 'api/chatbot/";')

Replace-InFile -Path $chatActivity `
    -Pattern 'String\s+base\s*=\s*isEmulator\s*\?\s*"http://10\.0\.2\.2:8080"\s*:\s*"https://[^"]+";' `
    -Replacement ('String base = isEmulator ? "http://10.0.2.2:8080" : "' + $springNoSlash + '";')

Replace-InFile -Path $productDetail `
    -Pattern 'String\s+webLink\s*=\s*"https://[^"]+/order\?businessId=' `
    -Replacement ('String webLink = "' + $springNoSlash + '/order?businessId=')

Write-Host ""
Write-Host "Done."
Write-Host "Spring Boot URL: $spring"
Write-Host "Chatbot URL:     $($spring)api/chatbot/"

