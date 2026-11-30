param([ValidatePattern('^[a-zA-Z0-9_-]+$')][string]$Instance = "client-$PID")
$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
if (-not (Test-Path -LiteralPath (Join-Path $root 'out/client/Client.class'))) { & (Join-Path $root 'build.ps1') }
$libDir = Join-Path $root 'lib'
$libs = @(if (Test-Path -LiteralPath $libDir) { Get-ChildItem -LiteralPath $libDir -Filter '*.jar' | ForEach-Object { $_.FullName } })
$libCp = ($libs -join ';')
$cp = (Join-Path $root 'out')
if ($libCp) { $cp = "$cp;$libCp" }
$state = Join-Path $root ("runtime/" + $Instance)
New-Item -ItemType Directory -Force -Path $state | Out-Null
Push-Location -LiteralPath $state
try {
    & java '-Dfile.encoding=UTF-8' '-Dstdout.encoding=UTF-8' '-Dstderr.encoding=UTF-8' -cp $cp client.Client
    if ($LASTEXITCODE -ne 0) { throw "Client failed: $LASTEXITCODE" }
} finally { Pop-Location }
