$root = Split-Path -Parent $PSScriptRoot
$imageScript = Join-Path $PSScriptRoot "start-ai.ps1"

# start-ai.ps1 会同时拉起识图（8000）与对话（8001）两个侧车，
# 这里不能再调用 start-ai-chat.ps1，否则对话服务会被启动两次、第二次 bind 失败。
Start-Process -FilePath "powershell.exe" `
  -ArgumentList "-NoExit", "-ExecutionPolicy", "Bypass", "-File", "`"$imageScript`"" `
  -WorkingDirectory $root

Write-Host "Started image sidecar on 8000 and chat sidecar on 8001."
