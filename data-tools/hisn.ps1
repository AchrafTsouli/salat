$ErrorActionPreference="Stop"
Set-Location (Split-Path $PSScriptRoot -Parent)
New-Item -ItemType Directory -Force .cache/hisn | Out-Null
$base='https://binwahaf.com/ar/audio-book-lesson'
if(!(Test-Path .cache/hisn/1054.html)){Invoke-WebRequest "$base/1054/" -OutFile .cache/hisn/1054.html}
$numbers=[regex]::Matches((Get-Content .cache/hisn/1054.html -Raw),'href="https://binwahaf.com/ar/audio-book-lesson/(\d+)/"') | ForEach-Object {[int]$_.Groups[1].Value} | Select-Object -Unique
$numbers | Sort-Object {if($_ -in 1090..1140){0}else{1}} -Stable | ForEach-Object -Parallel {
    $id=$_
    $file=".cache/hisn/$id.html"
    if(!(Test-Path $file)){
        Start-Sleep -Milliseconds 1000
        try{Invoke-WebRequest "https://binwahaf.com/ar/audio-book-lesson/$id/" -TimeoutSec 25 -OutFile $file -ErrorAction Stop}
        catch{Write-Output "$id $($_.Exception.Message)"}
    }
} -ThrottleLimit 2
uv run --offline --with beautifulsoup4 python data-tools/hisn.py --local
