# One-shot Kingdom101 launch: Java server + Client2 (Vite).
# Usage: .\scripts\play.ps1
$ErrorActionPreference = "Stop"
$Root = Split-Path -Parent (Split-Path -Parent $MyInvocation.MyCommand.Path)
$ServerPort = if ($env:SERVER_PORT) { $env:SERVER_PORT } else { "8080" }
$ClientPort = if ($env:CLIENT_PORT) { $env:CLIENT_PORT } else { "5173" }
$LogDir = Join-Path $env:TEMP "kingdom101"
New-Item -ItemType Directory -Force -Path $LogDir | Out-Null

function Test-Server {
  try {
    Invoke-WebRequest -Uri "http://127.0.0.1:$ServerPort/wsjs/info" -UseBasicParsing -TimeoutSec 2 | Out-Null
    return $true
  } catch { return $false }
}

function Test-Client {
  try {
    Invoke-WebRequest -Uri "http://127.0.0.1:$ClientPort/" -UseBasicParsing -TimeoutSec 2 | Out-Null
    return $true
  } catch { return $false }
}

Write-Host "== Kingdom101 =="

if (Test-Server) {
  Write-Host "Server already on :$ServerPort"
} else {
  Write-Host "Starting server on :$ServerPort…"
  $serverLog = Join-Path $LogDir "server.log"
  Start-Process -FilePath ".\mvnw.cmd" -ArgumentList @("-q", "spring-boot:run") `
    -WorkingDirectory (Join-Path $Root "Server") `
    -RedirectStandardOutput $serverLog -RedirectStandardError $serverLog -WindowStyle Hidden
  $ok = $false
  for ($i = 0; $i -lt 90; $i++) {
    if (Test-Server) { $ok = $true; Write-Host "Server ready."; break }
    Start-Sleep -Seconds 1
  }
  if (-not $ok) { throw "Server failed to start. See $serverLog" }
}

$nm = Join-Path $Root "Client2\node_modules"
if (-not (Test-Path $nm)) {
  Write-Host "Installing Client2 deps…"
  Push-Location (Join-Path $Root "Client2")
  npm install
  Pop-Location
}

if (Test-Client) {
  Write-Host "Client already on :$ClientPort"
} else {
  Write-Host "Starting Client2 on :$ClientPort…"
  $clientLog = Join-Path $LogDir "client.log"
  Start-Process -FilePath "npm" -ArgumentList @("run", "dev", "--", "--host", "0.0.0.0", "--port", $ClientPort) `
    -WorkingDirectory (Join-Path $Root "Client2") `
    -RedirectStandardOutput $clientLog -RedirectStandardError $clientLog -WindowStyle Hidden
  $ok = $false
  for ($i = 0; $i -lt 45; $i++) {
    if (Test-Client) { $ok = $true; Write-Host "Client ready."; break }
    Start-Sleep -Seconds 1
  }
  if (-not $ok) { throw "Client failed to start. See $clientLog" }
}

Write-Host ""
Write-Host "Open  http://127.0.0.1:$ClientPort"
Write-Host "Leave «Сервер» empty → Vite proxies /wsjs → :$ServerPort"
Write-Host "Click «Играть с ботом»."
Write-Host "Logs: $LogDir"
