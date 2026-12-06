param(
    [string]$JavaHome = 'E:\Cloud\jdk-25',
    [string]$GradleBat = 'E:\Cloud\gradle-9.5.1\bin\gradle.bat',
    [string]$TestInstance = 'C:\Users\Starsleap\Desktop\MC\.minecraft\versions\910 菜市场 v0.0.2 · 隔离测试'
)

$ErrorActionPreference = 'Stop'

$projectRoot = (Resolve-Path -LiteralPath (Split-Path -Parent (Split-Path -Parent $PSScriptRoot))).Path
$propertiesPath = Join-Path $projectRoot 'gradle.properties'
$properties = Get-Content -LiteralPath $propertiesPath -Raw
$versionMatch = [regex]::Match($properties, '(?m)^mod_version=(.+)$')
if (-not $versionMatch.Success) {
    throw 'mod_version is missing from gradle.properties'
}

$version = $versionMatch.Groups[1].Value.Trim()
$artifactName = "townmarket910-neoforge-$version.jar"
$buildJar = Join-Path $projectRoot "neoforge\build\libs\$artifactName"
$rootJar = Join-Path $projectRoot $artifactName
$instanceRoot = (Resolve-Path -LiteralPath $TestInstance).Path
$modsRoot = (Resolve-Path -LiteralPath (Join-Path $instanceRoot 'mods')).Path
$installedJar = Join-Path $modsRoot $artifactName
$timestamp = Get-Date -Format 'yyyyMMdd-HHmmss'
$backupRoot = Join-Path $projectRoot "deployment-backups\release-v$version-$timestamp"
$releaseManifestPath = Join-Path $projectRoot 'release-manifest.json'
$buildRevision = 1
if (Test-Path -LiteralPath $releaseManifestPath) {
    try {
        $previousManifest = Get-Content -LiteralPath $releaseManifestPath -Raw |
                ConvertFrom-Json
        if ($previousManifest.version -eq $version) {
            $previousRevision = if ($previousManifest.buildRevision) {
                [int]$previousManifest.buildRevision
            } else {
                1
            }
            $buildRevision = $previousRevision + 1
        }
    } catch {
        throw "Could not read previous release manifest: $releaseManifestPath"
    }
}

$env:JAVA_HOME = $JavaHome
$env:Path = (Join-Path $JavaHome 'bin') + ';' + $env:Path
& $GradleBat ':neoforge:build' '--stacktrace'
if ($LASTEXITCODE -ne 0) {
    throw 'Gradle build failed'
}
if (-not (Test-Path -LiteralPath $buildJar)) {
    throw "Built JAR not found: $buildJar"
}

New-Item -ItemType Directory -Path $backupRoot -Force | Out-Null

Get-ChildItem -LiteralPath $modsRoot -Filter 'townmarket910-neoforge-*.jar' -File |
        ForEach-Object {
            $resolved = $_.FullName
            if (-not $resolved.StartsWith(
                    $modsRoot + [IO.Path]::DirectorySeparatorChar,
                    [StringComparison]::OrdinalIgnoreCase
            )) {
                throw "Refusing to move unexpected mod JAR: $resolved"
            }
            Copy-Item -LiteralPath $resolved -Destination (Join-Path $backupRoot $_.Name) -Force
            if (-not $_.Name.Equals($artifactName, [StringComparison]::OrdinalIgnoreCase)) {
                Move-Item -LiteralPath $resolved -Destination (Join-Path $backupRoot "retired-$($_.Name)")
            }
        }

Copy-Item -LiteralPath $buildJar -Destination $rootJar -Force
Copy-Item -LiteralPath $buildJar -Destination $installedJar -Force

$legacyConfig = Join-Path $instanceRoot 'config\910'
if (Test-Path -LiteralPath $legacyConfig) {
    $configRoot = (Resolve-Path -LiteralPath (Join-Path $instanceRoot 'config')).Path
    $legacyResolved = (Resolve-Path -LiteralPath $legacyConfig).Path
    if (-not $legacyResolved.StartsWith(
            $configRoot + [IO.Path]::DirectorySeparatorChar,
            [StringComparison]::OrdinalIgnoreCase
    )) {
        throw "Refusing to move unexpected config directory: $legacyResolved"
    }
    Move-Item -LiteralPath $legacyResolved -Destination (Join-Path $backupRoot 'legacy-config-910')
}

$buildHash = (Get-FileHash -LiteralPath $buildJar -Algorithm SHA256).Hash
$rootHash = (Get-FileHash -LiteralPath $rootJar -Algorithm SHA256).Hash
$installedHash = (Get-FileHash -LiteralPath $installedJar -Algorithm SHA256).Hash
if ($buildHash -ne $rootHash -or $buildHash -ne $installedHash) {
    throw 'Deployed JAR hash does not match the build output'
}

$manifest = [ordered]@{
    version = $version
    buildRevision = $buildRevision
    builtAt = (Get-Date).ToString('o')
    artifact = $artifactName
    sha256 = $buildHash
    buildOutput = $buildJar
    repositoryCopy = $rootJar
    testInstance = $installedJar
    backupDirectory = $backupRoot
    releaseNote = ".github/changelogs/v$version.md"
    publishedTag = "v$version"
    stabilizationTag = "v$version-r$buildRevision"
    worldConfig = '<world>/data/townmarket910/config/'
}
$manifest |
        ConvertTo-Json |
        Set-Content -LiteralPath $releaseManifestPath -Encoding utf8NoBOM
$manifest |
        ConvertTo-Json |
        Set-Content -LiteralPath (Join-Path $backupRoot 'release.json') -Encoding utf8NoBOM

Write-Output "Version: $version"
Write-Output "Build revision: r$buildRevision"
Write-Output "SHA-256: $buildHash"
Write-Output "Installed: $installedJar"
Write-Output "Backup: $backupRoot"
