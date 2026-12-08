<#
.SYNOPSIS
  Sao lưu toàn bộ database ClassOS (schema platform + mọi schema tenant) thành một tệp pg_dump dạng custom, kèm bản sao role (globals).
.DESCRIPTION
  Chạy trên máy có Docker và container PostgreSQL của compose.yml (mặc định classos-postgres). Đọc thông tin từ .env ở thư mục gốc repo
  (CLASSOS_DB_NAME, CLASSOS_DB_SUPERUSER, CLASSOS_DB_SUPERUSER_PASSWORD). Tệp sao lưu chứa dữ liệu cá nhân của học viên/phụ huynh:
  lưu NGOÀI repo, mã hóa khi đưa ra khỏi máy, giới hạn quyền truy cập (xem docs/OPS_RUNBOOK.md). Script KHÔNG tự mã hóa hay tự tải đi đâu.
.PARAMETER OutDir
  Thư mục lưu tệp (mặc định .\backups ở thư mục hiện tại; KHÔNG đặt trong repo).
.EXAMPLE
  .\infra\ops\backup.ps1 -OutDir D:\classos-backups
#>
param(
    [string]$OutDir = (Join-Path (Get-Location) 'backups'),
    [string]$Container = 'classos-postgres'
)
$ErrorActionPreference = 'Stop'
$root = Resolve-Path (Join-Path $PSScriptRoot '..\..')
$envFile = Join-Path $root '.env'
if (-not (Test-Path $envFile)) { throw "Không thấy $envFile (sao chép từ .env.example)." }
$cfg = @{}
Get-Content $envFile -Encoding UTF8 | ForEach-Object { if ($_ -match '^\s*([A-Z0-9_]+)=(.*)$') { $cfg[$Matches[1]] = $Matches[2] } }
foreach ($k in 'CLASSOS_DB_NAME','CLASSOS_DB_SUPERUSER','CLASSOS_DB_SUPERUSER_PASSWORD') { if (-not $cfg[$k]) { throw "Thiếu $k trong .env" } }

New-Item -ItemType Directory -Force $OutDir | Out-Null
$stamp = Get-Date -Format 'yyyyMMdd-HHmmss'
$dump = Join-Path $OutDir "classos-$stamp.dump"
$globals = Join-Path $OutDir "classos-$stamp.globals.sql"

# pg_dump chạy TRONG container, ghi ra tệp trong container rồi sao chép ra (tránh làm hỏng dữ liệu nhị phân qua pipe của PowerShell).
$inside = "/tmp/classos-$stamp.dump"
docker exec -e PGPASSWORD=$($cfg['CLASSOS_DB_SUPERUSER_PASSWORD']) $Container pg_dump -U $cfg['CLASSOS_DB_SUPERUSER'] -d $cfg['CLASSOS_DB_NAME'] -Fc -f $inside
if ($LASTEXITCODE -ne 0) { throw 'pg_dump thất bại.' }
docker cp "${Container}:$inside" $dump | Out-Null
docker exec $Container rm -f $inside | Out-Null
# Role (classos_migration/platform/tenant) là đối tượng cấp cluster nên không nằm trong pg_dump của một database; lưu kèm để dựng lại môi trường mới.
# Cố ý bỏ mật khẩu băm khỏi bản globals (--no-role-passwords): mật khẩu role đặt lại từ bí mật của môi trường mới.
docker exec -e PGPASSWORD=$($cfg['CLASSOS_DB_SUPERUSER_PASSWORD']) $Container pg_dumpall -U $cfg['CLASSOS_DB_SUPERUSER'] --globals-only --no-role-passwords | Out-File -Encoding utf8 $globals
if ($LASTEXITCODE -ne 0) { throw 'pg_dumpall thất bại.' }

$hash = (Get-FileHash $dump -Algorithm SHA256).Hash
"$hash  $(Split-Path $dump -Leaf)" | Out-File -Encoding ascii "$dump.sha256"
Write-Host ("Đã sao lưu: {0} ({1:N0} byte), SHA-256 {2}" -f $dump, (Get-Item $dump).Length, $hash)
Write-Host "Role (không có mật khẩu): $globals"

# Ghi vào lịch sử để màn Backup của Admin Portal thấy. Database chưa có bảng này (chưa tới migration V019) thì bỏ qua.
$psql = @('exec', '-e', "PGPASSWORD=$($cfg['CLASSOS_DB_SUPERUSER_PASSWORD'])", $Container, 'psql', '-U', $cfg['CLASSOS_DB_SUPERUSER'], '-d', $cfg['CLASSOS_DB_NAME'], '-v', 'ON_ERROR_STOP=1', '-At', '-c')
if ((docker @psql "SELECT to_regclass('platform.backup_runs') IS NOT NULL") -eq 't') {
    docker @psql "INSERT INTO platform.backup_runs (source, status, started_at, finished_at, file_name, size_bytes, sha256) VALUES ('SCRIPT', 'SUCCEEDED', now(), now(), '$(Split-Path $dump -Leaf)', $((Get-Item $dump).Length), '$hash')" | Out-Null
    if ($LASTEXITCODE -ne 0) { Write-Warning 'Sao lưu xong nhưng không ghi được vào lịch sử trên Admin Portal.' }
}
Write-Host 'Bước tiếp theo BẮT BUỘC: chạy infra\ops\restore-check.ps1 để chứng minh bản sao lưu khôi phục được (OPS-001).'
