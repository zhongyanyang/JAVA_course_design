$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
Get-Command javac -ErrorAction Stop | Out-Null
$out = Join-Path $root 'out'
New-Item -ItemType Directory -Force -Path $out | Out-Null
$libDir = Join-Path $root 'lib'
$libs = @(if (Test-Path -LiteralPath $libDir) { Get-ChildItem -LiteralPath $libDir -Filter '*.jar' | ForEach-Object { $_.FullName } })
$libCp = ($libs -join ';')
$sources = @(Get-ChildItem -LiteralPath (Join-Path $root 'src') -Recurse -Filter '*.java' | ForEach-Object { $_.FullName })
$list = Join-Path $out 'sources.args'
$lines = @($sources | ForEach-Object { '"' + $_.Replace('\', '/') + '"' })
[IO.File]::WriteAllLines($list, $lines, (New-Object Text.UTF8Encoding($false)))
$javacArgs = @('-J-Dfile.encoding=UTF-8', '-encoding', 'UTF-8', '--release', '17')
if ($libCp) { $javacArgs += @('-cp', $libCp) }
$javacArgs += @('-d', $out, ('@' + $list))
& javac @javacArgs
if ($LASTEXITCODE -ne 0) { throw "javac failed: $LASTEXITCODE" }
Write-Host "Build complete: $out"
