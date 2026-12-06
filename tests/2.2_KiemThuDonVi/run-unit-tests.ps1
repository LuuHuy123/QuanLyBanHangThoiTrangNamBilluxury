$ErrorActionPreference = 'Stop'
$root = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
Push-Location $root
try {
    $junit = 'lib\junit-platform-console-standalone-1.11.4.jar'
    if (-not (Test-Path $junit)) { throw "Missing JUnit: $junit" }
    $output = 'out\unit-tests'
    New-Item -ItemType Directory -Force -Path $output | Out-Null
    $sources = @(Get-ChildItem src -Recurse -Filter *.java | ForEach-Object { $_.FullName })
    $testSources = @(Get-ChildItem $PSScriptRoot -Recurse -Filter *.java | ForEach-Object { $_.FullName })
    if ($testSources.Count -eq 0) { throw 'No test sources found.' }
    Write-Host '[1/3] Compiling application...' -ForegroundColor Cyan
    javac -encoding UTF-8 -cp 'lib/*' -d $output $sources
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
    Write-Host '[2/3] Compiling unit tests...' -ForegroundColor Cyan
    javac -encoding UTF-8 -cp "$output;lib/*" -d $output $testSources
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
    Write-Host '[3/3] Running unit tests...' -ForegroundColor Cyan
    java -jar $junit execute --class-path $output --scan-class-path --details tree --disable-ansi-colors --fail-if-no-tests
    exit $LASTEXITCODE
} finally {
    Pop-Location
}
