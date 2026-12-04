param(
    [switch]$NoBrowser
)

$ErrorActionPreference = 'Stop'

$projectRoot = Split-Path -Parent $PSScriptRoot
$frontendDir = Join-Path $projectRoot 'frontend'
$distDir = Join-Path $frontendDir 'dist'
$distIndex = Join-Path $distDir 'index.html'
$serverScript = Join-Path $frontendDir 'scripts\serve-dist.mjs'
$appUrl = 'http://127.0.0.1:4173/'
$logDir = Join-Path $frontendDir '.tmp'

Write-Host 'Preparing TaskFlow...'

if (-not (Get-Command node -ErrorAction SilentlyContinue)) {
    throw 'Node.js was not found. Please install Node.js 20+ first.'
}
if (-not (Test-Path $serverScript)) {
    throw "Frontend preview server is missing: $serverScript"
}

$needsBuild = -not (Test-Path $distIndex)
if (-not $needsBuild) {
    $distTime = (Get-Item -LiteralPath $distIndex).LastWriteTimeUtc
    $sourcePaths = @(
        (Join-Path $frontendDir 'src'),
        (Join-Path $frontendDir 'public'),
        (Join-Path $frontendDir 'index.html'),
        (Join-Path $frontendDir 'vite.config.ts'),
        (Join-Path $frontendDir 'package.json')
    )
    $latestSource = $sourcePaths |
        Where-Object { Test-Path -LiteralPath $_ } |
        ForEach-Object {
            $item = Get-Item -LiteralPath $_
            if ($item.PSIsContainer) {
                Get-ChildItem -LiteralPath $item.FullName -Recurse -File -ErrorAction SilentlyContinue
            } else {
                $item
            }
        } |
        Sort-Object LastWriteTimeUtc -Descending |
        Select-Object -First 1
    if ($latestSource -and $latestSource.LastWriteTimeUtc -gt $distTime) {
        $needsBuild = $true
    }
}

if ($needsBuild) {
    Write-Host 'Frontend source changed. Building...'
    Push-Location $frontendDir
    try {
        $npm = (Get-Command npm.cmd -ErrorAction Stop).Source
        & $npm run build
        if ($LASTEXITCODE -ne 0) {
            throw 'Frontend build failed. See the output above.'
        }
    } finally {
        Pop-Location
    }
}

function Test-TaskFlowPage {
    try {
        $response = Invoke-WebRequest -UseBasicParsing -Uri $appUrl -TimeoutSec 2
        return $response.StatusCode -eq 200 -and $response.Content -match 'TaskFlow'
    } catch {
        return $false
    }
}

$running = Test-TaskFlowPage
if (-not $running) {
    New-Item -ItemType Directory -Force -Path $logDir | Out-Null
    $outLog = Join-Path $logDir 'preview.out.log'
    $errLog = Join-Path $logDir 'preview.err.log'
    $node = (Get-Command node -ErrorAction Stop).Source
    Write-Host 'Starting local web server...'
    Start-Process `
        -FilePath $node `
        -ArgumentList @('scripts/serve-dist.mjs') `
        -WorkingDirectory $frontendDir `
        -WindowStyle Hidden `
        -RedirectStandardOutput $outLog `
        -RedirectStandardError $errLog | Out-Null

    for ($i = 0; $i -lt 40; $i++) {
        Start-Sleep -Milliseconds 250
        if (Test-TaskFlowPage) {
            $running = $true
            break
        }
    }
}

if (-not $running) {
    $errorLog = Join-Path $logDir 'preview.err.log'
    if (Test-Path $errorLog) {
        Get-Content -LiteralPath $errorLog -Tail 20
    }
    throw "TaskFlow frontend failed to start. See $errorLog"
}

$backendUp = $false
try {
    $tcp = New-Object System.Net.Sockets.TcpClient
    $tcp.Connect('127.0.0.1', 8080)
    $backendUp = $tcp.Connected
    $tcp.Close()
} catch {
    $backendUp = $false
}

if (-not $backendUp) {
    Write-Warning 'Backend port 8080 is not running. The page will open, but login will fail until the backend is started.'
}

Write-Host "TaskFlow is ready: $appUrl"
if (-not $NoBrowser) {
    Start-Process $appUrl
}
