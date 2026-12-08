Billuxury - Full Test Suite Coverage (JaCoCo)

Extract into the Billuxury_Git repository root. This archive adds only:
  tests/2.7_KiemThuTuDong_HoiQuy/run-full-coverage.ps1
  tests/2.7_KiemThuTuDong_HoiQuy/README_COVERAGE.txt
It does not replace run-regression-tests.ps1 or baseline.csv.

Prerequisites: Windows desktop, Java 21, existing V6 tests and baseline,
JaCoCo 0.8.13 installed under out/tools/jacoco, SQL Server test DB backup.
Set DB_NAME=BiluxuryDB_Test; never run against original DB. Close app.
Run from repo root:
  powershell -ExecutionPolicy Bypass -File .\tests\2.7_KiemThuTuDong_HoiQuy\run-full-coverage.ps1
The script requests SQL password and demo password as in V6.

The script uses V6 preflight and result comparison, compiles with debug
metadata, attaches an agent only to each JUnit execution, saves five
.exec files, verifies identical application bytecode across the five
suites, merges execution data and creates application-only HTML/XML/CSV.
Results are under out/coverage-full/Run_*/; previous evidence untouched.
Exit 3 means known failures/recovered tests require review; not a runner
failure by itself. Exit 2 means incomplete/invalid; inspect logs.
Instrumented performance results are diagnostic only, not official SLA
or performance evidence. Do not change thresholds or baseline to pass.

Static review of modifications performed; not executed against Windows
Swing or SQL Server in this environment.
