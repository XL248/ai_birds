<#
.SYNOPSIS
  一键关闭：前端 / 后端 / 两个 AI 服务。
#>
param(
  [int]$BackendPort = 8080,
  [int]$FrontendPort = 5173
)

$ErrorActionPreference = "Continue"
$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path

Write-Host "==> 关闭 AI 服务" -ForegroundColor Cyan
& (Join-Path $scriptDir "stop-ai.ps1")

foreach ($pair in @(@{ name = "前端"; port = $FrontendPort }, @{ name = "后端"; port = $BackendPort })) {
  $conns = Get-NetTCPConnection -LocalPort $pair.port -State Listen -ErrorAction SilentlyContinue
  foreach ($c in $conns) {
    Write-Host "[停止] $($pair.name) PID $($c.OwningProcess)" -ForegroundColor Cyan
    Get-CimInstance Win32_Process -Filter "ParentProcessId=$($c.OwningProcess)" -ErrorAction SilentlyContinue |
      ForEach-Object { Stop-Process -Id $_.ProcessId -Force -ErrorAction SilentlyContinue }
    Stop-Process -Id $c.OwningProcess -Force -ErrorAction SilentlyContinue
  }
  if (-not $conns) { Write-Host "[跳过] $($pair.name)（$($pair.port) 未监听）" -ForegroundColor DarkGray }
}

Write-Host ""
Write-Host "全部服务已关闭" -ForegroundColor Green
