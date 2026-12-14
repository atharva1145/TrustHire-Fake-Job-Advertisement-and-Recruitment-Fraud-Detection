$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot

$mvn = (Get-ChildItem "$env:USERPROFILE\.m2\wrapper\dists" -Recurse -Filter "mvn.cmd" -ErrorAction SilentlyContinue | Select-Object -First 1).FullName
if (-not $mvn) {
    $mvnCmd = Get-Command mvn -ErrorAction SilentlyContinue
    if ($mvnCmd) { $mvn = $mvnCmd.Source }
}
if (-not $mvn) {
    throw "Maven (mvn) not found in PATH or .m2 wrapper cache."
}

function Test-PortFree([int]$port) {
    try {
        $listener = [System.Net.Sockets.TcpListener]::new([System.Net.IPAddress]::Loopback, $port)
        $listener.Start()
        $listener.Stop()
        return $true
    } catch {
        return $false
    }
}

$backendPort = $null
foreach ($candidate in @(8080, 8081, 8085, 18080, 18081)) {
    if (Test-PortFree $candidate) {
        $backendPort = $candidate
        break
    }
}
if (-not $backendPort) {
    throw "No free port found among 8080, 8081, 8085, 18080, 18081."
}

Write-Host "Starting TrustHire NLP Worker on :8001..."
$nlpProc = Start-Process -FilePath "python" -ArgumentList "-m", "uvicorn", "app.main:app", "--host", "0.0.0.0", "--port", "8001" -WorkingDirectory "$root\nlp-worker" -PassThru

Write-Host "Starting TrustHire Spring Boot Backend on :$backendPort..."
$env:SERVER_PORT = "$backendPort"
$beProc = Start-Process -FilePath $mvn -ArgumentList "spring-boot:run" -WorkingDirectory "$root\backend" -PassThru

Write-Host "Starting TrustHire Frontend on :5173 (proxying /api -> http://localhost:$backendPort)..."
$env:VITE_API_TARGET = "http://localhost:$backendPort"
$feProc = Start-Process -FilePath "npm.cmd" -ArgumentList "run", "dev" -WorkingDirectory "$root\frontend" -PassThru

Write-Host ""
Write-Host "TrustHire services started:"
Write-Host "  NLP Worker PID : $($nlpProc.Id) -> http://localhost:8001/health"
Write-Host "  Backend PID    : $($beProc.Id) -> http://localhost:$backendPort/api/dashboard"
Write-Host "  Frontend PID   : $($feProc.Id) -> http://localhost:5173"
Write-Host "  Demo Admin     : admin / TrustHireAdmin!2026"
