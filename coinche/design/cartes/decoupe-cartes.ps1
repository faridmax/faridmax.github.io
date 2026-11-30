# Découpe les 32 cartes (7, 8, 9, 10, V, D, R, As) dans la planche fournie, sans l'ombre portée,
# puis les agrandit ×2 avec un rééchantillonnage bicubique haute qualité (pas d'effet pixelisé).
param(
    [Parameter(Mandatory)] [string] $Source,
    [Parameter(Mandatory)] [string] $OutDir,
    [double] $Scale = 2.0
)
Add-Type -AssemblyName System.Drawing
$bmp = New-Object System.Drawing.Bitmap $Source
function Lum([int]$x, [int]$y) { $c = $bmp.GetPixel($x, $y); [int](($c.R + $c.G + $c.B) / 3) }

$W = 138; $H = 193   # taille d'une carte dans la planche (mesurée)

# Coin haut-gauche approximatif de chaque carte : quadrant (couleur) × rangée × colonne.
$quadrants = @{
    hearts   = @{ rows = @(201, 430, 657);   cols = @(@(55, 242, 430, 617, 805),      @(55, 242, 430, 617, 805),      @(55, 242, 430, 617, 805)) }
    diamonds = @{ rows = @(211, 435, 657);   cols = @(@(1048, 1236, 1423, 1610, 1798), @(1051, 1238, 1426, 1613, 1801), @(1051, 1238, 1426, 1613, 1801)) }
    clubs    = @{ rows = @(931, 1150, 1374); cols = @(@(55, 242, 430, 617, 805),      @(59, 246, 434, 621, 809),      @(59, 246, 434, 621, 809)) }
    spades   = @{ rows = @(931, 1151, 1374); cols = @(@(1051, 1238, 1426, 1613, 1801), @(1051, 1238, 1426, 1613, 1801), @(1051, 1238, 1426, 1613, 1801)) }
}
# Hauteur → (rangée, colonne) dans la planche
$layout = [ordered]@{
    ace = @(0, 0); seven = @(1, 1); eight = @(1, 2); nine = @(1, 3); ten = @(1, 4)
    jack = @(2, 0); queen = @(2, 1); king = @(2, 2)
}

# Affine le coin : premier pixel non blanc en venant de la gauche (à mi-hauteur) et du haut (au milieu).
function Refine([int]$x0, [int]$y0) {
    $midY = $y0 + [int]($H / 2)
    $left = $x0
    for ($x = $x0 - 10; $x -le $x0 + 10; $x++) { if ((Lum $x $midY) -lt 245) { $left = $x; break } }
    $midX = $left + [int]($W / 2)
    $top = $y0
    for ($y = $y0 - 12; $y -le $y0 + 12; $y++) { if ((Lum $midX $y) -lt 245) { $top = $y; break } }
    return @($left, $top)
}

$outW = [int]([math]::Round(($W - 2) * $Scale)); $outH = [int]([math]::Round(($H - 2) * $Scale))
$attrs = New-Object System.Drawing.Imaging.ImageAttributes
$attrs.SetWrapMode([System.Drawing.Drawing2D.WrapMode]::TileFlipXY)
$report = @()

foreach ($suit in $quadrants.Keys) {
    $q = $quadrants[$suit]
    foreach ($rank in $layout.Keys) {
        $r = $layout[$rank][0]; $c = $layout[$rank][1]
        $corner = Refine $q.cols[$r][$c] $q.rows[$r]
        # On retire le liseré gris de 1 px : la carte de l'appli dessine son propre bord arrondi.
        $srcRect = New-Object System.Drawing.Rectangle ($corner[0] + 1), ($corner[1] + 1), ($W - 2), ($H - 2)
        $out = New-Object System.Drawing.Bitmap $outW, $outH
        $g = [System.Drawing.Graphics]::FromImage($out)
        $g.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
        $g.PixelOffsetMode = [System.Drawing.Drawing2D.PixelOffsetMode]::HighQuality
        $g.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::HighQuality
        $g.CompositingQuality = [System.Drawing.Drawing2D.CompositingQuality]::HighQuality
        $dest = New-Object System.Drawing.Rectangle 0, 0, $outW, $outH
        $g.DrawImage($bmp, $dest, $srcRect.X, $srcRect.Y, $srcRect.Width, $srcRect.Height, [System.Drawing.GraphicsUnit]::Pixel, $attrs)
        $g.Dispose()
        $path = Join-Path $OutDir "card_${suit}_${rank}.png"
        $out.Save($path, [System.Drawing.Imaging.ImageFormat]::Png)
        $out.Dispose()
        $report += "{0,-9} {1,-6} coin=({2},{3})" -f $suit, $rank, $corner[0], $corner[1]
    }
}
$bmp.Dispose()
"Taille de sortie : $outW x $outH"
$report
