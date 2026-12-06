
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

Write-Step "启动后端"

$jdk = Find-Jdk17
if (-not $jdk) { Write-Err "未找到 JDK 17+"; exit 1 }
$env:JAVA_HOME = $jdk.Home
$env:PATH = (Join-Path $jdk.Home "bin") + ";" + $env:PATH
Write-Ok ("JAVA_HOME = " + $jdk.Home)

$mvn = Find-Maven
if (-not $mvn) { Write-Err "未找到 mvn"; exit 1 }

$localCfg = Join-Path $BackendDir "src\main\resources\application-local.properties"
if (-not (Test-Path $localCfg)) { Write-Err ("缺少 " + $localCfg); exit 1 }

if (Test-MysqlPort) { Write-Ok "MySQL 3306 正常" }
else { Write-Warn2 "MySQL 3306 未监听，后端会以数据库降级模式启动" }

Write-Host ""
Write-Host "  接口基址 : http://localhost:8080/api" -ForegroundColor DarkGray
Write-Host "  健康检查 : http://localhost:8080/api/health" -ForegroundColor DarkGray
Write-Host "  停止服务 : Ctrl+C" -ForegroundColor DarkGray
Write-Host ""

Push-Location $BackendDir
try {
    & $mvn -B spring-boot:run
} finally {
    Pop-Location
}
