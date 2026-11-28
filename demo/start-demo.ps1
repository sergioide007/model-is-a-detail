param(
    [string]$Chain = "fake",
    [switch]$StopExisting
)

$ErrorActionPreference = "Stop"
$DemoDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$JavaDir = Split-Path -Parent $DemoDir
$RepoRoot = Split-Path -Parent $JavaDir
$FrontendDir = Join-Path $RepoRoot "frontend"
$IssuerDir = Join-Path $JavaDir "target\dev-issuer"
$Jar = Join-Path $JavaDir "target\model-is-a-detail-1.0.0-SNAPSHOT.jar"

if ($StopExisting) {
    Get-NetTCPConnection -LocalPort 8080, 5173 -ErrorAction SilentlyContinue |
        Select-Object -ExpandProperty OwningProcess -Unique |
        ForEach-Object { Stop-Process -Id $_ -Force -ErrorAction SilentlyContinue }
}

if (-not (Test-Path $Jar)) {
    Write-Host "Compilando JAR de backend..." -ForegroundColor Cyan
    Push-Location $JavaDir
    .\mvnw.cmd -q -B -DskipTests package
    Pop-Location
}

node (Join-Path $DemoDir "tokens.js") init $IssuerDir | Out-Null
$RosaToken = node (Join-Path $DemoDir "tokens.js") mint $IssuerDir rosa customer 3600
$AnalystToken = node (Join-Path $DemoDir "tokens.js") mint $IssuerDir ana.torres compliance_analyst 3600
$OpsToken = node (Join-Path $DemoDir "tokens.js") mint $IssuerDir ops operations 3600

$PubKeyPath = ($IssuerDir -replace '\\', '/') + "/public.pem"
Write-Host "Iniciando backend Java en http://localhost:8080 (llm.chain=$Chain)..." -ForegroundColor Cyan
$BackendProc = Start-Process -FilePath "java" -ArgumentList @(
    "-jar", $Jar,
    "--llm.chain=$Chain",
    "--security.issuer=urn:model-is-a-detail:dev-issuer",
    "--security.public-key-location=file:$PubKeyPath"
) -WorkingDirectory $JavaDir -PassThru

$Ready = $false
for ($i = 0; $i -lt 30; $i++) {
    try {
        $resp = Invoke-WebRequest -Uri "http://localhost:8080/actuator/health/readiness" -UseBasicParsing -TimeoutSec 2
        if ($resp.StatusCode -eq 200) { $Ready = $true; break }
    } catch {}
    Start-Sleep -Seconds 1
}

if (-not $Ready) {
    Stop-Process -Id $BackendProc.Id -Force -ErrorAction SilentlyContinue
    throw "El backend no respondió en http://localhost:8080/actuator/health/readiness"
}

Write-Host "Backend listo. Tokens generados en memoria para la UI." -ForegroundColor Green
Write-Host "Abriendo frontend en http://localhost:5173 (Ctrl+C para detener frontend; cierra proceso $($BackendProc.Id) al terminar)..." -ForegroundColor Yellow

$env:VITE_DEV_TOKEN = $RosaToken
$env:VITE_ANALYST_TOKEN = $AnalystToken
$env:VITE_OPS_TOKEN = $OpsToken

Push-Location $FrontendDir
try {
    npm run dev
} finally {
    Pop-Location
    Stop-Process -Id $BackendProc.Id -Force -ErrorAction SilentlyContinue
}
