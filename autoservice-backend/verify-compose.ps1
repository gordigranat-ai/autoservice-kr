$ErrorActionPreference = "Stop"
Set-Location $PSScriptRoot
& docker compose -f (Join-Path $PSScriptRoot "docker-compose.yml") ps
Write-Host ""
try {
    $health = Invoke-RestMethod -Uri "http://localhost:8081/actuator/health" -TimeoutSec 10
    Write-Host "Health: $($health.status)" -ForegroundColor Green
} catch {
    Write-Host "Health endpoint is not available: $($_.Exception.Message)" -ForegroundColor Yellow
}
Write-Host "Web UI:  http://localhost:8081/"
Write-Host "Swagger: http://localhost:8081/swagger-ui.html"
