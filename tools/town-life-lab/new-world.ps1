param(
    [ValidateRange(1024, 65535)][int]$ServerPort = 25661,
    [ValidateRange(1024, 65535)][int]$RconPort = 25662,
    [Parameter(Mandatory)][switch]$AcceptMinecraftEula
)
$ErrorActionPreference = 'Stop'
if (!$AcceptMinecraftEula -or $ServerPort -eq $RconPort) { throw 'Use distinct ports and accept the Minecraft EULA.' }
$repo = (Resolve-Path -LiteralPath (Join-Path $PSScriptRoot '../..')).Path
$parent = Join-Path $repo 'neoforge/build/town-life-lab'
$run = Join-Path $parent ([DateTime]::UtcNow.ToString('yyyyMMdd-HHmmss-fff') + '-' + [Guid]::NewGuid().ToString('N').Substring(0, 6))
$labData = Join-Path $run 'world/data/townmarket910/labs'
New-Item -ItemType Directory -Path $labData -Force | Out-Null
'910 lab disposable world' | Set-Content -LiteralPath (Join-Path $labData 'allow.txt') -Encoding utf8NoBOM
'eula=true' | Set-Content -LiteralPath (Join-Path $run 'eula.txt') -Encoding ascii
@"
server-ip=127.0.0.1
server-port=$ServerPort
rcon.port=$RconPort
rcon.password=$([Guid]::NewGuid().ToString('N'))
enable-rcon=true
broadcast-rcon-to-ops=false
online-mode=false
white-list=false
op-permission-level=4
view-distance=32
simulation-distance=5
level-name=world
level-type=minecraft:flat
level-seed=
generate-structures=false
gamemode=survival
spawn-protection=0
allow-flight=true
enforce-secure-profile=false
difficulty=peaceful
max-tick-time=-1
pause-when-empty-seconds=-1
"@ | Set-Content -LiteralPath (Join-Path $run 'server.properties') -Encoding ascii
# Offline UUID of the deliberately separate local test account, not a real player profile.
'[{"uuid":"79a48dd0-a072-3587-9588-76a6b721d966","name":"TownTester","level":4,"bypassesPlayerLimit":true}]' |
    Set-Content -LiteralPath (Join-Path $run 'ops.json') -Encoding ascii
$client = Join-Path $run 'client'
New-Item -ItemType Directory -Path $client | Out-Null
@('renderDistance:32','simulationDistance:5','enableVsync:true','maxFps:35','lang:zh_cn','pauseOnLostFocus:false','fullscreen:false','guiScale:2','tutorialStep:none','soundCategory_master:0.0') |
    Set-Content -LiteralPath (Join-Path $client 'options.txt') -Encoding ascii
$run
