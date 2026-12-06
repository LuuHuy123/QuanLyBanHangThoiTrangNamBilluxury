$ErrorActionPreference = 'Stop'
$root = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
Push-Location $root
try {
    if ($env:DB_NAME -cne 'BiluxuryDB_Test') { throw 'Set $env:DB_NAME = "BiluxuryDB_Test" before running. No tests executed.' }
    if (-not $env:DB_PASSWORD) {
        $secret = Read-Host 'Nhap mat khau SQL Server' -AsSecureString
        $env:DB_PASSWORD = [System.Net.NetworkCredential]::new('', $secret).Password
        Remove-Variable secret
    }
    $junit = 'lib\junit-platform-console-standalone-1.11.4.jar'
    if (-not (Test-Path $junit)) { throw "Missing JUnit: $junit" }
    $output = 'out\integration-tests'
    New-Item -ItemType Directory -Force -Path $output | Out-Null
    $sources = @(Get-ChildItem src -Recurse -Filter *.java | ForEach-Object { $_.FullName })
    $testSources = @(Get-ChildItem $PSScriptRoot -Recurse -Filter *.java | ForEach-Object { $_.FullName })
    Write-Host '[1/3] Compiling application...'
    javac -encoding UTF-8 -cp 'lib/*' -d $output $sources
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
    Write-Host '[2/3] Compiling integration tests...'
    javac -encoding UTF-8 -cp "$output;lib/*" -d $output $testSources
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
    Write-Host '[3/3] Running integration tests...'
    java -cp "$output;lib/*" org.junit.platform.console.ConsoleLauncher execute "--scan-class-path=$output" '--include-classname=.*IT' --details tree --disable-ansi-colors --fail-if-no-tests '--reports-dir=out/integration-reports'
    exit $LASTEXITCODE
} finally { Pop-Location }
