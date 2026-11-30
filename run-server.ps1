param([ValidateRange(1,65535)][int]$Port = 6688, [switch]$Headless)
$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
if (-not (Get-Command java -CommandType Application -ErrorAction SilentlyContinue)) {
    throw 'java was not found on PATH. Install JDK 17 or later and reopen your terminal.'
}
if (-not (Test-Path -LiteralPath (Join-Path $root 'out/Server/ChatServer.class'))) { & (Join-Path $root 'build.ps1') }
$state = Join-Path $root 'runtime/server'
New-Item -ItemType Directory -Force -Path $state | Out-Null
$launchArgs = @('-Dfile.encoding=UTF-8', '-Dstdout.encoding=UTF-8', '-Dstderr.encoding=UTF-8', "-Dchat.port=$Port", '-cp', (Join-Path $root 'out'), 'Server.ChatServer')
if ($Headless) { $launchArgs += '--headless' }
Push-Location -LiteralPath $state
try {
    & java @launchArgs
    if ($LASTEXITCODE -ne 0) { throw "Server failed: $LASTEXITCODE" }
} finally { Pop-Location }
