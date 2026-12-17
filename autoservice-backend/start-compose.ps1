param(
    [int]$WaitTimeoutSeconds = 420
)

$ErrorActionPreference = "Stop"
$ProjectRoot = $PSScriptRoot
$ComposePath = Join-Path $ProjectRoot "docker-compose.yml"
$EnvPath = Join-Path $ProjectRoot ".env"

Set-Location $ProjectRoot

if (-not (Test-Path $ComposePath)) { throw "docker-compose.yml not found: $ComposePath" }
if (-not (Test-Path $EnvPath)) { throw ".env not found. Run .\init-env.ps1 or create it from .env.example" }

Write-Host "Starting AutoService backend (PostgreSQL + Spring Boot)..." -ForegroundColor Cyan
& docker compose -f $ComposePath up -d --wait --wait-timeout $WaitTimeoutSeconds
if ($LASTEXITCODE -ne 0) {
    Write-Host "Startup failed. Backend logs:" -ForegroundColor Red
    & docker compose -f $ComposePath logs --tail 160 backend
    exit $LASTEXITCODE
}

function Read-DotEnv([string]$Path) {
    $values = @{}
    foreach ($line in Get-Content -LiteralPath $Path) {
        $t = $line.Trim()
        if (-not $t -or $t.StartsWith("#")) { continue }
        $eq = $t.IndexOf("=")
        if ($eq -lt 1) { continue }
        $values[$t.Substring(0, $eq).Trim()] = $t.Substring($eq + 1).Trim()
    }
    return $values
}

$e = Read-DotEnv $EnvPath
$appPort = if ($e.ContainsKey("APP_PORT")) { $e["APP_PORT"] } else { "8081" }
$pgPort = if ($e.ContainsKey("POSTGRES_PORT")) { $e["POSTGRES_PORT"] } else { "55434" }
$pgDb = if ($e.ContainsKey("POSTGRES_DB")) { $e["POSTGRES_DB"] } else { "autoservice" }
$admin = if ($e.ContainsKey("BOOTSTRAP_ADMIN_EMAIL")) { $e["BOOTSTRAP_ADMIN_EMAIL"] } else { "admin@autoservice.local" }

Write-Host ""
Write-Host "============================================================" -ForegroundColor Green
Write-Host " AUTOSERVICE BACKEND IS READY" -ForegroundColor Green
Write-Host "============================================================" -ForegroundColor Green
Write-Host " Web UI:           http://localhost:$appPort/"
Write-Host " Swagger UI:       http://localhost:$appPort/swagger-ui.html"
Write-Host " REST API:         http://localhost:$appPort/api"
Write-Host " OpenAPI JSON:     http://localhost:$appPort/v3/api-docs"
Write-Host " Health:           http://localhost:$appPort/actuator/health"
Write-Host " PostgreSQL JDBC:  jdbc:postgresql://localhost:$pgPort/$pgDb"
Write-Host " Admin login:      $admin"
Write-Host "============================================================" -ForegroundColor Green
Write-Host "Passwords and JWT secrets are not printed." -ForegroundColor DarkGray
Write-Host ""

& docker compose -f $ComposePath ps
