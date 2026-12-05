param(
    [string]$JavaHome = 'E:\Cloud\jdk-25',
    [string]$MinecraftHome = 'D:\Cloud_Note\AI_Project\minecraft-optimize\910-pack-build-20261205\.minecraft'
)

$ErrorActionPreference = 'Stop'

$projectRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
$propertiesPath = Join-Path $projectRoot 'gradle.properties'
$propertiesText = Get-Content -LiteralPath $propertiesPath -Raw
$versionMatch = [regex]::Match($propertiesText, '(?m)^mod_version=(.+)$')
$version = if ($versionMatch.Success) { $versionMatch.Groups[1].Value.Trim() } else { '1.0.0' }
$javac = Join-Path $JavaHome 'bin\javac.exe'
$jarTool = Join-Path $JavaHome 'bin\jar.exe'
$versionJar = Join-Path $MinecraftHome 'versions\26.3\26.3.jar'
$librariesRoot = Join-Path $MinecraftHome 'libraries'
$aeJar = Join-Path $projectRoot 'libs\appliedenergistics2-26.3.2-alpha.jar'

foreach ($required in @($javac, $jarTool, $versionJar, $librariesRoot, $aeJar)) {
    if (-not (Test-Path -LiteralPath $required)) {
        throw "Missing required build input: $required"
    }
}

$buildRoot = Join-Path $projectRoot 'neoforge\build'
$resolvedBuildRoot = [IO.Path]::GetFullPath($buildRoot)
$classesDir = Join-Path $buildRoot 'offline-classes'
$stageDir = Join-Path $buildRoot 'offline-stage'
$libraryJars = Get-ChildItem -LiteralPath $librariesRoot -Recurse -Filter '*.jar' |
        ForEach-Object FullName
$classPath = (@($versionJar) + $libraryJars + @($aeJar)) -join ';'
$sources = Get-ChildItem -LiteralPath (Join-Path $projectRoot 'neoforge\src\main\java') `
        -Recurse -Filter '*.java' |
        ForEach-Object FullName

foreach ($directory in @($classesDir, $stageDir)) {
    $resolvedDirectory = [IO.Path]::GetFullPath($directory)
    if (-not $resolvedDirectory.StartsWith(
            $resolvedBuildRoot + [IO.Path]::DirectorySeparatorChar,
            [StringComparison]::OrdinalIgnoreCase
    )) {
        throw "Refusing to remove directory outside build output: $resolvedDirectory"
    }
    if (Test-Path -LiteralPath $directory) {
        Remove-Item -LiteralPath $directory -Recurse -Force
    }
    New-Item -ItemType Directory -Force -Path $directory | Out-Null
}

& $javac --release 25 -encoding UTF-8 -classpath $classPath -d $classesDir $sources
if ($LASTEXITCODE -ne 0) {
    throw 'javac failed'
}

Copy-Item -Path (Join-Path $classesDir '*') -Destination $stageDir -Recurse
Copy-Item -Path (Join-Path $projectRoot 'neoforge\src\main\resources\*') `
        -Destination $stageDir -Recurse -Force
Copy-Item -LiteralPath (Join-Path $projectRoot 'LICENSE') `
        -Destination (Join-Path $stageDir 'LICENSE_townmarket910-neoforge')

$modsToml = Join-Path $stageDir 'META-INF\neoforge.mods.toml'
$expandedToml = (Get-Content -LiteralPath $modsToml -Raw).Replace('${version}', $version)
Set-Content -LiteralPath $modsToml -Value $expandedToml -Encoding utf8NoBOM -NoNewline

$artifactName = "townmarket910-neoforge-$version.jar"
$artifact = Join-Path $projectRoot $artifactName
& $jarTool --create --file $artifact -C $stageDir .
if ($LASTEXITCODE -ne 0) {
    throw 'jar packaging failed'
}

$gradleLibs = Join-Path $buildRoot 'libs'
New-Item -ItemType Directory -Force -Path $gradleLibs | Out-Null
Copy-Item -LiteralPath $artifact -Destination (Join-Path $gradleLibs $artifactName) -Force
Write-Output $artifact
