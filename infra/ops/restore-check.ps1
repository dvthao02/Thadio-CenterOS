<#
.SYNOPSIS
  Diễn tập khôi phục (OPS-001): khôi phục một tệp sao lưu vào database TẠM trong cùng container, so sánh số dòng từng bảng với database gốc,
  rồi xóa database tạm. Database gốc chỉ bị ghi một thứ: ngày khôi phục thử đạt trong platform.backup_runs.
.PARAMETER Dump
  Đường dẫn tệp .dump do backup.ps1 tạo.
.PARAMETER Container
  Tên container PostgreSQL (mặc định classos-postgres).
.NOTES
  Kết quả "KHÔI PHỤC ĐÚNG" chỉ nghĩa là số dòng mọi bảng platform + schema tenant khớp thời điểm so sánh. Nếu database gốc đang nhận ghi giữa lúc sao lưu và
  so sánh thì số dòng có thể lệch hợp lệ; diễn tập trên môi trường ít ghi hoặc ngay sau khi sao lưu. Đây KHÔNG thay thế việc thử khôi phục sang MÁY khác.
#>
param(
    [Parameter(Mandatory = $true)][string]$Dump,
    [string]$Container = 'classos-postgres'
)
$ErrorActionPreference = 'Stop'
$root = Resolve-Path (Join-Path $PSScriptRoot '..\..')
$cfg = @{}
Get-Content (Join-Path $root '.env') -Encoding UTF8 | ForEach-Object { if ($_ -match '^\s*([A-Z0-9_]+)=(.*)$') { $cfg[$Matches[1]] = $Matches[2] } }
$user = $cfg['CLASSOS_DB_SUPERUSER']; $pw = $cfg['CLASSOS_DB_SUPERUSER_PASSWORD']; $src = $cfg['CLASSOS_DB_NAME']
$tmp = 'classos_restore_check'
if (-not (Test-Path $Dump)) { throw "Không thấy tệp $Dump" }
$sha = "$Dump.sha256"
if (Test-Path $sha) {
    $expected = ((Get-Content $sha -Raw).Trim() -split '\s+')[0]
    if ((Get-FileHash $Dump -Algorithm SHA256).Hash -ne $expected) { throw 'SHA-256 không khớp: tệp sao lưu đã bị thay đổi hoặc hỏng.' }
    Write-Host 'SHA-256 của tệp sao lưu khớp.'
}
else { Write-Warning 'Không có tệp .sha256 đi kèm: không kiểm tra được toàn vẹn tệp.' }

function Psql($db, $sql) {
    $out = docker exec -e PGPASSWORD=$pw -e PGOPTIONS="--client-min-messages=warning" $Container psql -U $user -d $db -v ON_ERROR_STOP=1 -At -c $sql
    if ($LASTEXITCODE -ne 0) { throw "psql lỗi trên $db" }
    return $out
}
$countSql = @"
SELECT t.table_schema || '.' || t.table_name || '=' ||
       (xpath('/row/c/text()', query_to_xml(format('select count(*) as c from %I.%I', t.table_schema, t.table_name), false, true, '')))[1]::text
FROM information_schema.tables t
WHERE t.table_type = 'BASE TABLE' AND (t.table_schema = 'platform' OR t.table_schema ~ '^tn[a-z0-9]{6}$')
  -- Lịch sử sao lưu đổi ngay do chính việc sao lưu, không dùng để so khớp.
  AND t.table_schema || '.' || t.table_name <> 'platform.backup_runs'
ORDER BY 1
"@

Psql 'postgres' "DROP DATABASE IF EXISTS $tmp" | Out-Null
Psql 'postgres' "CREATE DATABASE $tmp" | Out-Null
try {
    $inside = '/tmp/restore-check.dump'
    docker cp $Dump "${Container}:$inside" | Out-Null
    $log = docker exec -e PGPASSWORD=$pw $Container pg_restore -U $user -d $tmp --exit-on-error $inside 2>&1
    if ($LASTEXITCODE -ne 0) { throw "pg_restore thất bại: $log" }
    docker exec $Container rm -f $inside | Out-Null

    $before = @(Psql $src $countSql)
    $after = @(Psql $tmp $countSql)
    Write-Host ("Số bảng so sánh: gốc {0}, khôi phục {1}" -f $before.Count, $after.Count)
    if ($before.Count -eq 0) { throw 'Không có bảng nào để so sánh (database gốc rỗng?).' }
    $diff = Compare-Object $before $after
    if ($diff) {
        $diff | ForEach-Object { Write-Host ("  LỆCH {0} {1}" -f $_.SideIndicator, $_.InputObject) }
        throw 'KHÔI PHỤC KHÔNG KHỚP: số dòng khác nhau (xem các dòng LỆCH ở trên; "<=" là database gốc, "=>" là bản khôi phục).'
    }
    $tenants = Psql $tmp "SELECT count(*) FROM platform.tenants"
    $schemas = Psql $tmp "SELECT count(*) FROM pg_namespace WHERE nspname ~ '^tn[a-z0-9]{6}$'"
    $latest = Psql $tmp "SELECT max(version) FROM platform.flyway_schema_history"
    Write-Host "KHÔI PHỤC ĐÚNG: $($before.Count) bảng khớp số dòng; $tenants tổ chức, $schemas schema tenant, Flyway platform tới phiên bản $latest."
    # Đánh dấu trên màn Backup rằng tệp này đã khôi phục thử đạt (chỉ script làm được, app không có quyền).
    if ((Psql $src "SELECT to_regclass('platform.backup_runs') IS NOT NULL") -eq 't') {
        $leaf = (Split-Path $Dump -Leaf).Replace("'", "''")
        Psql $src "UPDATE platform.backup_runs SET restore_checked_at = now() WHERE file_name = '$leaf'" | Out-Null
    }
}
finally {
    Psql 'postgres' "DROP DATABASE IF EXISTS $tmp" | Out-Null
    Write-Host "Đã xóa database tạm $tmp."
}
