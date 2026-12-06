
$ErrorActionPreference = "Stop"
$Root        = Split-Path -Parent $PSScriptRoot
$BackendDir  = Join-Path $Root "qimo-backend"
$FrontendDir = Join-Path $Root "qimo-frontend"

function Write-Step([string]$Text) { Write-Host ""; Write-Host "==> $Text" -ForegroundColor Cyan }
function Write-Ok([string]$Text)   { Write-Host "    [OK] $Text" -ForegroundColor Green }
function Write-Warn2([string]$Text){ Write-Host "    [!!] $Text" -ForegroundColor Yellow }
function Write-Err([string]$Text)  { Write-Host "    [XX] $Text" -ForegroundColor Red }

# 读 JDK 大版本号：优先读 <home>\release 文件，避免调用 java -version 触发 stderr 误判
function Get-JdkMajor([string]$HomePath) {
    $release = Join-Path $HomePath "release"
    if (Test-Path $release) {
        $text = Get-Content -Path $release -Raw -ErrorAction SilentlyContinue
        if ($text -match 'JAVA_VERSION="(?<v>\d+)') { return [int]$Matches['v'] }
    }
    $exe = Join-Path $HomePath "bin\java.exe"
    if (Test-Path $exe) {
        $prev = $ErrorActionPreference
        $ErrorActionPreference = "Continue"
        try {
            $out = (& $exe -version 2>&1 | Out-String)
            if ($out -match '"(?<v>\d+)') { return [int]$Matches['v'] }
        } catch {
        } finally {
            $ErrorActionPreference = $prev
        }
    }
    return 0
}

function Find-Jdk17 {
    $candidates = New-Object System.Collections.ArrayList
    if ($env:JAVA_HOME) { [void]$candidates.Add($env:JAVA_HOME) }

    $jdkRoot = Join-Path $env:USERPROFILE ".jdks"
    Get-ChildItem -Path $jdkRoot -Directory -ErrorAction SilentlyContinue |
        Where-Object { $_.Name -match '(17|21|22|23)' } |
        ForEach-Object { [void]$candidates.Add($_.FullName) }

    $fromPath = Get-Command java -ErrorAction SilentlyContinue
    if ($fromPath -and $fromPath.Source) {
        $homeGuess = Split-Path -Parent (Split-Path -Parent $fromPath.Source)
        if ($homeGuess) { [void]$candidates.Add($homeGuess) }
    }

    $pfRoots = @($env:ProgramFiles, ${env:ProgramFiles(x86)}) | Where-Object { $_ -and (Test-Path $_) }
    foreach ($base in @($pfRoots | ForEach-Object { Join-Path $_ "Java" }
                        $pfRoots | ForEach-Object { Join-Path $_ "Eclipse Adoptium" }
                        $pfRoots | ForEach-Object { Join-Path $_ "Microsoft" }
                        $pfRoots | ForEach-Object { Join-Path $_ "Zulu" })) {
        Get-ChildItem -Path $base -Directory -ErrorAction SilentlyContinue |
            Where-Object { $_.Name -match 'jdk-?(17|21|22|23)' } |
            ForEach-Object { [void]$candidates.Add($_.FullName) }
    }

    foreach ($c in ($candidates | Select-Object -Unique)) {
        if (-not $c) { continue }
        if (-not (Test-Path (Join-Path $c "bin\java.exe"))) { continue }
        $major = Get-JdkMajor $c
        if ($major -ge 17) { return @{ Home = $c; Major = $major } }
    }
    return $null
}

function Find-Maven {
    $cmd = Get-Command mvn -ErrorAction SilentlyContinue
    if ($cmd) { return $cmd.Source }
    $wrapper = Join-Path $env:USERPROFILE ".m2\wrapper\dists"
    if (Test-Path $wrapper) {
        $exe = Get-ChildItem -Path $wrapper -Filter "mvn.cmd" -Recurse -ErrorAction SilentlyContinue |
               Sort-Object FullName -Descending | Select-Object -First 1
        if ($exe) { return $exe.FullName }
    }
    return $null
}

function Test-MysqlPort {
    try {
        $conn = Get-NetTCPConnection -LocalPort 3306 -State Listen -ErrorAction SilentlyContinue
        return [bool]$conn
    } catch {
        return $false
    }
}

Write-Host "============================================================"
Write-Host "  羽翼守望者 · 一键启动（AI + 后端 + 前端）"
Write-Host "============================================================"

$jdk = Find-Jdk17
if (-not $jdk) { Write-Err "未找到 JDK 17+"; exit 1 }
$mvn = Find-Maven
if (-not $mvn) { Write-Err "未找到 mvn"; exit 1 }
if (-not (Get-Command node -ErrorAction SilentlyContinue)) { Write-Err "未找到 node"; exit 1 }
$localCfg = Join-Path $BackendDir "src\main\resources\application-local.properties"
if (-not (Test-Path $localCfg)) {
    Write-Err ("缺少 " + $localCfg + "（本地数据库口令与 JWT 密钥，已被 .gitignore 忽略）")
    Write-Err ("请先复制模板：copy `"$BackendDir\src\main\resources\application-local.properties.example`" `"$localCfg`"，再按需填写 DB_PASSWORD / 端口")
    exit 1
}

Write-Ok ("JDK " + $jdk.Major + " / " + $jdk.Home)
Write-Ok ("Maven " + $mvn)
if (Test-MysqlPort) { Write-Ok "MySQL 3306 正常" } else { Write-Warn2 "MySQL 3306 未监听，后端将降级启动" }

Write-Step "1/3 启动本地 AI 服务（识图 8000 / 对话 8001）"
try {
    & (Join-Path $PSScriptRoot "ensure-ai.ps1")
    if ($LASTEXITCODE -eq 0) {
        Write-Ok "AI 服务已就绪"
    } else {
        Write-Warn2 ("AI 服务未在预期时间内就绪（exit " + $LASTEXITCODE + "）")
        Write-Warn2 "后端启动时还会再自动拉一次，页面里稍等片刻即可"
    }
} catch {
    Write-Warn2 ("AI 服务启动失败：" + $_.Exception.Message)
    Write-Warn2 "后端仍会启动，只是「问AI」和拍照识图会降级"
}

Write-Step "2/3 启动后端（新窗口）"
$backendCmd = "`$env:JAVA_HOME='$($jdk.Home)'; `$env:PATH='$(Join-Path $jdk.Home "bin");' + `$env:PATH; Set-Location '$BackendDir'; & '$mvn' -B spring-boot:run"
Start-Process -FilePath "powershell.exe" -ArgumentList "-NoExit","-NoProfile","-Command",$backendCmd -WorkingDirectory $BackendDir
Write-Ok "后端窗口已打开"

$ready = $false
for ($i = 0; $i -lt 90; $i++) {
    Start-Sleep -Seconds 1
    try {
        $resp = Invoke-WebRequest -Uri "http://localhost:8080/api/health" -TimeoutSec 2 -UseBasicParsing -ErrorAction Stop
        if ($resp.StatusCode -eq 200) { $ready = $true; break }
    } catch {
    }
}
if ($ready) { Write-Ok "后端已就绪 http://localhost:8080/api/health" }
else { Write-Warn2 "90 秒内未探到 /api/health，请查看后端窗口日志" }

Write-Step "3/3 启动前端（新窗口）"
if (-not (Test-Path (Join-Path $FrontendDir "node_modules"))) {
    Write-Warn2 "安装前端依赖，可能需要几分钟"
    Push-Location $FrontendDir
    & npm install
    Pop-Location
}
Start-Process -FilePath "powershell.exe" -ArgumentList "-NoExit","-NoProfile","-Command","npm run dev" -WorkingDirectory $FrontendDir
Write-Ok "前端窗口已打开"

Write-Host ""
Write-Host "============================================================" -ForegroundColor Green
Write-Host "  前端 : http://127.0.0.1:5173" -ForegroundColor Green
Write-Host "  后端 : http://localhost:8080/api" -ForegroundColor Green
Write-Host "  关闭 : 运行 scripts\stop-all.ps1（连同 AI 服务一起关）" -ForegroundColor DarkGray
Write-Host "============================================================" -ForegroundColor Green
