param(
  [Parameter(Mandatory = $true)]
  [string]$AiRoot,
  [string]$Python = "python",
  [int]$Port = 8001
)

$ErrorActionPreference = "Stop"
$serveModule = Join-Path $AiRoot "src\birdai\serve.py"
if (-not (Test-Path -LiteralPath $serveModule)) {
  throw "未找到 AI 模型目录：$AiRoot"
}

$env:PYTHONPATH = Join-Path $AiRoot "src"
$env:PYTHONIOENCODING = "utf-8"
Set-Location -LiteralPath $AiRoot

Write-Host "启动鸟类识别 sidecar：http://127.0.0.1:$Port"
& $Python -u -m birdai.serve --host 127.0.0.1 --port $Port
