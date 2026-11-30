param([switch]$Gui)
$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
& (Join-Path $root 'build.ps1')
$out = Join-Path $root 'out'
$libDir = Join-Path $root 'lib'
$libs = @(if (Test-Path -LiteralPath $libDir) { Get-ChildItem -LiteralPath $libDir -Filter '*.jar' | ForEach-Object { $_.FullName } })
$libCp = ($libs -join ';')
$cp = $out
if ($libCp) { $cp = "$out;$libCp" }
& javac -encoding UTF-8 --release 17 -cp $cp -d $out (Join-Path $root 'tests/IntegrationChecks.java') (Join-Path $root 'tests/LifecycleChecks.java')
if ($LASTEXITCODE -ne 0) { throw "Test compilation failed: $LASTEXITCODE" }
$state = Join-Path ([IO.Path]::GetTempPath()) ("chat-checks-" + [guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Path $state | Out-Null
Push-Location -LiteralPath $state
try {
    & java '-Dfile.encoding=UTF-8' '-Dstdout.encoding=UTF-8' '-Dstderr.encoding=UTF-8' -cp $cp IntegrationChecks
    if ($LASTEXITCODE -ne 0) { throw "Integration checks failed: $LASTEXITCODE" }
    if ($Gui) {
        & java '-Dfile.encoding=UTF-8' '-Dstdout.encoding=UTF-8' '-Dstderr.encoding=UTF-8' -cp $cp LifecycleChecks
        if ($LASTEXITCODE -ne 0) { throw "Lifecycle checks failed: $LASTEXITCODE" }
    }
} finally {
    Pop-Location
    # Windows can release a GUI process's directory handle slightly after exit.
    for ($attempt = 0; $attempt -lt 10; $attempt++) {
        try { Remove-Item -LiteralPath $state -Recurse -Force; break }
        catch {
            if ($attempt -eq 9) { throw }
            Start-Sleep -Milliseconds 200
        }
    }
}
