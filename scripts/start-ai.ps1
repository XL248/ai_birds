param(
  [string]$AiRoot = "D:\birdAI\imageAI",
  [string]$Python = "",
  [int]$Port = 8100
)

$ErrorActionPreference = "Stop"
if ([string]::IsNullOrWhiteSpace($Python)) {
  $venvPython = Join-Path (Split-Path -Parent $AiRoot) ".venv-image\Scripts\python.exe"
  $Python = if (Test-Path -LiteralPath $venvPython) { $venvPython } else { "python" }
}
$serveModule = Join-Path $AiRoot "src\birdai\serve.py"
if (-not (Test-Path -LiteralPath $serveModule)) {
  throw "AI model directory not found: $AiRoot"
}

$env:PYTHONPATH = Join-Path $AiRoot "src"
$env:PYTHONIOENCODING = "utf-8"
Set-Location -LiteralPath $AiRoot

Write-Host "Starting bird image sidecar: http://127.0.0.1:$Port"
& $Python -u -m birdai.serve --host 127.0.0.1 --port $Port
