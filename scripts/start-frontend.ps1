
$ErrorActionPreference = "Stop"
$Root        = Split-Path -Parent $PSScriptRoot
$FrontendDir = Join-Path $Root "qimo-frontend"

function Write-Step([string]$Text) { Write-Host ""; Write-Host "==> $Text" -ForegroundColor Cyan }
function Write-Ok([string]$Text)   { Write-Host "    [OK] $Text" -ForegroundColor Green }
function Write-Warn2([string]$Text){ Write-Host "    [!!] $Text" -ForegroundColor Yellow }
function Write-Err([string]$Text)  { Write-Host "    [XX] $Text" -ForegroundColor Red }

Write-Step "启动前端"

$nodeCmd = Get-Command node -ErrorAction SilentlyContinue
if (-not $nodeCmd) { Write-Err "未找到 node（需要 18 及以上）"; exit 1 }
$nodeVer = (& node --version)
Write-Ok ("node " + $nodeVer)

Push-Location $FrontendDir
try {
    if (-not (Test-Path "node_modules")) {
        Write-Step "首次运行，安装依赖（可能需要几分钟）"
        & npm install
        if ($LASTEXITCODE -ne 0) { Write-Err "npm install 失败"; exit 1 }
    }
    Write-Host ""
    Write-Host "  前端地址 : http://127.0.0.1:5173" -ForegroundColor DarkGray
    Write-Host "  /api/** 自动代理到 http://localhost:8080" -ForegroundColor DarkGray
    Write-Host "  停止服务 : Ctrl+C" -ForegroundColor DarkGray
    Write-Host ""
    & npm run dev
} finally {
    Pop-Location
}
