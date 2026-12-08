# 批量启动 massage 微服务（基础设施已就绪：MySQL/Redis/Qdrant/Nacos/Sentinel）
# 用法：powershell -ExecutionPolicy Bypass -File scripts/start-services.ps1
$ErrorActionPreference = 'Continue'
$root = Split-Path -Parent $PSScriptRoot
$logDir = Join-Path $root 'data\svc-logs'
if (-not (Test-Path -LiteralPath $logDir)) { New-Item -ItemType Directory -Path $logDir | Out-Null }

$services = @(
    @{ dir='user-service';      port=0;   log='user-service.log' },
    @{ dir='trade-service';     port=8105; log='trade-service.log' },
    @{ dir='technician-service'; port=0;   log='technician-service.log' },
    @{ dir='ops-service';       port=0;   log='ops-service.log' },
    @{ dir='api-gateway';       port=8000; log='api-gateway.log' },
    @{ dir='ai-service';        port=8107; log='ai-service.log' }
)

foreach ($svc in $services) {
    $dir = Join-Path $root "backend\$($svc.dir)"
    $log = Join-Path $logDir $svc.log
    # 检查端口是否已被占用（已启动则跳过）
    $already = $false
    if ($svc.port -gt 0) {
        $c = Get-NetTCPConnection -State Listen -LocalPort $svc.port -ErrorAction SilentlyContinue
        if ($c) { $already = $true }
    }
    if ($already) {
        Write-Output "[skip] $($svc.dir) 已在运行(port=$($svc.port))"
        continue
    }
    Write-Output "[start] $($svc.dir) ..."
    Start-Process -FilePath 'D:\apache-maven-3.9.15\bin\mvn.cmd' `
        -ArgumentList 'spring-boot:run','-Dspring-boot.run.jvmArguments=-Dfile.encoding=UTF-8' `
        -WorkingDirectory $dir -RedirectStandardOutput $log -RedirectStandardError "$log.err" `
        -WindowStyle Hidden
    Start-Sleep -Seconds 3
}

Write-Output "启动命令已发出，等待端口就绪..."
$deadline = (Get-Date).AddMinutes(4)
foreach ($svc in $services) {
    if ($svc.port -le 0) { continue }
    while ((Get-Date) -lt $deadline) {
        $c = Get-NetTCPConnection -State Listen -LocalPort $svc.port -ErrorAction SilentlyContinue
        if ($c) { Write-Output "[ok] $($svc.dir) -> port $($svc.port) UP"; break }
        Start-Sleep -Seconds 5
    }
}
Write-Output "DONE"
