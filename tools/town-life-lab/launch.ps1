param(
    [string]$GradlePath,
    [string]$JavaHome = $env:JAVA_HOME,
    [string]$AssetProperties,
    [ValidateRange(0, 65535)][int]$ServerPort = 0,
    [ValidateRange(0, 65535)][int]$RconPort = 0,
    [switch]$AcceptMinecraftEula
)
$ErrorActionPreference = 'Stop'
if (!$AcceptMinecraftEula) {
    Write-Host 'This starts a fresh local Minecraft server. EULA: https://aka.ms/MinecraftEULA'
    if ((Read-Host 'Type YES if you accept and want to start') -cne 'YES') { return }
}
if ($ServerPort -ne 0 -and $ServerPort -eq $RconPort) { throw 'Choose two distinct loopback ports.' }
$listeners = @()
try {
    foreach ($port in @($ServerPort, $RconPort)) {
        if ($port -ne 0 -and $port -lt 1024) { throw 'Choose port 0 (automatic) or a port from 1024 through 65535.' }
        $probe = [Net.Sockets.TcpListener]::new([Net.IPAddress]::Loopback, $port)
        $listeners += $probe
        try { $probe.Start() } catch { throw "Cannot reserve loopback port $port. Close that session or choose another port." }
    }
    $ServerPort = $listeners[0].LocalEndpoint.Port
    $RconPort = $listeners[1].LocalEndpoint.Port
} finally {
    foreach ($probe in $listeners) { $probe.Stop() }
}
$repo = (Resolve-Path -LiteralPath (Join-Path $PSScriptRoot '../..')).Path
if ($JavaHome) {
    $env:JAVA_HOME = (Resolve-Path -LiteralPath $JavaHome).Path
    if (!(Test-Path -LiteralPath (Join-Path $env:JAVA_HOME 'bin/java.exe'))) { throw 'JavaHome must point to a JDK installation.' }
}
Set-Location -LiteralPath $repo
if (!$GradlePath) { $GradlePath = Join-Path $repo 'gradlew.bat' }
$gradle = (Resolve-Path -LiteralPath $GradlePath).Path
$cache = $false
if ($AssetProperties) {
    $assetFile = (Resolve-Path -LiteralPath $AssetProperties).Path
    $target = Join-Path $repo 'neoforge/build/moddev/minecraft_assets.properties'
    $null = New-Item -ItemType Directory -Path (Split-Path -Parent $target) -Force
    if ($assetFile -ne $target) { Copy-Item -LiteralPath $assetFile -Destination $target -Force }
    $cache = $true
}
$run = & (Join-Path $PSScriptRoot 'new-world.ps1') -ServerPort $ServerPort -RconPort $RconPort -AcceptMinecraftEula
$settings = Get-Content -LiteralPath (Join-Path $run 'server.properties') -Raw | ConvertFrom-StringData
$secret = $settings['rcon.password']

function Invoke-Console([string]$Command) {
    # The endpoint and random credential belong to the loopback-only server just created above.
    $tcp = [Net.Sockets.TcpClient]::new()
    try {
        $tcp.Connect([Net.IPAddress]::Loopback, $RconPort)
        $stream = $tcp.GetStream()
        $stream.ReadTimeout = 15000
        $stream.WriteTimeout = 15000
        $read = [IO.BinaryReader]::new($stream)
        function Send-Frame([int]$Id, [int]$Type, [string]$Value) {
            $body = [Text.Encoding]::UTF8.GetBytes($Value)
            # Minecraft RCON reads a whole frame from one socket read. Send one buffer, not six writes.
            $packet = [IO.MemoryStream]::new($body.Length + 14)
            try {
                $write = [IO.BinaryWriter]::new($packet)
                $write.Write([int]($body.Length + 10))
                $write.Write([int]$Id)
                $write.Write([int]$Type)
                $write.Write([byte[]]$body)
                $write.Write([int16]0)
                $frame = $packet.ToArray()
                $stream.Write($frame, 0, $frame.Length)
            } finally { $packet.Dispose() }
        }
        function Read-Frame([int]$Id) {
            $length = $read.ReadInt32()
            if ($length -lt 10 -or $length -gt 4096 -or $read.ReadInt32() -ne $Id) { throw 'Invalid loopback RCON response.' }
            $null = $read.ReadInt32()
            $body = $read.ReadBytes($length - 8)
            if ($body.Length -ne $length - 8) { throw 'Incomplete loopback RCON response.' }
            [Text.Encoding]::UTF8.GetString($body, 0, $body.Length - 2)
        }
        Send-Frame 73 3 $secret
        $null = Read-Frame 73
        Send-Frame 74 2 $Command
        Read-Frame 74
    } finally { $tcp.Dispose() }
}

$serverLog = Join-Path $run 'launch-server.log'
$childScript = Join-Path $PSScriptRoot 'run-dedicated.ps1'
$shell = (Get-Process -Id $PID).Path
$child = @('-NoProfile', '-NonInteractive', '-ExecutionPolicy', 'Bypass', '-File', ('"{0}"' -f $childScript),
    '-Gradle', ('"{0}"' -f $gradle), '-GameDirectory', ('"{0}"' -f $run))
if ($cache) { $child += '-UseCachedAssets' }
$server = Start-Process -FilePath $shell -ArgumentList $child -WorkingDirectory $repo -PassThru -WindowStyle Hidden `
    -RedirectStandardOutput $serverLog -RedirectStandardError (Join-Path $run 'launch-server-error.log')
Write-Host "Starting private demo world on 127.0.0.1:${ServerPort}: $run"
$deadline = [DateTime]::UtcNow.AddMinutes(3)
$ready = $false
$lastError = 'RCON not available'
try {
    do {
        Start-Sleep -Milliseconds 700
        $server.Refresh()
        if ($server.HasExited) { throw "The isolated server exited. See $serverLog" }
        try { $null = Invoke-Console 'list'; $ready = $true } catch { $lastError = $_.Exception.Message }
    } until ($ready -or [DateTime]::UtcNow -ge $deadline)
    if (!$ready) { throw "Timed out starting the isolated server ($lastError). See $serverLog" }
    $scene = Invoke-Console 'town910lab build'
    if ($scene -notmatch '910 labs ready \(floor Y=(-?\d+)\)') { throw "The server did not install the demo: $scene" }
    $siteHeight = $Matches[1]
    $null = Invoke-Console "setworldspawn 0 $siteHeight 6"
    $null = Invoke-Console 'time set 1000'
    Write-Host $scene
    $clientDir = Join-Path $run 'client'
    $gradleArgs = @('--console=plain', '--max-workers=4', '-I', (Join-Path $PSScriptRoot 'lab-runs.init.gradle'))
    if ($cache) { $gradleArgs += @('--offline', '-x', ':neoforge:downloadAssets') }
    & $gradle @gradleArgs "-Dtown.lab.client=$clientDir" "-Dtown.lab.address=127.0.0.1:$ServerPort" :neoforge:runClient
    if ($LASTEXITCODE -ne 0) { throw "The demo client exited with code $LASTEXITCODE. World and logs: $run" }
} finally {
    if ($ready) {
        try { $null = Invoke-Console 'stop' } catch { Write-Warning "Could not confirm server shutdown. See $serverLog" }
        $null = $server.WaitForExit(18000)
    }
}
