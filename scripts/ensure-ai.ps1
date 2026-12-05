<#
.SYNOPSIS
  确保本地 AI 侧车（识图 8000 / 对话 8001）已启动。
.DESCRIPTION
  幂等：端口已在监听就跳过；否则用隐藏窗口执行 start-ai.ps1 -SkipWait，再轮询 /health 等就绪。
  供 start-all.ps1 与后端 AiSidecarAutostart 共用，避免两处各写一套探测逻辑。
  就绪返回 exit 0，超时返回 exit 1（调用方只提示、不阻断主流程）。
#>
param(
  [int]$ImagePort = 8000,
  [int]$ChatPort = 8001,
  [int]$WaitSeconds = 150,
  [switch]$SkipWait
)

$ErrorActionPreference = "Stop"
$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$startAi = Join-Path $scriptDir "start-ai.ps1"
if (-not (Test-Path -LiteralPath $startAi)) {
  Write-Host "[XX] 找不到 $startAi" -ForegroundColor Red
  exit 1
}

function Test-AiHealth {
  param([int]$Port)
  try {
    $r = Invoke-WebRequest -Uri "http://127.0.0.1:$Port/health" -TimeoutSec 2 -UseBasicParsing -ErrorAction Stop
    return ($r.StatusCode -eq 200)
  } catch {
    return $false
  }
}

if ((Test-AiHealth $ImagePort) -and (Test-AiHealth $ChatPort)) {
  Write-Host "    [跳过] AI 侧车已在运行（$ImagePort / $ChatPort）" -ForegroundColor Yellow
  exit 0
}

Write-Host "    [启动] AI 侧车 识图 $ImagePort / 对话 $ChatPort（首次加载模型约 15~25 秒）" -ForegroundColor Cyan
Start-Process -FilePath "powershell.exe" `
  -ArgumentList @("-NoProfile", "-ExecutionPolicy", "Bypass", "-WindowStyle", "Hidden",
                 "-File", $startAi, "-ImagePort", "$ImagePort", "-ChatPort", "$ChatPort", "-SkipWait") `
  -WindowStyle Hidden | Out-Null

if ($SkipWait) { exit 0 }

$deadline = (Get-Date).AddSeconds($WaitSeconds)
$nextReport = (Get-Date).AddSeconds(10)
while ((Get-Date) -lt $deadline) {
  Start-Sleep -Seconds 2
  $imageOk = Test-AiHealth $ImagePort
  $chatOk = Test-AiHealth $ChatPort
  if ($imageOk -and $chatOk) {
    Write-Host "    [就绪] 识图 $ImagePort / 对话 $ChatPort" -ForegroundColor Green
    exit 0
  }
  if ((Get-Date) -ge $nextReport) {
    $imageState = if ($imageOk) { "OK" } else { "..." }
    $chatState = if ($chatOk) { "OK" } else { "..." }
    Write-Host "           等待中 识图=$imageState 对话=$chatState" -ForegroundColor DarkGray
    $nextReport = (Get-Date).AddSeconds(10)
  }
}

Write-Host "    [警告] $WaitSeconds 秒内未就绪，详见 logs\ai-image.out.log / logs\ai-chat.out.log" -ForegroundColor Red
exit 1
