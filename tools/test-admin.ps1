#Requires -Version 7.0
$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $PSScriptRoot
$frontendRoot = Join-Path $projectRoot 'scnu-campus-wall-frontend-admin'
$reportPath = Join-Path $projectRoot 'scnu-campus-wall-app/target/surefire-reports/TEST-edu.scnu.campuswall.test.AdminAccessApiTest.xml'
if (-not (Test-Path -LiteralPath $reportPath)) { throw '请先执行 mvn verify。' }
if ((Get-Content -LiteralPath (Join-Path $projectRoot '.gitignore')) -notcontains '/log/') { throw '请先忽略 /log/。' }
New-Item -ItemType Directory -Force -Path (Join-Path $projectRoot 'log') | Out-Null
foreach ($testPort in @(5174, 8091)) {
    if (Get-NetTCPConnection -LocalPort $testPort -State Listen -ErrorAction SilentlyContinue) { throw "测试端口 $testPort 已占用，请先停止占用该端口的服务。" }
}
[xml]$report = Get-Content -LiteralPath $reportPath -Raw
$testClasspath = ($report.testsuite.properties.property | Where-Object name -eq 'java.class.path').value
$previousPassword = $env:ADMIN_TEST_PASSWORD
$previousTarget = $env:CAMPUS_ADMIN_API_TARGET
$apiProcess = $null
$webProcess = $null
try {
    $env:ADMIN_TEST_PASSWORD = [Guid]::NewGuid().ToString()
    $env:CAMPUS_ADMIN_API_TARGET = 'http://127.0.0.1:8091'
    $apiProcess = Start-Process -FilePath 'java' -ArgumentList @('-cp', ('"' + $testClasspath + '"'), 'edu.scnu.campuswall.test.support.AdminBrowserServer') -WorkingDirectory $projectRoot -WindowStyle Hidden -PassThru -RedirectStandardOutput (Join-Path $projectRoot 'log/admin-browser-server.log') -RedirectStandardError (Join-Path $projectRoot 'log/admin-browser-server-error.log')
    $webProcess = Start-Process -FilePath 'node' -ArgumentList @('node_modules/vite/bin/vite.js', '--host', '127.0.0.1', '--port', '5174', '--strictPort') -WorkingDirectory $frontendRoot -WindowStyle Hidden -PassThru -RedirectStandardOutput (Join-Path $projectRoot 'log/admin-browser-vite.log') -RedirectStandardError (Join-Path $projectRoot 'log/admin-browser-vite-error.log')
    foreach ($url in @('http://127.0.0.1:8091/api/admin/v1/csrf', 'http://127.0.0.1:5174')) {
        $available = $false
        for ($attempt = 0; $attempt -lt 40; $attempt++) {
            try { Invoke-WebRequest -Uri $url -TimeoutSec 2 | Out-Null; $available = $true; break }
            catch { Start-Sleep -Milliseconds 500 }
        }
        if (-not $available) { throw '测试服务未就绪，请检查 log/admin-browser-* 日志。' }
    }
    Push-Location $frontendRoot
    try { & node test/admin.browser.mjs; if ($LASTEXITCODE -ne 0) { throw '管理端无头浏览器测试未通过。' } }
    finally { Pop-Location }
} finally {
    foreach ($process in @($webProcess, $apiProcess)) {
        if ($null -ne $process -and -not $process.HasExited) { $process.Kill($true); $process.WaitForExit() }
    }
    $env:ADMIN_TEST_PASSWORD = $previousPassword
    $env:CAMPUS_ADMIN_API_TARGET = $previousTarget
}
