# Coverage-only variant of verified regression V6. Windows desktop.
# No edits to application, test sources or baseline. Instrumented PERF is diagnostic only.
param([switch]$ValidateOnly, [switch]$ValidateRunner, [switch]$ValidateDatabase)
$ErrorActionPreference = 'Stop'
$root = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
if ($env:DB_NAME -cne 'BiluxuryDB_Test') { throw 'Set DB_NAME to BiluxuryDB_Test. No tests executed.' }
# Read the known UTF-8 CSV explicitly; do not depend on the user's culture.
$baselinePath = Join-Path $PSScriptRoot 'baseline.csv'
$base = @(Import-Csv -LiteralPath $baselinePath -Delimiter ',' -Encoding UTF8)
$passRows = @($base | Where-Object { $_.Baseline -ceq 'PASS' })
$failRows = @($base | Where-Object { $_.Baseline -ceq 'FAIL' })
$distinctIds = @($base | ForEach-Object { $_.TestId } | Sort-Object -Unique)
Write-Host ("BASELINE: TOTAL={0} PASS={1} FAIL={2} UNIQUE={3}" -f $base.Count,$passRows.Count,$failRows.Count,$distinctIds.Count)
if ($base.Count -gt 0) {
    Write-Host ('CSV columns: ' + (($base[0].PSObject.Properties.Name) -join ', '))
}
if ($base.Count -ne 365 -or $passRows.Count -ne 350 -or $failRows.Count -ne 15 -or $distinctIds.Count -ne 365) {
    throw 'Invalid baseline: expected TOTAL=365 PASS=350 FAIL=15 UNIQUE=365. See diagnostics above.'
}
$expectedCounts = @{UT=161; IT=59; ST=77; SEC=41; PERF=27}
$expectedFailCounts = @{UT=8; IT=0; ST=1; SEC=6; PERF=0}
foreach ($suiteKey in @('UT','IT','ST','SEC','PERF')) {
    $suiteBase = @($base | Where-Object { $_.Suite -ceq $suiteKey })
    $suiteFails = @($suiteBase | Where-Object { $_.Baseline -ceq 'FAIL' })
    Write-Host ('{0}: TOTAL={1} PASS={2} FAIL={3}' -f $suiteKey,$suiteBase.Count,($suiteBase.Count-$suiteFails.Count),$suiteFails.Count)
    if ($suiteBase.Count -ne $expectedCounts[$suiteKey] -or $suiteFails.Count -ne $expectedFailCounts[$suiteKey]) {
        throw ('Invalid baseline suite: ' + $suiteKey)
    }
}
$expectedFailIds = @('UT-KH-20','UT-NV-06','UT-NV-19','UT-SP-11','UT-SP-25','UT-HD-09','UT-TK-25','UT-TK-26','ST-SP-10','SEC-AUTH-02','SEC-AUTH-03','SEC-PWD-02','SEC-DATA-03','SEC-DATA-04','SEC-DATA-05')
$failIds = @($failRows | ForEach-Object { $_.TestId })
if (@(Compare-Object -ReferenceObject $expectedFailIds -DifferenceObject $failIds -CaseSensitive).Count -ne 0) {
    throw 'Invalid baseline: known failing IDs differ from reference.'
}
Write-Host 'BASELINE VALIDATED.' -ForegroundColor Green
if ($ValidateOnly) { exit 0 }
foreach ($cmd in @('java','javac','git')) { Get-Command $cmd -ErrorAction Stop | Out-Null }
$groups = @(
    @{ Id='UT'; Dir='2.2_KiemThuDonVi'; Pattern='.*Test'; Count=161 },
    @{ Id='IT'; Dir='2.3_KiemThuTichHop'; Pattern='.*IT'; Count=59 },
    @{ Id='ST'; Dir='2.4_KiemThuHeThong'; Pattern='.*ST'; Count=77 },
    @{ Id='SEC'; Dir='2.5_KiemThuBaoMat'; Pattern='.*SEC'; Count=41 },
    @{ Id='PERF'; Dir='2.6_KiemThuHieuNang'; Pattern='.*PERF'; Count=27 }
)
$run = Join-Path $root ('out\coverage-full\Run_' + (Get-Date -Format 'yyyyMMdd_HHmmss_fff'))
$work = Join-Path $run 'workspace'
$report = Join-Path $run 'reports'
$logs = Join-Path $run 'logs'
$covDir = Join-Path $run 'coverage'
$appReference = Join-Path $covDir 'app-classes'
$agent = Join-Path $root 'out\tools\jacoco\lib\jacocoagent.jar'
$cli = Join-Path $root 'out\tools\jacoco\lib\jacococli.jar'
$execFiles = @()
$referenceHashes = @()
function Get-AppClassHashes([string]$Directory) {
    @(Get-ChildItem -LiteralPath $Directory -Recurse -File -Filter '*.class' | ForEach-Object {
        $relative = $_.FullName.Substring($Directory.Length).TrimStart('\')
        $relative + ' ' + (Get-FileHash -LiteralPath $_.FullName -Algorithm SHA256).Hash
    } | Sort-Object)
}
$oldDbPassword = $env:DB_PASSWORD
$oldDemoPassword = $env:ST_DEMO_PASSWORD
$rows = New-Object 'System.Collections.Generic.List[object]'
$summary = New-Object 'System.Collections.Generic.List[object]'
$infra = $false
$exitCode = 2
function Export-Results {
    $rows | Export-Csv (Join-Path $run 'case-comparison.csv') -NoTypeInformation -Encoding UTF8
    $summary | Export-Csv (Join-Path $run 'suite-summary.csv') -NoTypeInformation -Encoding UTF8
}
function ConvertTo-NativeArgument([string]$Value) {
    # All current arguments are flags, class names or Windows paths; embedded
    # double quotes are not expected. Escape trailing backslashes for CRT argv.
    if ($Value.Contains('"')) { throw 'Unexpected quote in native argument.' }
    return ('"' + ($Value -replace '(\\+)$', '$1$1') + '"')
}
function Invoke-JavaCommand([string]$Exe, [string[]]$Arguments, [string]$Log) {
    # Own the native process handle directly. Start-Process -PassThru can lose
    # access to the exit code on Windows, and [int]$null would silently be 0.
    $command = Get-Command $Exe -CommandType Application -ErrorAction Stop | Select-Object -First 1
    $psi = New-Object System.Diagnostics.ProcessStartInfo
    $psi.FileName = $command.Source
    $psi.Arguments = (($Arguments | ForEach-Object { ConvertTo-NativeArgument $_ }) -join ' ')
    $psi.WorkingDirectory = (Get-Location).ProviderPath
    $psi.UseShellExecute = $false
    $psi.RedirectStandardOutput = $true
    $psi.RedirectStandardError = $true
    $psi.CreateNoWindow = $true
    # Explicitly copy current process environment values (never log secrets).
    foreach ($key in @('DB_HOST','DB_PORT','DB_NAME','DB_USER','DB_PASSWORD','ST_DEMO_PASSWORD','ST_PASSWORD_ADMIN','ST_PASSWORD_STAFF','ST_PASSWORD_WAREHOUSE','ST_PASSWORD_ACCOUNTANT')) {
        $value = [Environment]::GetEnvironmentVariable($key, 'Process')
        if ($null -eq $value) { $null = $psi.EnvironmentVariables.Remove($key) }
        else { $psi.EnvironmentVariables[$key] = $value }
    }
    $stdout = $Log + '.stdout.txt'
    $stderr = $Log + '.stderr.txt'
    $process = New-Object System.Diagnostics.Process
    $process.StartInfo = $psi
    $outStream = $null; $errStream = $null; $started = $false
    Write-Host ('Running ' + $Exe + ' | ' + (Split-Path $Log -Leaf))
    Write-Host ('Live stdout: ' + $stdout)
    try {
        $outStream = [System.IO.File]::Open($stdout, [System.IO.FileMode]::Create, [System.IO.FileAccess]::Write, [System.IO.FileShare]::Read)
        $errStream = [System.IO.File]::Open($stderr, [System.IO.FileMode]::Create, [System.IO.FileAccess]::Write, [System.IO.FileShare]::Read)
        if (-not $process.Start()) { throw 'Native process failed to start.' }
        $started = $true
        # Access and retain the handle before waiting; drain both pipes in parallel.
        $null = $process.Handle
        $outTask = $process.StandardOutput.BaseStream.CopyToAsync($outStream)
        $errTask = $process.StandardError.BaseStream.CopyToAsync($errStream)
        while (-not $process.WaitForExit(30000)) {
            Write-Host ('Still running: ' + (Split-Path $Log -Leaf))
        }
        $process.WaitForExit()
        $rawCode = $process.ExitCode
        if ($null -eq $rawCode) { throw 'Native process exit code unavailable; refusing to assume success.' }
        $code = [int]$rawCode
        $null = $outTask.GetAwaiter().GetResult()
        $null = $errTask.GetAwaiter().GetResult()
        $outStream.Dispose(); $outStream = $null
        $errStream.Dispose(); $errStream = $null
        $lines = @('=== STDOUT ===')
        $lines += @(Get-Content -LiteralPath $stdout -Encoding UTF8)
        $lines += '=== STDERR ==='
        $lines += @(Get-Content -LiteralPath $stderr -Encoding UTF8)
        $lines += ('=== EXIT CODE: ' + $code + ' ===')
        $lines | Set-Content -LiteralPath $Log -Encoding UTF8
        foreach ($line in $lines) { Write-Host $line }
        return $code
    } finally {
        if ($started -and -not $process.HasExited) { $process.Kill(); $process.WaitForExit() }
        if ($null -ne $outStream) { $outStream.Dispose() }
        if ($null -ne $errStream) { $errStream.Dispose() }
        $process.Dispose()
    }
}
function Test-NativeRunner([string]$Directory) {
    # Java 11+ source-file mode. No application/database access or credentials.
    New-Item -ItemType Directory -Path $Directory -Force | Out-Null
    $probe = Join-Path $Directory 'RegressionExitProbe.java'
    @'
class RegressionExitProbe {
    public static void main(String[] args) {
        System.out.println("REG_PROBE_STDOUT");
        System.err.println("REG_PROBE_STDERR");
        System.exit(Integer.parseInt(args[0]));
    }
}
'@ | Set-Content -LiteralPath $probe -Encoding ASCII
    foreach ($expected in @(0,1,7)) {
        $log = Join-Path $Directory ("native-probe-$expected.log")
        $actualExit = Invoke-JavaCommand 'java' @($probe, [string]$expected) $log
        if ($actualExit -isnot [int] -or $actualExit -ne $expected) {
            throw "Native runner self-test failed: expected exit $expected, actual $actualExit."
        }
        if (-not (Select-String -LiteralPath ($log + '.stdout.txt') -SimpleMatch 'REG_PROBE_STDOUT' -Quiet) -or
            -not (Select-String -LiteralPath ($log + '.stderr.txt') -SimpleMatch 'REG_PROBE_STDERR' -Quiet)) {
            throw 'Native runner self-test failed: output stream capture.'
        }
        Write-Host "NATIVE PROBE: EXPECTED=$expected ACTUAL=$actualExit OK" -ForegroundColor Green
    }
    Write-Host 'NATIVE RUNNER VALIDATED.' -ForegroundColor Green
}
function Set-RegressionDatabaseCredentials {
    foreach ($entry in @(@{Key='DB_HOST';Default='localhost'},@{Key='DB_PORT';Default='1434'},@{Key='DB_USER';Default='sa'})) {
        if (-not [Environment]::GetEnvironmentVariable($entry.Key, 'Process')) {
            [Environment]::SetEnvironmentVariable($entry.Key, $entry.Default, 'Process')
        }
    }
    Write-Host ("JDBC target: {0}:{1} database={2} user={3}" -f $env:DB_HOST,$env:DB_PORT,$env:DB_NAME,$env:DB_USER)
    # Always prompt, so a stale inherited password cannot silently override input.
    $secret = Read-Host 'Nhap lai mat khau SQL Server (khong phai mat khau demo)' -AsSecureString
    try {
        $env:DB_PASSWORD = [System.Net.NetworkCredential]::new('', $secret).Password
        if ([string]::IsNullOrEmpty($env:DB_PASSWORD)) { throw 'SQL Server password is empty.' }
    } finally { $secret.Dispose() }
}
function Test-RegressionDatabase([string]$Directory) {
    New-Item -ItemType Directory -Path $Directory -Force | Out-Null
    $classes = Join-Path $Directory 'classes'
    New-Item -ItemType Directory -Path $classes -Force | Out-Null
    $probe = Join-Path $Directory 'RegressionDbProbe.java'
    @'
import database.DBConnection;
import java.sql.*;
class RegressionDbProbe {
    public static void main(String[] args) {
        if (!"BiluxuryDB_Test".equals(System.getenv("DB_NAME"))) {
            System.err.println("JDBC PREFLIGHT FAILED: unexpected DB_NAME"); System.exit(2);
        }
        if (System.getenv("DB_PASSWORD") == null || System.getenv("DB_PASSWORD").isEmpty()) {
            System.err.println("JDBC PREFLIGHT FAILED: missing DB_PASSWORD"); System.exit(2);
        }
        try (Connection c = DBConnection.getConnection()) {
            if (c == null) { System.err.println("JDBC PREFLIGHT FAILED: connection returned null"); System.exit(2); }
            try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery("SELECT DB_NAME(), SUSER_SNAME()")) {
                if (!rs.next() || !"BiluxuryDB_Test".equals(rs.getString(1))) {
                    System.err.println("JDBC PREFLIGHT FAILED: wrong database"); System.exit(2);
                }
                System.out.println("JDBC PREFLIGHT OK: database=" + rs.getString(1) + " login=" + rs.getString(2));
            }
        } catch (SQLException e) {
            System.err.println("JDBC PREFLIGHT FAILED: SQLState=" + e.getSQLState() + " code=" + e.getErrorCode());
            System.exit(2);
        }
    }
}
'@ | Set-Content -LiteralPath $probe -Encoding ASCII
    $dbSource = Join-Path $root 'src\database\DBConnection.java'
    $lib = Join-Path $root 'lib\*'
    $compile = Invoke-JavaCommand 'javac' @('-encoding','UTF-8','-cp',$lib,'-d',$classes,$dbSource,$probe) (Join-Path $Directory 'db-compile.log')
    if ($compile -ne 0) { throw 'JDBC preflight compilation failed. No further tests executed.' }
    $code = Invoke-JavaCommand 'java' @('-cp',"$classes;$lib",'RegressionDbProbe') (Join-Path $Directory 'db-run.log')
    if ($code -ne 0 -or -not (Select-String -LiteralPath (Join-Path $Directory 'db-run.log.stdout.txt') -SimpleMatch 'JDBC PREFLIGHT OK: database=BiluxuryDB_Test' -Quiet)) {
        throw 'JDBC preflight failed. Verify SQL Server login, target and password; no further tests executed.'
    }
    Write-Host 'DATABASE VALIDATED.' -ForegroundColor Green
}
if ($ValidateRunner) {
    $probeDir = Join-Path $root ('out\regression\RunnerCheck_' + (Get-Date -Format 'yyyyMMdd_HHmmss_fff'))
    try { Test-NativeRunner $probeDir; exit 0 }
    catch { Write-Host ('NATIVE RUNNER FAILED: ' + $_.Exception.Message) -ForegroundColor Red; exit 2 }
}

if ($ValidateDatabase) {
    $check = Join-Path $root ('out\regression\DatabaseCheck_' + (Get-Date -Format 'yyyyMMdd_HHmmss_fff'))
    $checkExit = 2
    try { Set-RegressionDatabaseCredentials; Test-RegressionDatabase $check; $checkExit = 0 }
    catch { Write-Host ('DATABASE CHECK FAILED: ' + $_.Exception.Message) -ForegroundColor Red }
    finally { $env:DB_PASSWORD = $oldDbPassword }
    exit $checkExit
}

try {
    if (-not (Test-Path (Join-Path $root 'lib\junit-platform-console-standalone-1.11.4.jar'))) { throw 'JUnit jar missing.' }
    if (-not (Test-Path -LiteralPath $agent -PathType Leaf) -or -not (Test-Path -LiteralPath $cli -PathType Leaf)) { throw 'JaCoCo agent/CLI missing; install in out\tools\jacoco first.' }
    New-Item -ItemType Directory -Path $work,$report,$logs,$covDir -Force | Out-Null
    Test-NativeRunner (Join-Path $logs 'native-preflight')
    # Isolated source snapshot; no .git, .bak, official reports, or old compiled classes are copied.
    Copy-Item (Join-Path $root 'src') $work -Recurse
    Copy-Item (Join-Path $root 'lib') $work -Recurse
    foreach ($g in $groups) {
        $from = Join-Path $root ('tests\' + $g.Dir)
        $to = Join-Path $work ('tests\' + $g.Dir)
        $files = @(Get-ChildItem -LiteralPath $from -Recurse -File -Filter '*.java')
        if ($files.Count -eq 0) { throw ('Missing test sources: ' + $g.Id) }
        foreach ($f in $files) {
            $relative = $f.FullName.Substring($from.Length).TrimStart('\')
            $dest = Join-Path $to $relative
            New-Item -ItemType Directory -Path (Split-Path $dest) -Force | Out-Null
            Copy-Item -LiteralPath $f.FullName -Destination $dest
        }
    }
    & git -C $root rev-parse HEAD | Set-Content (Join-Path $run 'commit.txt')
    & git -C $root status --short | Set-Content (Join-Path $run 'git-status.txt')
    Copy-Item (Join-Path $PSScriptRoot 'baseline.csv') $run
    Set-RegressionDatabaseCredentials
    Test-RegressionDatabase (Join-Path $logs 'jdbc-preflight')
    if (-not $env:ST_DEMO_PASSWORD) {
        $s = Read-Host 'Nhap mat khau chung cua 4 tai khoan demo' -AsSecureString
        $env:ST_DEMO_PASSWORD = [System.Net.NetworkCredential]::new('', $s).Password
        Remove-Variable s
    }
    Push-Location $work
    try {
        $sources = @(Get-ChildItem src -Recurse -File -Filter '*.java' | ForEach-Object FullName)
        foreach ($g in $groups) {
            $id = $g.Id
            if ($id -ne 'UT') { Test-RegressionDatabase (Join-Path $logs ("jdbc-before-" + $id)) }
            Write-Host "`n===== $id / $($g.Count) expected tests =====" -ForegroundColor Cyan
            $output = Join-Path $work ('out\classes-' + $id)
            $rdir = Join-Path $report $id
            New-Item -ItemType Directory -Path $output,$rdir -Force | Out-Null
            $testSources = @(Get-ChildItem ('tests\' + $g.Dir) -Recurse -File -Filter '*.java' | ForEach-Object FullName)
            if ($id -eq 'SEC') {
                $testSources += @('tests\2.4_KiemThuHeThong\system\LoginST.java','tests\2.4_KiemThuHeThong\system\SystemUI.java')
            }
            $compile = Invoke-JavaCommand 'javac' (@('-g','-encoding','UTF-8','-cp','lib/*','-d',$output) + $sources) (Join-Path $logs "$id-app.log")
            if ($compile -ne 0) { throw "$id application compile failed: $compile" }
            $hashes = @(Get-AppClassHashes $output)
            if ($hashes.Count -eq 0) { throw "$id no application class files found." }
            if ($id -eq 'UT') {
                Copy-Item -LiteralPath $output -Destination $appReference -Recurse
                $referenceHashes = $hashes
                $referenceHashes | Set-Content (Join-Path $covDir 'app-class-sha256.txt') -Encoding UTF8
            } elseif (@(Compare-Object -ReferenceObject $referenceHashes -DifferenceObject $hashes -CaseSensitive).Count -ne 0) {
                throw "$id application bytecode differs from UT snapshot; cannot merge coverage safely."
            }
            $execFile = Join-Path $covDir ($id + '.exec')
            $agentOption = "-javaagent:${agent}=destfile=$execFile,append=false"

            if (Test-Path 'src\image') { Copy-Item 'src\image' $output -Recurse -Force }
            $compile = Invoke-JavaCommand 'javac' (@('-encoding','UTF-8','-cp',"$output;lib/*",'-d',$output) + $testSources) (Join-Path $logs "$id-tests.log")
            if ($compile -ne 0) { throw "$id test compile failed: $compile" }
            $timer = [Diagnostics.Stopwatch]::StartNew()
            $native = Invoke-JavaCommand 'java' @($agentOption,'-cp',"$output;lib/*",'org.junit.platform.console.ConsoleLauncher','execute',"--scan-class-path=$output",("--include-classname="+$g.Pattern),'--details','tree','--disable-ansi-colors','--fail-if-no-tests',"--reports-dir=$rdir",'--config=junit.jupiter.execution.parallel.enabled=false') (Join-Path $logs "$id-run.log")
            $timer.Stop()
            if (-not (Test-Path -LiteralPath $execFile -PathType Leaf) -or (Get-Item -LiteralPath $execFile).Length -eq 0) { throw "$id missing coverage execution data." }
            $execFiles += $execFile

            if ($id -eq 'SEC' -and (Test-Path 'out\system-evidence')) {
                New-Item -ItemType Directory -Path 'out\security-evidence' -Force | Out-Null
                Get-ChildItem 'out\system-evidence' -File -Filter 'SEC-*.png' | Move-Item -Destination 'out\security-evidence' -Force
            }
            $xmlFile = Join-Path $rdir 'TEST-junit-jupiter.xml'
            if (-not (Test-Path $xmlFile)) { throw "$id missing JUnit report (exit $native)." }
            [xml]$xml = Get-Content -LiteralPath $xmlFile -Raw -Encoding UTF8
            $actual = @{}
            $unknown = @()
            foreach ($tc in $xml.SelectNodes('/testsuite/testcase')) {
                $class = $tc.GetAttribute('classname')
                $name = $tc.GetAttribute('name')
                $method = $name -replace '\(.*\)$',''
                $match = @($base | Where-Object { $_.Suite -eq $id -and $_.ClassName -ceq $class -and $_.Method -ceq $method })
                # Legacy JUnit XML also includes a display-name in system-out.
                $outNode = $tc.SelectSingleNode('system-out')
                if ($match.Count -ne 1 -and $null -ne $outNode -and $outNode.InnerText -match '(?m)^display-name:\s*((?:UT|IT|ST|SEC|PERF)-[A-Z0-9-]+)\s*\|') {
                    $caseId = $Matches[1]
                    $match = @($base | Where-Object { $_.Suite -eq $id -and $_.TestId -ceq $caseId })
                }
                if ($match.Count -ne 1 -or $actual.ContainsKey($match[0].TestId)) { $unknown += "$class/$name"; continue }
                $status = 'PASS'
                if ($null -ne $tc.SelectSingleNode('skipped')) { $status = 'SKIPPED' }
                elseif ($null -ne $tc.SelectSingleNode('failure') -or $null -ne $tc.SelectSingleNode('error')) { $status = 'FAIL' }
                $actual[$match[0].TestId] = $status
            }
            $suiteRows = @()
            foreach ($b in @($base | Where-Object Suite -eq $id)) {
                $status = 'MISSING'
                if ($actual.ContainsKey($b.TestId)) { $status = $actual[$b.TestId] }
                $comparison = switch ($status) {
                    'PASS' { if ($b.Baseline -eq 'PASS') {'UNCHANGED_PASS'} else {'RECOVERED_REVIEW'} }
                    'FAIL' { if ($b.Baseline -eq 'FAIL') {'KNOWN_FAIL_REVIEW'} else {'NEW_FAIL'} }
                    default { 'INCOMPLETE' }
                }
                $row = [pscustomobject]@{Suite=$id; TestId=$b.TestId; Baseline=$b.Baseline; Actual=$status; Comparison=$comparison; ClassName=$b.ClassName; Method=$b.Method}
                $rows.Add($row); $suiteRows += $row
            }
            $pass = @($suiteRows | Where-Object Actual -eq 'PASS').Count
            $fail = @($suiteRows | Where-Object Actual -eq 'FAIL').Count
            $incomplete = $g.Count - $pass - $fail
            $newFail = @($suiteRows | Where-Object Comparison -eq 'NEW_FAIL').Count
            $knownFail = @($suiteRows | Where-Object Comparison -eq 'KNOWN_FAIL_REVIEW').Count
            $recovered = @($suiteRows | Where-Object Comparison -eq 'RECOVERED_REVIEW').Count
            $summary.Add([pscustomobject]@{Suite=$id; Expected=$g.Count; Pass=$pass; Fail=$fail; Incomplete=$incomplete; NewFail=$newFail; KnownFail=$knownFail; Recovered=$recovered; Unmapped=$unknown.Count; JUnitExit=$native; ElapsedSeconds=[math]::Round($timer.Elapsed.TotalSeconds,3)})
            Export-Results
            Write-Host "$id : PASS=$pass FAIL=$fail NEW_FAIL=$newFail KNOWN_FAIL=$knownFail RECOVERED=$recovered INCOMPLETE=$incomplete UNMAPPED=$($unknown.Count)"
            # Ordinary test failures do not stop other suites. Incomplete/invalid execution does.
            if ($unknown.Count -gt 0 -or $incomplete -gt 0 -or $actual.Count -ne $g.Count -or ($native -ne 0 -and $native -ne 1) -or ($native -eq 0 -and $fail -gt 0) -or ($native -eq 1 -and $fail -eq 0)) {
                $unknown | Set-Content (Join-Path $logs "$id-unmapped.txt")
                throw "$id report incomplete or inconsistent (JUnit exit=$native; mapped=$($actual.Count); PASS=$pass; FAIL=$fail; incomplete=$incomplete; unmapped=$($unknown.Count)); inspect XML/log before continuing."
            }
        }
    } finally { Pop-Location }
    if ($execFiles.Count -ne 5) { throw 'Expected five coverage execution files.' }
    $merged = Join-Path $covDir 'all.exec'
    $mergeCode = Invoke-JavaCommand 'java' (@('-jar',$cli,'merge') + $execFiles + @('--destfile',$merged)) (Join-Path $logs 'coverage-merge.log')
    if ($mergeCode -ne 0 -or -not (Test-Path -LiteralPath $merged)) { throw 'JaCoCo merge failed.' }
    $coverageXml = Join-Path $covDir 'coverage.xml'
    $reportCode = Invoke-JavaCommand 'java' @('-jar',$cli,'report',$merged,'--classfiles',$appReference,'--sourcefiles',(Join-Path $work 'src'),'--html',(Join-Path $covDir 'html'),'--xml',$coverageXml,'--csv',(Join-Path $covDir 'coverage.csv'),'--name','Billuxury Full Test Suite Coverage (Instrumented)') (Join-Path $logs 'coverage-report.log')
    if ($reportCode -ne 0 -or -not (Test-Path -LiteralPath $coverageXml)) { throw 'JaCoCo report failed.' }
    if (Select-String -LiteralPath (Join-Path $logs 'coverage-report.log') -Pattern 'does not match|do not match|different class files|mismatch' -Quiet) { throw 'JaCoCo reports a class mismatch; inspect coverage-report.log.' }
    # XML report includes a DOCTYPE; read as text and do not fetch external DTD.
    [xml]$coverage = Get-Content -LiteralPath $coverageXml -Raw -Encoding UTF8
    Write-Host '===== COMBINED COVERAGE (application classes only) =====' -ForegroundColor Cyan
    foreach ($counter in $coverage.SelectNodes('/report/counter')) {
        $covered = [long]$counter.GetAttribute('covered')
        $missed = [long]$counter.GetAttribute('missed')
        $total = $covered + $missed
        if ($total -gt 0) { Write-Host ('{0}: {1}/{2} ({3:N2}%)' -f $counter.GetAttribute('type'),$covered,$total,(100.0*$covered/$total)) }
    }
    Write-Host ('Coverage HTML: ' + (Join-Path $covDir 'html\index.html'))
    Write-Host 'Instrumented performance is diagnostic only; preserve original uninstrumented performance evidence.' -ForegroundColor Yellow
    $newCount = @($rows | Where-Object Comparison -eq 'NEW_FAIL').Count
    $failCount = @($rows | Where-Object Actual -eq 'FAIL').Count
    $recCount = @($rows | Where-Object Comparison -eq 'RECOVERED_REVIEW').Count
    $summary | Format-Table -AutoSize | Out-Host
    Write-Host "TOTAL=$($rows.Count) PASS=$($rows.Count-$failCount) FAIL=$failCount NEW_FAIL=$newCount RECOVERED=$recCount"
    if ($newCount -gt 0) { $exitCode = 1; Write-Host 'NEW FAILURES: investigate.' -ForegroundColor Red }
    elseif ($failCount -gt 0 -or $recCount -gt 0) { $exitCode = 3; Write-Host 'No new failing IDs; baseline differences/known failures require review. Not an all-pass run.' -ForegroundColor Yellow }
    else { $exitCode = 0; Write-Host 'All tests passed.' -ForegroundColor Green }
} catch {
    $infra = $true
    Write-Host ("RUN INCOMPLETE: " + $_.Exception.Message) -ForegroundColor Red
    $exitCode = 2
} finally {
    $env:DB_PASSWORD = $oldDbPassword
    $env:ST_DEMO_PASSWORD = $oldDemoPassword
    if (Test-Path $run) {
        # Record unexecuted baseline cases explicitly, including if compilation failed.
        $seen = @{}; foreach ($r in $rows) { $seen[$r.TestId] = $true }
        foreach ($b in $base) {
            if (-not $seen.ContainsKey($b.TestId)) { $rows.Add([pscustomobject]@{Suite=$b.Suite; TestId=$b.TestId; Baseline=$b.Baseline; Actual='NOT_RUN'; Comparison='INCOMPLETE'; ClassName=$b.ClassName; Method=$b.Method}) }
        }
        Export-Results
        Write-Host "Artifacts: $run"
    }
}
exit $exitCode
