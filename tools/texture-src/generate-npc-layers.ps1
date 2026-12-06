Add-Type -AssemblyName System.Drawing

$root = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$entity = Join-Path $root "neoforge\src\main\resources\assets\townmarket910\textures\entity\resident"
$baseDir = Join-Path $entity "base"
$outfitDir = Join-Path $entity "outfit"
$hairDir = Join-Path $entity "hair"
$accessoryDir = Join-Path $entity "accessory"
foreach ($dir in @($baseDir, $outfitDir, $hairDir, $accessoryDir)) {
    New-Item -ItemType Directory -Path $dir -Force | Out-Null
}

$bases = @{
    "male_light" = "male_street.png"
    "male_tan" = "male_farmer.png"
    "male_dark" = "male_miner.png"
    "female_light" = "female_gardener.png"
    "female_tan" = "female_baker.png"
    "female_dark" = "female_weaver.png"
    "elder_male" = "male_elder.png"
    "elder_female" = "female_elder.png"
    "child_male" = "male_child.png"
    "child_female" = "female_child.png"
}
foreach ($entry in $bases.GetEnumerator()) {
    Copy-Item -LiteralPath (Join-Path $entity $entry.Value) `
        -Destination (Join-Path $baseDir "$($entry.Key).png") -Force
}

function Color([string]$hex) {
    return [System.Drawing.ColorTranslator]::FromHtml($hex)
}

function Overlay([string]$path, [scriptblock]$draw) {
    $bitmap = New-Object System.Drawing.Bitmap 64, 64
    $graphics = [System.Drawing.Graphics]::FromImage($bitmap)
    $graphics.Clear([System.Drawing.Color]::Transparent)
    & $draw $graphics
    $graphics.Dispose()
    $bitmap.Save($path, [System.Drawing.Imaging.ImageFormat]::Png)
    $bitmap.Dispose()
}

function FillBox($g, $x, $y, $w, $h, $color) {
    $brush = New-Object System.Drawing.SolidBrush (Color $color)
    $g.FillRectangle($brush, $x, $y, $w, $h)
    $brush.Dispose()
}

function Outfit([string]$name, [string]$primary, [string]$secondary, [string]$trim) {
    Overlay (Join-Path $outfitDir "$name.png") {
        param($g)
        FillBox $g 16 16 24 16 $primary
        FillBox $g 40 16 16 16 $primary
        FillBox $g 0 16 16 16 $secondary
        FillBox $g 16 27 24 2 $trim
        FillBox $g 40 27 16 2 $trim
        FillBox $g 3 18 10 2 $secondary
        FillBox $g 43 18 10 2 $secondary
    }
}

Outfit "commoner" "#42504A" "#2F3B37" "#C7A45A"
Outfit "farmer" "#7A6334" "#4D442F" "#D2B36D"
Outfit "baker" "#8A6A55" "#F0D8B0" "#B77A55"
Outfit "scholar" "#2D3D58" "#1E293A" "#D7C47A"
Outfit "merchant" "#405C58" "#273E3A" "#C49A42"
Outfit "elder" "#4C4D4A" "#363735" "#B7A98D"
Outfit "weaver" "#5D3F66" "#3E2F4A" "#C9A2D2"
Outfit "smith" "#4A352E" "#2B211D" "#B77B47"
Outfit "guard_officer" "#263B31" "#1A2820" "#D5B65D"
Outfit "aviator" "#4A3A2E" "#263F5B" "#C79C48"

function Hair([string]$name, [string]$color, [string]$accent, [int]$style) {
    Overlay (Join-Path $hairDir "$name.png") {
        param($g)
        FillBox $g 8 0 8 3 $color
        FillBox $g 0 8 8 8 $color
        FillBox $g 16 8 8 8 $color
        FillBox $g 24 8 8 8 $color
        FillBox $g 8 3 8 2 $accent
        if ($style -eq 1) {
            FillBox $g 0 15 8 4 $accent
            FillBox $g 24 15 8 4 $accent
        } elseif ($style -eq 2) {
            FillBox $g 2 14 20 3 $accent
        } elseif ($style -eq 3) {
            FillBox $g 6 0 4 2 $accent
            FillBox $g 24 3 8 5 $accent
        }
    }
}

Hair "short_dark" "#2C211C" "#4A3428" 0
Hair "short_brown" "#634534" "#85634A" 0
Hair "black_bun" "#1C1B20" "#33313A" 2
Hair "long_black" "#211F25" "#403A45" 1
Hair "silver_short" "#B8B6AE" "#D9D7CF" 0
Hair "grey_bun" "#77746E" "#A29E95" 2
Hair "child_mop" "#493026" "#694A38" 3
Hair "auburn_wave" "#6A342D" "#91554A" 1

function Accessory([string]$name, [scriptblock]$draw) {
    Overlay (Join-Path $accessoryDir "$name.png") $draw
}

Accessory "none" { param($g) }
Accessory "glasses" {
    param($g)
    FillBox $g 8 11 8 1 "#1B1A18"
    FillBox $g 10 10 2 1 "#D8C56B"
    FillBox $g 13 10 2 1 "#D8C56B"
}
Accessory "apron" {
    param($g)
    FillBox $g 20 22 8 10 "#D9D2BD"
    FillBox $g 19 21 10 1 "#7B6348"
}
Accessory "hat_yellow" {
    param($g)
    FillBox $g 8 0 8 6 "#D8A944"
    FillBox $g 7 5 10 1 "#F1D27A"
}
Accessory "hat_blue" {
    param($g)
    FillBox $g 8 0 8 6 "#263F5B"
    FillBox $g 7 5 10 1 "#D4B764"
}
Accessory "scarf" {
    param($g)
    FillBox $g 18 18 20 3 "#A84F45"
    FillBox $g 30 21 4 8 "#C96B5A"
}
Accessory "goggles" {
    param($g)
    FillBox $g 8 10 8 1 "#2A211B"
    FillBox $g 9 9 2 2 "#8EAEB2"
    FillBox $g 13 9 2 2 "#8EAEB2"
    FillBox $g 11 10 2 1 "#C69D50"
}
Accessory "special_halo" {
    param($g)
    FillBox $g 8 0 8 1 "#FFD55C"
    FillBox $g 0 8 8 2 "#E4B84F"
    FillBox $g 16 8 8 2 "#E4B84F"
    FillBox $g 24 8 8 1 "#FFD55C"
    FillBox $g 16 18 24 2 "#E4B84F"
}
