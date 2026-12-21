# SkyView simgesini (drawable/ic_skyview_*.xml ile aynı çizim) PNG olarak üretir.
# Bazı araç launcher'ları uyarlanabilir simgeyi okuyamadığı için PNG gerekir.
param([string]$ResDir)
Add-Type -AssemblyName System.Drawing

function Q([System.Drawing.Drawing2D.GraphicsPath]$p, [float]$x0, [float]$y0, [float]$cx, [float]$cy, [float]$x1, [float]$y1) {
    # ikinci derece eğriyi üçüncü dereceye çevir
    $p.AddBezier($x0, $y0, ($x0 + 2 * ($cx - $x0) / 3), ($y0 + 2 * ($cy - $y0) / 3),
        ($x1 + 2 * ($cx - $x1) / 3), ($y1 + 2 * ($cy - $y1) / 3), $x1, $y1)
}

function Draw-Icon([int]$S, [string]$file) {
    $bmp = New-Object System.Drawing.Bitmap $S, $S
    $g = [System.Drawing.Graphics]::FromImage($bmp)
    $g.SmoothingMode = 'AntiAlias'
    $g.Clear([System.Drawing.Color]::Transparent)
    # Yuvarlak, gece mavisinden gökyüzü mavisine
    $rect = New-Object System.Drawing.RectangleF 0, 0, $S, $S
    $bg = New-Object System.Drawing.Drawing2D.LinearGradientBrush $rect,
        ([System.Drawing.Color]::FromArgb(255, 11, 29, 58)), ([System.Drawing.Color]::FromArgb(255, 30, 136, 229)), 90
    $g.FillEllipse($bg, 0, 0, $S - 1, $S - 1)
    # 108'lik çizim alanının 18..90 bölgesi simgeyi doldurur
    $k = $S / 72.0
    $g.ScaleTransform($k, $k)
    $g.TranslateTransform(-18, -18)
    $sky = [System.Drawing.Color]::FromArgb(255, 127, 211, 255)
    $pen = New-Object System.Drawing.Pen $sky, 3.5
    $pen.StartCap = 'Round'; $pen.EndCap = 'Round'
    $g.DrawArc($pen, 30, 28, 48, 48, 180, 180)
    $white = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::White)
    $g.FillEllipse($white, 50.5, 26.5, 7, 7)
    # Araç gövdesi
    $p = New-Object System.Drawing.Drawing2D.GraphicsPath
    $p.AddLine(38, 62, 42, 52); Q $p 42 52 43 50 46 50; $p.AddLine(46, 50, 62, 50); Q $p 62 50 65 50 66 52
    $p.AddLine(66, 52, 70, 62); Q $p 70 62 73 63 73 66; $p.AddLine(73, 66, 73, 74); Q $p 73 74 73 76 71 76
    $p.AddLine(71, 76, 69, 76); $p.AddLine(69, 76, 69, 79); Q $p 69 79 69 81 67 81; $p.AddLine(67, 81, 64, 81)
    Q $p 64 81 62 81 62 79; $p.AddLine(62, 79, 62, 76); $p.AddLine(62, 76, 46, 76); $p.AddLine(46, 76, 46, 79)
    Q $p 46 79 46 81 44 81; $p.AddLine(44, 81, 41, 81); Q $p 41 81 39 81 39 79; $p.AddLine(39, 79, 39, 76)
    $p.AddLine(39, 76, 37, 76); Q $p 37 76 35 76 35 74; $p.AddLine(35, 74, 35, 66); Q $p 35 66 35 63 38 62
    $p.CloseFigure()
    $g.FillPath($white, $p)
    $glass = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(255, 21, 101, 192))
    $w = New-Object System.Drawing.Drawing2D.GraphicsPath
    $w.AddPolygon(@((New-Object System.Drawing.PointF 44, 61), (New-Object System.Drawing.PointF 46.8, 53),
        (New-Object System.Drawing.PointF 61.2, 53), (New-Object System.Drawing.PointF 64, 61)))
    $g.FillPath($glass, $w)
    $lamp = New-Object System.Drawing.SolidBrush $sky
    $g.FillRectangle($lamp, 39, 66, 7, 4); $g.FillRectangle($lamp, 62, 66, 7, 4)
    $g.Dispose()
    $bmp.Save($file, [System.Drawing.Imaging.ImageFormat]::Png)
    $bmp.Dispose()
}

$sizes = @{ 'mdpi' = 48; 'hdpi' = 72; 'xhdpi' = 96; 'xxhdpi' = 144; 'xxxhdpi' = 192 }
foreach ($d in $sizes.Keys) {
    $dir = Join-Path $ResDir "mipmap-$d"
    New-Item -ItemType Directory -Force $dir | Out-Null
    Draw-Icon $sizes[$d] (Join-Path $dir 'ic_skyview.png')
}
Draw-Icon 512 (Join-Path $ResDir '..\..\..\..\simge-512.png')
