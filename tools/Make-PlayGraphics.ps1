param([string]$Root = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path)
$ErrorActionPreference='Stop'
Add-Type -AssemblyName System.Drawing
$folder=Join-Path $Root 'docs/play-assets'
[System.IO.Directory]::CreateDirectory($folder) | Out-Null
$source=[System.Drawing.Image]::FromFile((Join-Path $Root 'android/app/src/main/res/drawable-nodpi/bincut_icon.png'))
try {
    $icon=New-Object System.Drawing.Bitmap 512,512
    $g=[System.Drawing.Graphics]::FromImage($icon)
    try {
        $g.SmoothingMode='HighQuality'; $g.InterpolationMode='HighQualityBicubic'
        $g.DrawImage($source,0,0,512,512)
        $icon.Save((Join-Path $folder 'icon-512.png'),[System.Drawing.Imaging.ImageFormat]::Png)
    } finally { $g.Dispose(); $icon.Dispose() }
    $banner=New-Object System.Drawing.Bitmap 1024,500,([System.Drawing.Imaging.PixelFormat]::Format24bppRgb)
    $g=[System.Drawing.Graphics]::FromImage($banner)
    try {
        $g.SmoothingMode='HighQuality'; $g.InterpolationMode='HighQualityBicubic'
        $g.TextRenderingHint='AntiAliasGridFit'
        $g.Clear([System.Drawing.Color]::FromArgb(13,16,15))
        $panel=New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(26,32,28))
        $green=New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(166,244,50))
        $white=New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(247,250,247))
        $muted=New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(192,203,194))
        $brand=New-Object System.Drawing.Font 'Segoe UI',64,([System.Drawing.FontStyle]::Bold),([System.Drawing.GraphicsUnit]::Pixel)
        $tag=New-Object System.Drawing.Font 'Malgun Gothic',30,([System.Drawing.FontStyle]::Bold),([System.Drawing.GraphicsUnit]::Pixel)
        try {
            $g.DrawImage($source,62,66,78,78)
            $g.DrawString('BinCut',$brand,$white,57,163)
            $g.DrawString('긴 영상을 숏폼으로',$tag,$muted,62,267)
            $g.FillRectangle($green,64,348,88,6)
            $g.FillRectangle($panel,584,70,374,360)
            $g.FillRectangle($green,610,104,8,292)
            $heights=@(36,60,94,135,84,163,211,121,185,90,147,69,108,44)
            for($i=0;$i -lt $heights.Count;$i++) {
                $h=$heights[$i]; $g.FillRectangle($green,(635+22*$i),(250-$h/2),8,$h)
            }
        } finally { $brand.Dispose(); $tag.Dispose(); $panel.Dispose(); $green.Dispose(); $white.Dispose(); $muted.Dispose() }
        $banner.Save((Join-Path $folder 'feature-1024x500.png'),[System.Drawing.Imaging.ImageFormat]::Png)
    } finally { $g.Dispose(); $banner.Dispose() }
} finally { $source.Dispose() }
