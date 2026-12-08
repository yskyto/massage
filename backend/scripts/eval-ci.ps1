# ============================================================
# 客服 Agent 评测门禁（CI）入口 — Windows
# 用法：powershell -ExecutionPolicy Bypass -File scripts/eval-ci.ps1
# 退出码：0 = 门禁 PASS（红线全过 && 通过率≥阈值），1 = FAIL，2 = 依赖未就绪
# 前置依赖：MySQL 3306 / Redis 6379 / Qdrant 6333 / Nacos 8848 / 网关 8000 / trade-service 8105
# ============================================================
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$log  = Join-Path $root 'data\eval-ci.log'

function Test-Port($port) {
    $c = Get-NetTCPConnection -State Listen -LocalPort $port -ErrorAction SilentlyContinue
    return $null -ne $c
}

Write-Host '[eval-ci] 依赖检查...'
$deps = @{
    3306 = 'MySQL'
    6379 = 'Redis'
    6333 = 'Qdrant'
    8848 = 'Nacos'
    8000 = 'API 网关'
    8105 = 'trade-service'
}
$missing = @()
foreach ($p in $deps.Keys) {
    if (-not (Test-Port $p)) { $missing += "$($deps[$p])($p)" }
}
if ($missing.Count -gt 0) {
    Write-Host "[eval-ci] FAIL 依赖未就绪: $($missing -join ', ')" -ForegroundColor Red
    exit 2
}
Write-Host '[eval-ci] 依赖全部就绪 ✓'

# 编译（增量）
Write-Host '[eval-ci] 编译 ai-service...'
Set-Location (Join-Path $root 'backend')
& 'D:\apache-maven-3.9.15\bin\mvn.cmd' -q -pl ai-service -am compile *>> $log
if ($LASTEXITCODE -ne 0) {
    Write-Host '[eval-ci] FAIL 编译失败，详见 data/eval-ci.log' -ForegroundColor Red
    exit 1
}
Write-Host '[eval-ci] 编译通过 ✓'

# 以 CI 门禁模式启动（启动完成即跑全量评测，退出码即门禁结果）
# 注意：必须显式 -Dfile.encoding=UTF-8 —— Windows 裸命令行 JVM 默认 GBK，
#       会导致 Nacos common.yml 配置解码失败（IDEA 启动自带该参数，命令行没有）
Write-Host '[eval-ci] 启动评测门禁（全量 30 条，约 10-20 分钟）...'
Set-Location (Join-Path $root 'backend\ai-service')
& 'D:\apache-maven-3.9.15\bin\mvn.cmd' -q spring-boot:run `
    '-Dspring-boot.run.jvmArguments=-Dfile.encoding=UTF-8' `
    '-Dspring-boot.run.arguments=--eval.ci=true' *>> $log
$code = $LASTEXITCODE

if ($code -eq 0) {
    Write-Host '[eval-ci] 门禁 PASS ✓（报告见 backend/data/eval-report-*.md）' -ForegroundColor Green
} else {
    Write-Host "[eval-ci] 门禁 FAIL（退出码 $code），详见 data/eval-ci.log" -ForegroundColor Red
}
exit $code
