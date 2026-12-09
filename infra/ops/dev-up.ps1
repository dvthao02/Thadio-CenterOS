<#
.SYNOPSIS
  Đưa API và worker dev lên bản mã đang có trên máy bằng một lệnh: build, sao lưu, migrate, khởi động lại.
.DESCRIPTION
  Chỉ dùng cho máy dev. Frontend (pnpm dev) tự nạp thay đổi nên không cần chạy lại.
  Backend được build trên BẢN SAO trong thư mục tạm: build lỗi thì API cũ vẫn chạy nguyên.
  Không chạy test (dùng check.ps1 cho việc đó). Log nằm trong %TEMP%\classos-dev.
.PARAMETER SkipBackup
  Bỏ bước sao lưu (chỉ khi lần sửa không có migration mới).
.PARAMETER BackupDir
  Thư mục lưu bản sao lưu, ngoài repo.
.EXAMPLE
  .\infra\ops\dev-up.ps1
#>
param(
    [switch]$SkipBackup,
    [string]$BackupDir = 'D:\classos-backups'
)
$ErrorActionPreference = 'Stop'
$root = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
$work = Join-Path $env:TEMP 'classos-dev'
$jarName = 'backend-0.0.1-SNAPSHOT.jar'
$target = Join-Path $root 'backend\target'
$jar = Join-Path $target $jarName

$envFile = Join-Path $root '.env'
if (-not (Test-Path $envFile)) { throw "Không thấy $envFile (sao chép từ .env.example)." }
Get-Content $envFile -Encoding UTF8 | ForEach-Object {
    if ($_ -match '^\s*([A-Z0-9_]+)=(.*)$') { Set-Item -Path "Env:$($Matches[1])" -Value $Matches[2] }
}

Write-Host '=== Build backend ===' -ForegroundColor Cyan
robocopy (Join-Path $root 'backend') (Join-Path $work 'backend') /MIR /XD target /NFL /NDL /NJH /NJS /NP | Out-Null
if ($LASTEXITCODE -ge 8) { throw 'Không sao chép được backend sang thư mục tạm.' }
Push-Location (Join-Path $work 'backend')
try {
    .\mvnw.cmd -B -q clean package '-Dmaven.test.skip=true'
    if ($LASTEXITCODE -ne 0) { throw 'Build lỗi. API cũ vẫn đang chạy.' }
}
finally { Pop-Location }

Write-Host '=== Dừng API và worker cũ ===' -ForegroundColor Cyan
Get-CimInstance Win32_Process -Filter "Name='java.exe'" | Where-Object { $_.CommandLine -like "*$jarName*" } | ForEach-Object {
    Stop-Process -Id $_.ProcessId -Force -Confirm:$false
    Wait-Process -Id $_.ProcessId -Timeout 30 -ErrorAction SilentlyContinue
}

# Sao lưu và khôi phục thử TRƯỚC khi migrate, lúc không còn ai ghi: sau migrate thì số bảng đã khác, so sánh vô nghĩa.
if (-not $SkipBackup) {
    Write-Host '=== Sao lưu và khôi phục thử ===' -ForegroundColor Cyan
    & (Join-Path $PSScriptRoot 'backup.ps1') -OutDir $BackupDir
    $dump = Get-ChildItem $BackupDir -Filter 'classos-*.dump' | Sort-Object LastWriteTime | Select-Object -Last 1
    & (Join-Path $PSScriptRoot 'restore-check.ps1') -Dump $dump.FullName
}

New-Item -ItemType Directory -Force $target | Out-Null
Copy-Item (Join-Path $work "backend\target\$jarName") $jar -Force

Set-Location (Join-Path $root 'backend')
Write-Host '=== Migrate platform ===' -ForegroundColor Cyan
java -jar $jar --spring.profiles.active=migrate-platform | Out-File -Encoding utf8 (Join-Path $work 'migrate-platform.log')
if ($LASTEXITCODE -ne 0) { throw "Migrate platform lỗi, xem $work\migrate-platform.log. API đang dừng." }

Write-Host '=== Migrate các trung tâm ===' -ForegroundColor Cyan
java -jar $jar --spring.profiles.active=migrate-tenants | Out-File -Encoding utf8 (Join-Path $work 'migrate-tenants.log')
if ($LASTEXITCODE -ne 0) { Write-Warning "Có trung tâm migrate lỗi, xem $work\migrate-tenants.log. Vẫn khởi động tiếp." }

Write-Host '=== Khởi động API và worker ===' -ForegroundColor Cyan
if (-not $env:CLASSOS_SECURITY_COOKIE_SECURE) { $env:CLASSOS_SECURITY_COOKIE_SECURE = 'false' }
function Start-Backend([string]$Name, [string[]]$Arguments) {
    Start-Process java -ArgumentList (@('-jar', "target\$jarName") + $Arguments) -WorkingDirectory (Join-Path $root 'backend') -WindowStyle Hidden `
        -RedirectStandardOutput (Join-Path $work "$Name.log") -RedirectStandardError (Join-Path $work "$Name.err.log") | Out-Null
}
Start-Backend 'api' @()
# Worker sao lưu theo yêu cầu từ Admin Portal; mặc định cho PostgreSQL chạy trong Docker.
if (-not $env:CLASSOS_BACKUP_DIR) { $env:CLASSOS_BACKUP_DIR = $BackupDir }
if (-not $env:CLASSOS_BACKUP_COMMAND) { $env:CLASSOS_BACKUP_COMMAND = 'docker,exec,-e,PGPASSWORD,classos-postgres,pg_dump' }
if (-not $env:CLASSOS_BACKUP_DB_HOST) { $env:CLASSOS_BACKUP_DB_HOST = 'localhost' }
if (-not $env:CLASSOS_BACKUP_DB_PORT) { $env:CLASSOS_BACKUP_DB_PORT = '5432' }
Start-Backend 'worker' @('--spring.profiles.active=provision-worker')

foreach ($attempt in 1..60) {
    Start-Sleep -Seconds 2
    try {
        if ((Invoke-RestMethod 'http://localhost:8080/actuator/health' -TimeoutSec 5).status -eq 'UP') {
            Write-Host 'XONG: API đã chạy bản mới. Tải lại trang trên trình duyệt.' -ForegroundColor Green
            exit 0
        }
    }
    catch { }
}
Write-Host "API chưa báo UP sau 2 phút, xem $work\api.log" -ForegroundColor Red
exit 1
