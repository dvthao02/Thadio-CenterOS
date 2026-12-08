<#
.SYNOPSIS
  Lưới an toàn: chạy toàn bộ kiểm tra trước khi coi một thay đổi là xong.
  Backend: mvnw verify (cần Docker). Frontend: lint, typecheck, test, build.
.DESCRIPTION
  Backend được build trên BẢN SAO trong thư mục tạm, để không ghi đè target\*.jar của API đang chạy (Windows khóa tệp jar).
  Không cài dependency, không đụng database đang dùng (test dùng Testcontainers).
.PARAMETER SkipBackend
  Bỏ qua backend (khi chỉ sửa frontend). Kết quả khi đó KHÔNG đủ để coi là xong nếu đã sửa backend.
.PARAMETER SkipFrontend
  Bỏ qua frontend.
#>
param(
    [switch]$SkipBackend,
    [switch]$SkipFrontend
)
$ErrorActionPreference = 'Stop'
$root = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
$results = [ordered]@{}

function Invoke-Step([string]$Name, [string]$Directory, [scriptblock]$Command) {
    Write-Host "`n=== $Name ===" -ForegroundColor Cyan
    Push-Location $Directory
    try {
        $global:LASTEXITCODE = 0
        & $Command
        $script:results[$Name] = ($LASTEXITCODE -eq 0)
    }
    catch {
        Write-Host $_ -ForegroundColor Red
        $script:results[$Name] = $false
    }
    finally { Pop-Location }
}

if (-not $SkipBackend) {
    $work = Join-Path $env:TEMP 'classos-check'
    robocopy (Join-Path $root 'backend') (Join-Path $work 'backend') /MIR /XD target /NFL /NDL /NJH /NJS /NP | Out-Null
    if ($LASTEXITCODE -ge 8) { throw 'Không sao chép được backend sang thư mục tạm.' }
    robocopy (Join-Path $root 'infra') (Join-Path $work 'infra') /MIR /NFL /NDL /NJH /NJS /NP | Out-Null
    if ($LASTEXITCODE -ge 8) { throw 'Không sao chép được infra sang thư mục tạm.' }
    Copy-Item (Join-Path $root 'compose.yml') $work -Force
    Invoke-Step 'backend verify' (Join-Path $work 'backend') { .\mvnw.cmd -B -q clean verify }
}

if (-not $SkipFrontend) {
    $frontend = Join-Path $root 'frontend'
    Invoke-Step 'frontend lint' $frontend { pnpm lint }
    Invoke-Step 'frontend typecheck' $frontend { pnpm typecheck }
    Invoke-Step 'frontend test' $frontend { pnpm test }
    # next build tự sửa next-env.d.ts; giữ nguyên bản đang có để không tạo thay đổi giả trong Git.
    $nextEnv = Join-Path $frontend 'next-env.d.ts'
    $original = if (Test-Path $nextEnv) { [IO.File]::ReadAllBytes($nextEnv) } else { $null }
    try { Invoke-Step 'frontend build' $frontend { pnpm build } }
    finally { if ($null -ne $original) { [IO.File]::WriteAllBytes($nextEnv, $original) } }
}

Write-Host "`n=== Kết quả ==="
foreach ($entry in $results.GetEnumerator()) {
    $label = if ($entry.Value) { 'ĐẠT ' } else { 'LỖI ' }
    $color = if ($entry.Value) { 'Green' } else { 'Red' }
    Write-Host "$label $($entry.Key)" -ForegroundColor $color
}
if ($results.Count -eq 0) { Write-Host 'Không chạy bước nào.' -ForegroundColor Red; exit 1 }
if ($results.Values -contains $false) { exit 1 }
exit 0
