<#
.SYNOPSIS
  关闭由 start-ai.ps1 拉起的本地 AI 服务。
#>
param(
  [int]$ImagePort = 8000,
  [int]$ChatPort = 8001
)

$ErrorActionPreference = "Continue"
$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$pidFile = Join-Path $scriptDir ".ai-pids.json"

function Stop-Tree {
  param([int]$ProcessId, [string]$Label)
  try {
    Get-Process -Id $ProcessId -ErrorAction Stop | Out-Null
    Write-Host "[停止] $Label PID $ProcessId" -ForegroundColor Cyan
    Get-CimInstance Win32_Process -Filter "ParentProcessId=$ProcessId" -ErrorAction SilentlyContinue |
      ForEach-Object { Stop-Process -Id $_.ProcessId -Force -ErrorAction SilentlyContinue }
    Stop-Process -Id $ProcessId -Force -ErrorAction SilentlyContinue
  } catch {
    Write-Host "[跳过] $Label PID $ProcessId 已不存在" -ForegroundColor DarkGray
  }
}

if (Test-Path -LiteralPath $pidFile) {
  $saved = Get-Content -LiteralPath $pidFile -Raw | ConvertFrom-Json
  if ($saved.image) { Stop-Tree ([int]$saved.image) "识图服务" }
  if ($saved.chat) { Stop-Tree ([int]$saved.chat) "对话服务" }
  Remove-Item -LiteralPath $pidFile -Force -ErrorAction SilentlyContinue
}

foreach ($port in @($ImagePort, $ChatPort)) {
  $conns = Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue
  foreach ($c in $conns) { Stop-Tree ([int]$c.OwningProcess) "端口 $port 占用进程" }
}

Write-Host "[完成] AI 服务已关闭" -ForegroundColor Green
