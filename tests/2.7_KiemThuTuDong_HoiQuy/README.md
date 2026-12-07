# 2.7 - Automation and regression testing (Billuxury)

Run from the project root on the same Windows desktop and SQL Server test environment. Close any running Billuxury GUI, back up BiluxuryDB_Test, check DB consistency and keep the desktop unlocked. Do not use the production database.

```powershell
$env:DB_NAME = 'BiluxuryDB_Test'
powershell -ExecutionPolicy Bypass -File .\tests\2.7_KiemThuTuDong_HoiQuy\run-regression-tests.ps1
$LASTEXITCODE
```

The script reuses the current Java test sources from 2.2-2.6 (no additional JUnit test cases). It copies source, libraries and test Java files to a run-specific workspace, compiles each group separately and executes JUnit sequentially. It does not overwrite the official out/* evidence or change business source files. The isolated filesystem is NOT a separate database: the test database is shared across suites and can be changed by test fixtures, audit events, identity sequences or salary refresh. Verify the database before and after. No other tests should run simultaneously. Existing demo role password overrides are inherited; passwords are entered securely and not written by this script to CSV or command lines.

Baseline: 365 distinct IDs from the existing test packages and previously reported results (unit 153/161; integration 59/59; system 76/77; security 35/41; performance 27/27). Security configuration findings are counted as failed tests but not necessarily independent defects. The baseline is a reference, not a requirement to reproduce bugs. It is not a complete source hash or a comparison of failure stack traces. Check actual source/commit and the raw XML when reviewing changed or repeated failures.

Artifacts: `out/regression/Run_*/case-comparison.csv`, `suite-summary.csv`, `baseline.csv`, `commit.txt`, `git-status.txt`, `reports/<suite>/TEST-junit-jupiter.xml`, `logs/`, and generated evidence inside `workspace/out/`. Keep the workspace local; do not commit it or share raw reports containing secrets or personal data. For review share only the comparison CSVs, and redacted logs/XML for any deviations.

Classification: UNCHANGED_PASS, KNOWN_FAIL_REVIEW (same ID failed, review reason), NEW_FAIL (previously passed), RECOVERED_REVIEW (previously failed, now passes; do not auto-close defect), INCOMPLETE (skipped/missing/not run). Unexpected or duplicate testcase IDs, missing reports, compilation failures, inconsistent exit codes stop execution and are marked incomplete. Ordinary completed test failures do not stop the subsequent suites.

Exit code: 0 = all tests pass without baseline changes; 1 = new failing ID; 2 = infrastructure or incomplete run; 3 = known failures and/or recovered cases without new failing IDs. Code 3 is NOT an all-pass run. Baseline expected summary if no behavior changes: 365 executed, 350 PASS, 15 FAIL, 0 new failing IDs, 0 recovered, 0 incomplete. Regression reruns are not counted as new unique test cases. This is a baseline repeatability run; post-fix regression and bug closure require actual fixes on a separate branch and retesting.

Validation before distribution: baseline IDs and counts checked against supplied Java packages; ZIP integrity verified. The orchestration script has not been executed on Windows/SQL Server in the preparation environment.

V2 preflight: add `-ValidateOnly` after the script path to validate the CSV without compiling or running any tests. Expected TOTAL=365 PASS=350 FAIL=15 UNIQUE=365. Explicit UTF-8/comma CSV parsing and per-suite/known-failure checks are enabled. The original baseline CSV is unchanged.

V3 native process capture: stdout and stderr are redirected to separate raw files with Start-Process, not merged into the PowerShell error stream. The original process exit code is checked exactly as before. Consolidated logs are printed when each process finishes; a progress line appears every 30 seconds for longer commands. The baseline and test sources are unchanged. Windows execution remains to be verified.

V4 native runner: directly owns a System.Diagnostics.Process handle and drains both redirected streams concurrently. No null exit code is accepted as zero. A Java source-file probe verifies real exit codes 0, 1 and 7 and both streams before any test execution; use -ValidateRunner to perform only the probe (requires Java 11+). The strict JUnit/XML consistency check is retained. A failed probe stops before any business test or database access. Windows/SQL Server execution is not validated in the preparation environment.

V5 fix: discard the return objects of both asynchronous stream-copy awaiters explicitly. Windows PowerShell may emit VoidTaskResult objects into the success pipeline otherwise. The preflight now requires exactly a scalar Int32 exit code. No test or baseline changes. Windows execution remains to be verified.


## V6 - JDBC preflight
Run `-ValidateDatabase` first. Enter the SQL Server password, not the application demo password. The probe compiles the existing DBConnection.java and executes only SELECT DB_NAME(), SUSER_SNAME(). Full runs prompt again and check JDBC before any suite and before each DB-dependent suite. The native process explicitly receives the current process environment; credentials are never passed as command-line arguments or printed. Failed preflight stops the run as infrastructure-incomplete, without changing baseline or test expectations. Default target localhost:1434, sa, BiluxuryDB_Test; set DB_HOST/DB_PORT/DB_USER explicitly if needed. Windows runtime not verified.
