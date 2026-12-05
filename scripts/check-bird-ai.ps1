param(
  [string]$AiRoot = "",
  [string]$ImageBaseUrl = "http://127.0.0.1:8000",
  [string]$ChatBaseUrl = "http://127.0.0.1:8001",
  [string]$BackendBaseUrl = "http://127.0.0.1:8080",
  [switch]$RequireBackend
)

if ([string]::IsNullOrWhiteSpace($AiRoot)) {
  $AiRoot = if ($env:BIRDAI_ROOT) { $env:BIRDAI_ROOT } else {
    [IO.Path]::GetFullPath((Join-Path (Split-Path -Parent (Split-Path -Parent $MyInvocation.MyCommand.Path)) "..\birdAI"))
  }
}


$ErrorActionPreference = "Stop"
$failures = New-Object System.Collections.Generic.List[string]
$warnings = New-Object System.Collections.Generic.List[string]

function Write-Pass([string]$message) {
  Write-Host "[PASS] $message" -ForegroundColor Green
}

function Write-Fail([string]$message) {
  $failures.Add($message)
  Write-Host "[FAIL] $message" -ForegroundColor Red
}

function Write-Warn([string]$message) {
  $warnings.Add($message)
  Write-Host "[WARN] $message" -ForegroundColor Yellow
}

function Check-Path([string]$path, [string]$label) {
  if (Test-Path -LiteralPath $path) {
    Write-Pass "$label : $path"
  } else {
    Write-Fail "$label missing: $path"
  }
}

function Read-Health([string]$uri, [string]$label) {
  try {
    $health = Invoke-RestMethod -Uri "$uri/health" -TimeoutSec 8
    if ($health.model_ready -eq $true) {
      Write-Pass "$label is online and ready"
    } else {
      Write-Fail "$label is online but not ready: $($health.model_error)"
    }
    return $health
  } catch {
    Write-Fail "$label cannot connect: $uri/health"
    return $null
  }
}

Write-Host "`nBird AI environment check`n" -ForegroundColor Cyan

$imagePython = Join-Path $AiRoot ".venv-image\Scripts\python.exe"
$chatPython = Join-Path $AiRoot ".venv-chat\Scripts\python.exe"
Check-Path $imagePython "Image Python"
Check-Path $chatPython "Chat Python"
Check-Path (Join-Path $AiRoot "imageAI\src\birdai\serve.py") "Image service entry"
Check-Path (Join-Path $AiRoot "imageAI\deliverables\birds.onnx") "Image model"
Check-Path (Join-Path $AiRoot "serverAI\chat_service.py") "Chat service entry"
Check-Path (Join-Path $AiRoot "serverAI\models\Qwen2.5-1.5B-Instruct") "Qwen model directory"

if ([string]::IsNullOrWhiteSpace($env:APP_JWT_SECRET)) {
  Write-Warn "APP_JWT_SECRET is not set in this terminal; verify the IDEA run configuration"
} elseif ($env:APP_JWT_SECRET.Length -lt 32 -or $env:APP_JWT_SECRET -like "CHANGE_ME*") {
  Write-Fail "APP_JWT_SECRET is a placeholder or shorter than 32 bytes"
} else {
  Write-Pass "APP_JWT_SECRET is set"
}

$imageHealth = Read-Health $ImageBaseUrl "Image service"
$chatHealth = Read-Health $ChatBaseUrl "Chat service"

try {
  $backend = Invoke-RestMethod -Uri "$BackendBaseUrl/api/health" -TimeoutSec 8
  if ($backend.success -eq $true) {
    Write-Pass "Backend is online: $BackendBaseUrl"
  } else {
    Write-Fail "Backend health check failed: $BackendBaseUrl"
  }
} catch {
  if ($RequireBackend) {
    Write-Fail "Backend cannot connect: $BackendBaseUrl/api/health"
  } else {
    Write-Warn "Backend is not running; add -RequireBackend to treat this as a failure"
  }
}

if ($failures.Count -gt 0) {
  Write-Host "`nCheck failed: $($failures.Count) failure(s), $($warnings.Count) warning(s)" -ForegroundColor Red
  exit 1
}

Write-Host "`nCheck passed: AI files and services are ready" -ForegroundColor Green
if ($warnings.Count -gt 0) {
  Write-Host "$($warnings.Count) warning(s) require attention." -ForegroundColor Yellow
}
