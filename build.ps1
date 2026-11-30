$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
if (-not (Get-Command javac -CommandType Application -ErrorAction SilentlyContinue)) {
    throw 'javac was not found on PATH. Install JDK 17 or later and reopen your terminal.'
}
$out = Join-Path $root 'out'
New-Item -ItemType Directory -Force -Path $out | Out-Null
$sources = @(Get-ChildItem -LiteralPath (Join-Path $root 'src') -Recurse -Filter '*.java' | ForEach-Object { $_.FullName })
$list = Join-Path $out 'sources.args'
$lines = @($sources | ForEach-Object { '"' + $_.Replace('\', '/') + '"' })
[IO.File]::WriteAllLines($list, $lines, (New-Object Text.UTF8Encoding($false)))
& javac '-J-Dfile.encoding=UTF-8' -encoding UTF-8 --release 17 -d $out ('@' + $list)
if ($LASTEXITCODE -ne 0) { throw "javac failed: $LASTEXITCODE" }
Write-Host "Build complete: $out"
