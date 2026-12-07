param(
    [Parameter(Mandatory)][string]$Gradle,
    [Parameter(Mandatory)][string]$GameDirectory,
    [switch]$UseCachedAssets
)
$ErrorActionPreference = 'Stop'
Set-Location -LiteralPath (Join-Path $PSScriptRoot '../..')
$gradleArgs = @('--console=plain', '--max-workers=4', '-I', (Join-Path $PSScriptRoot 'lab-runs.init.gradle'))
if ($UseCachedAssets) { $gradleArgs += @('--offline', '-x', ':neoforge:downloadAssets') }
& $Gradle @gradleArgs "-Dtown.lab.server=$GameDirectory" :neoforge:runServer
exit $LASTEXITCODE
