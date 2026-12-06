<#
.SYNOPSIS
  启动本地 AI 服务（识图 8000 + 对话 8001）。
.DESCRIPTION
  目录与解释器一律按相对位置推导，换机器只需保证 birdAI 与本仓库同级，
  或用环境变量指定：
    BIRDAI_ROOT             birdAI 根目录
    BIRDAI_IMAGE_PYTHON     识图服务的 python.exe（需要 onnxruntime）
    BIRDAI_CHAT_PYTHON      对话服务的 python.exe（需要 torch + transformers）
  两个进程的 PID 写入 scripts\.ai-pids.json，stop-ai.ps1 据此关闭。
#>
param(
  [string]$BirdAiRoot = "",
  [int]$ImagePort = $(if ($env:BIRDAI_IMAGE_PORT) { [int]$env:BIRDAI_IMAGE_PORT } else { 8000 }),
  [int]$ChatPort = $(if ($env:BIRDAI_CHAT_PORT) { [int]$env:BIRDAI_CHAT_PORT } else { 8001 }),
  [switch]$SkipWait
)

$ErrorActionPreference = "Stop"
$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$root = Split-Path -Parent $scriptDir
$pidFile = Join-Path $scriptDir ".ai-pids.json"
$logDir = Join-Path $scriptDir "..\logs"
if (-not (Test-Path -LiteralPath $logDir)) { New-Item -ItemType Directory -Path $logDir -Force | Out-Null }

function Resolve-BirdAiRoot {
  param([string]$Given)
  if ($Given) {
    if (-not (Test-Path -LiteralPath $Given)) { throw "指定的 birdAI 目录不存在：$Given" }
    return (Resolve-Path -LiteralPath $Given).Path
  }
  if ($env:BIRDAI_ROOT -and (Test-Path -LiteralPath $env:BIRDAI_ROOT)) {
    return (Resolve-Path -LiteralPath $env:BIRDAI_ROOT).Path
  }
  foreach ($rel in @("..\birdAI", "birdAI", "..\..\birdAI")) {
    $cand = [IO.Path]::GetFullPath((Join-Path $root $rel))
    if (Test-Path -LiteralPath (Join-Path $cand "imageAI")) { return $cand }
  }
  throw "未找到 birdAI 目录。把 birdAI 放到本仓库同级，或设置环境变量 BIRDAI_ROOT。"
}

function Test-PythonModule {
  param([string]$Exe, [string]$Module)
  if (-not $Exe -or -not (Test-Path -LiteralPath $Exe)) { return $false }
  $prev = $ErrorActionPreference
  $ErrorActionPreference = "Continue"
  try {
    & $Exe -c "import $Module" *> $null
    return ($LASTEXITCODE -eq 0)
  } catch {
    return $false
  } finally {
    $ErrorActionPreference = $prev
  }
}

# 收集所有可尝试的解释器：环境变量 → 候选 → PATH → conda envs（相对探测，不写死盘符）
function Get-PythonCandidates {
  param([string[]]$Candidates)
  $list = New-Object System.Collections.ArrayList
  foreach ($c in $Candidates) {
    if ($c -and (Test-Path -LiteralPath $c)) { [void]$list.Add($c) }
  }
  $cmd = Get-Command python -ErrorAction SilentlyContinue
  if ($cmd) { [void]$list.Add($cmd.Source) }
  # conda / venv 根：环境变量优先，再从已知 python 反推，最后试用户目录下的常见安装位置
  $roots = New-Object System.Collections.ArrayList
  foreach ($b in @($env:CONDA_PREFIX, $CONDA_PREFIX)) { if ($b) { [void]$roots.Add($b) } }
  foreach ($e in @($env:CONDA_EXE, $CONDA_EXE)) {
    if ($e) { [void]$roots.Add((Split-Path -Parent (Split-Path -Parent $e))) }
  }
  foreach ($py in @($list)) {
    $p1 = Split-Path -Parent $py
    if ($p1) { [void]$roots.Add($p1) }
  }
  foreach ($u in @($env:USERPROFILE)) {
    if ($u) {
      [void]$roots.Add((Join-Path $u "anaconda3"))
      [void]$roots.Add((Join-Path $u "miniconda3"))
    }
  }
  foreach ($base in ($roots | Select-Object -Unique)) {
    if (-not $base) { continue }
    foreach ($envsDir in @((Join-Path $base "envs"), (Join-Path $base "..\envs"))) {
      if (-not (Test-Path -LiteralPath $envsDir)) { continue }
      Get-ChildItem -LiteralPath $envsDir -Directory -ErrorAction SilentlyContinue |
        ForEach-Object {
          $py = Join-Path $_.FullName "python.exe"
          if (Test-Path -LiteralPath $py) { [void]$list.Add($py) }
        }
    }
  }
  return ($list | Select-Object -Unique)
}

function Resolve-Python {
  param([string]$EnvName, [string[]]$Candidates, [string]$Module, [string]$Hint)
  $fromEnv = [Environment]::GetEnvironmentVariable($EnvName)
  if ($fromEnv -and (Test-Path -LiteralPath $fromEnv)) { return $fromEnv }
  foreach ($c in $Candidates) {
    if ($c -and (Test-Path -LiteralPath $c) -and (Test-PythonModule $c $Module)) { return $c }
  }
  foreach ($c in (Get-PythonCandidates $Candidates)) {
    if (Test-PythonModule $c $Module) { return $c }
  }
  throw "找不到装了 $Module 的 Python（$Hint）。设置环境变量 $EnvName 指向对应的 python.exe。"
}

function Test-PortBusy([int]$Port) {
  try { return [bool](Get-NetTCPConnection -LocalPort $Port -State Listen -ErrorAction Stop) }
  catch { return $false }
}

$BirdAiRoot = Resolve-BirdAiRoot $BirdAiRoot
$imageDir = Join-Path $BirdAiRoot "imageAI"
$chatDir = Join-Path $BirdAiRoot "serverAI"
if (-not (Test-Path -LiteralPath $imageDir)) { throw "找不到识图服务目录：$imageDir" }
if (-not (Test-Path -LiteralPath $chatDir)) { throw "找不到对话服务目录：$chatDir" }

$imagePython = Resolve-Python "BIRDAI_IMAGE_PYTHON" @(
  (Join-Path $imageDir ".venv\Scripts\python.exe"),
  (Join-Path $BirdAiRoot ".venv-image\Scripts\python.exe")
) "onnxruntime" "识图服务需要 onnxruntime"

$chatPython = Resolve-Python "BIRDAI_CHAT_PYTHON" @(
  (Join-Path $chatDir ".venv\Scripts\python.exe"),
  (Join-Path $BirdAiRoot ".venv-chat\Scripts\python.exe"),
  (Join-Path $BirdAiRoot ".venv\Scripts\python.exe")
) "transformers" "对话服务需要 torch 与 transformers（通常比识图环境大得多）"

Write-Host "birdAI 根目录：$BirdAiRoot" -ForegroundColor DarkGray
# 先读回旧 PID，避免「两个服务都已在运行」时把已有的记录覆盖成空对象
$pids = @{}
if (Test-Path -LiteralPath $pidFile) {
  try {
    $old = Get-Content -LiteralPath $pidFile -Raw -Encoding UTF8 | ConvertFrom-Json
    if ($old) {
      foreach ($prop in $old.PSObject.Properties) { $pids[$prop.Name] = $prop.Value }
    }
  } catch {
    Write-Host "[提示] 旧的 .ai-pids.json 无法解析，按空记录处理" -ForegroundColor DarkGray
  }
}

if (Test-PortBusy $ImagePort) {
  Write-Host "[跳过] 识图服务已在 $ImagePort 运行" -ForegroundColor Yellow
} else {
  Write-Host "[启动] 识图服务 http://127.0.0.1:$ImagePort" -ForegroundColor Cyan
  $env:PYTHONIOENCODING = "utf-8"
  $previousPythonPath = $env:PYTHONPATH
  # 只在识图子进程启动期间设置 PYTHONPATH，避免污染同进程随后拉起的对话服务
  $env:PYTHONPATH = Join-Path $imageDir "src"
  try {
    $p = Start-Process -FilePath $imagePython `
      -ArgumentList @("-m", "birdai.serve", "--host", "127.0.0.1", "--port", "$ImagePort") `
      -WorkingDirectory $imageDir -PassThru -WindowStyle Hidden `
      -RedirectStandardOutput (Join-Path $logDir "ai-image.out.log") `
      -RedirectStandardError (Join-Path $logDir "ai-image.err.log")
  } finally {
    $env:PYTHONPATH = $previousPythonPath
  }
  $pids.image = $p.Id
  Write-Host "        PID $($p.Id)  ($imagePython)"
}

if (Test-PortBusy $ChatPort) {
  Write-Host "[跳过] 对话服务已在 $ChatPort 运行" -ForegroundColor Yellow
} else {
  if ($ChatPort -ne 8001) {
    Write-Host "[提示] chat_service.py 固定监听 8001，-ChatPort $ChatPort 只影响下面的就绪探测" -ForegroundColor Yellow
  }
  Write-Host "[启动] 对话服务 http://127.0.0.1:8001（加载模型约 10 秒）" -ForegroundColor Cyan
  $env:PYTHONIOENCODING = "utf-8"
  $env:HF_HUB_OFFLINE = "1"
  $env:TRANSFORMERS_OFFLINE = "1"
  $env:BIRDAI_CHAT_PORT = "$ChatPort"
  $p = Start-Process -FilePath $chatPython `
    -ArgumentList @("chat_service.py") `
    -WorkingDirectory $chatDir -PassThru -WindowStyle Hidden `
    -RedirectStandardOutput (Join-Path $logDir "ai-chat.out.log") `
    -RedirectStandardError (Join-Path $logDir "ai-chat.err.log")
  $pids.chat = $p.Id
  Write-Host "        PID $($p.Id)  ($chatPython)"
}

if ($pids.Count -gt 0) {
  $pids | ConvertTo-Json | Set-Content -LiteralPath $pidFile -Encoding UTF8
}

if (-not $SkipWait) {
  foreach ($pair in @(@{ name = "识图"; port = $ImagePort }, @{ name = "对话"; port = $ChatPort })) {
    $ok = $false
    for ($i = 0; $i -lt 90; $i++) {
      Start-Sleep -Milliseconds 1000
      try {
        $r = Invoke-WebRequest -Uri "http://127.0.0.1:$($pair.port)/health" -TimeoutSec 3 -UseBasicParsing -ErrorAction Stop
        if ($r.StatusCode -eq 200) { $ok = $true; break }
      } catch { }
    }
    if ($ok) { Write-Host "[就绪] $($pair.name)服务 $($pair.port)" -ForegroundColor Green }
    else { Write-Host "[警告] $($pair.name)服务 $($pair.port) 90 秒内未响应" -ForegroundColor Red }
  }
}
