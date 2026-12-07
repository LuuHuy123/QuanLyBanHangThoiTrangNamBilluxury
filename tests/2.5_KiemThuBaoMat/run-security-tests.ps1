$ErrorActionPreference = 'Stop'
$root = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
Push-Location $root
try {
    if ($env:DB_NAME -cne 'BiluxuryDB_Test') { throw 'Set DB_NAME to BiluxuryDB_Test. No tests executed.' }
    if (-not $env:DB_PASSWORD) {
        $secret = Read-Host 'Nhap mat khau SQL Server' -AsSecureString
        $env:DB_PASSWORD = [System.Net.NetworkCredential]::new('', $secret).Password
        Remove-Variable secret
    }
    if (-not $env:ST_DEMO_PASSWORD) {
        $secret = Read-Host 'Nhap mat khau chung cua 4 tai khoan demo (khong phai mat khau SQL Server)' -AsSecureString
        $env:ST_DEMO_PASSWORD = [System.Net.NetworkCredential]::new('', $secret).Password
        Remove-Variable secret
    }
    $junit = 'lib\junit-platform-console-standalone-1.11.4.jar'
    if (-not (Test-Path $junit)) { throw "Missing JUnit: $junit" }
    $output = 'out\security-tests'
    New-Item -ItemType Directory -Force -Path $output | Out-Null
    $sources = @(Get-ChildItem src -Recurse -Filter *.java | ForEach-Object { $_.FullName })
    $testSources = @(Get-ChildItem $PSScriptRoot -Recurse -Filter *.java | ForEach-Object { $_.FullName })
    $helpers = @('tests\2.4_KiemThuHeThong\system\LoginST.java','tests\2.4_KiemThuHeThong\system\SystemUI.java')
    foreach ($helper in $helpers) { if (-not (Test-Path $helper)) { throw "Missing system-test helper: $helper" } }
    Write-Host '[1/3] Compiling application...'
    javac -encoding UTF-8 -cp 'lib/*' -d $output $sources
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
    Copy-Item src\image $output -Recurse -Force
    Write-Host '[2/3] Compiling security tests...'
    javac -encoding UTF-8 -cp "$output;lib/*" -d $output $helpers $testSources
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
    Write-Host '[3/3] Running local security tests...'
    java -cp "$output;lib/*" org.junit.platform.console.ConsoleLauncher execute "--scan-class-path=$output" '--include-classname=.*SEC' --details tree --disable-ansi-colors --fail-if-no-tests '--reports-dir=out/security-reports' '--config=junit.jupiter.execution.parallel.enabled=false'
    $testExit = $LASTEXITCODE
    # The shared system helper writes screenshots to system-evidence. Move only SEC-prefixed files.
    $evidence = 'out\security-evidence'
    New-Item -ItemType Directory -Force -Path $evidence | Out-Null
    if (Test-Path 'out\system-evidence') {
        Get-ChildItem 'out\system-evidence' -File -Filter 'SEC-*.png' | ForEach-Object {
            Move-Item -LiteralPath $_.FullName -Destination $evidence -Force
        }
    }
    exit $testExit
} finally { Pop-Location }
