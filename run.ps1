Set-Location $PSScriptRoot
$ErrorActionPreference = "Stop"

Write-Host "===== BILLUXURY MANAGEMENT =====" -ForegroundColor Cyan

# Kiem tra Java
if (-not (Get-Command javac -ErrorAction SilentlyContinue)) {
    Write-Host "Chua cai JDK hoac chua cau hinh PATH." -ForegroundColor Red
    exit 1
}

# Nhap mat khau SQL Server
if (-not $env:DB_PASSWORD) {
    $secret = Read-Host "Nhap mat khau SQL Server" -AsSecureString
    $env:DB_PASSWORD = [System.Net.NetworkCredential]::new("", $secret).Password
}

# Tao thu muc bien dich
New-Item -ItemType Directory -Force -Path out | Out-Null

# Bien dich ma nguon
Write-Host "[1/3] Dang bien dich Java..." -ForegroundColor Yellow

$files = Get-ChildItem src -Recurse -Filter *.java |
    ForEach-Object { $_.FullName }

javac -encoding UTF-8 -cp "lib/*" -d out $files

if ($LASTEXITCODE -ne 0) {
    Write-Host "Bien dich that bai." -ForegroundColor Red
    exit 1
}

# Sao chep tai nguyen
Write-Host "[2/3] Dang sao chep tai nguyen..." -ForegroundColor Yellow
Copy-Item src\image out -Recurse -Force

# Khoi dong ung dung
Write-Host "[3/3] Dang khoi dong ung dung..." -ForegroundColor Green
java -cp "out;lib/*" GUI.Main