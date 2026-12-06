param(
  [string]$AiRoot = "",
  [string]$Python = "",
  [int]$Port = 8001
)

if ([string]::IsNullOrWhiteSpace($AiRoot)) {
  $birdRoot = if ($env:BIRDAI_ROOT) { $env:BIRDAI_ROOT } else {
    [IO.Path]::GetFullPath((Join-Path (Split-Path -Parent (Split-Path -Parent $MyInvocation.MyCommand.Path)) "..\birdAI"))
  }
  $AiRoot = Join-Path $birdRoot "serverAI"
}


$ErrorActionPreference = "Stop"
if ([string]::IsNullOrWhiteSpace($Python)) {
  $venvPython = Join-Path (Split-Path -Parent $AiRoot) ".venv-chat\Scripts\python.exe"
  $Python = if (Test-Path -LiteralPath $venvPython) { $venvPython } else { "python" }
}
$service = Join-Path $AiRoot "chat_service.py"
$model = Join-Path $AiRoot "models\Qwen2.5-1.5B-Instruct"
if (-not (Test-Path -LiteralPath $service)) {
  throw "Chat service not found: $service"
}
if (-not (Test-Path -LiteralPath $model)) {
  throw "Qwen model not found: $model"
}

$env:BIRDAI_CHAT_HOST = "127.0.0.1"
$env:BIRDAI_CHAT_PORT = "$Port"
$env:PYTHONIOENCODING = "utf-8"
$env:HF_HUB_OFFLINE = "1"
$env:TRANSFORMERS_OFFLINE = "1"
Set-Location -LiteralPath $AiRoot

Write-Host "Starting bird chat sidecar: http://127.0.0.1:$Port"
Write-Host "CPU mode may take 10-40 seconds for the first answer."
& $Python -u $service
