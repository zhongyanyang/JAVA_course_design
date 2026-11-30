param([ValidateRange(1,65535)][int]$Port = 6688, [switch]$Headless)
$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
if (-not (Test-Path -LiteralPath (Join-Path $root 'out/Server/ChatServer.class'))) { & (Join-Path $root 'build.ps1') }
$libDir = Join-Path $root 'lib'
$libs = @(if (Test-Path -LiteralPath $libDir) { Get-ChildItem -LiteralPath $libDir -Filter '*.jar' | ForEach-Object { $_.FullName } })
$libCp = ($libs -join ';')
$cp = (Join-Path $root 'out')
if ($libCp) { $cp = "$cp;$libCp" }
$state = Join-Path $root 'runtime/server'
New-Item -ItemType Directory -Force -Path $state | Out-Null
$launchArgs = @('-Dfile.encoding=UTF-8', '-Dstdout.encoding=UTF-8', '-Dstderr.encoding=UTF-8', "-Dchat.port=$Port", '-cp', $cp, 'Server.ChatServer')
if ($Headless) { $launchArgs += '--headless' }
Push-Location -LiteralPath $state
try {
    & java @launchArgs
    if ($LASTEXITCODE -ne 0) { throw "Server failed: $LASTEXITCODE" }
} finally { Pop-Location }
