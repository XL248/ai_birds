$root = Split-Path -Parent $PSScriptRoot
$imageScript = Join-Path $PSScriptRoot "start-ai.ps1"
$chatScript = Join-Path $PSScriptRoot "start-ai-chat.ps1"

Start-Process -FilePath "powershell.exe" `
  -ArgumentList "-NoExit", "-ExecutionPolicy", "Bypass", "-File", "`"$imageScript`"" `
  -WorkingDirectory $root
Start-Sleep -Seconds 2
Start-Process -FilePath "powershell.exe" `
  -ArgumentList "-NoExit", "-ExecutionPolicy", "Bypass", "-File", "`"$chatScript`"" `
  -WorkingDirectory $root

Write-Host "Started image sidecar on 8100 and chat sidecar on 8101."
