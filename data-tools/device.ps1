param([switch]$Install,[switch]$Launch,[string]$Shot,[string]$Tap,[switch]$Back)
$ErrorActionPreference="Stop"
Set-Location (Split-Path $PSScriptRoot -Parent)
$adb="$HOME/AppData/Local/Android/Sdk/platform-tools/adb.exe"
$service=(& $adb mdns services | Select-String 'R5CXC3HHGQH.*_adb-tls-connect' | Select-Object -First 1)
if(!$service){throw "S25 indisponible sur mDNS"}
$target=(& $adb devices | Select-String 'R5CXC3HHGQH.*device$' | Select-Object -First 1)
if(!$target){throw "S25 déconnecté"}
$serial=($target.ToString() -split '\s+')[0]
function Invoke-SalatDevice {
    & $adb -s $serial @args
    if($LASTEXITCODE){ throw "Commande ADB interrompue" }
}
function Assert-SalatWindow([bool]$AllowHome=$false) {
    $focus=Invoke-SalatDevice shell dumpsys window | Select-String 'mCurrentFocus=' | Select-Object -First 1
    $policy=Invoke-SalatDevice shell dumpsys window policy
    $power=Invoke-SalatDevice shell dumpsys power
    if(!($policy -match '^\s*showing=false') -or !($policy -match '^\s*inputRestricted=false') -or !($power -match 'mWakefulness=Awake')){
        throw 'Écran verrouillé ou éteint'
    }
    if($focus -match ' u0 com.tsouli.salat/'){return}
    if($AllowHome -and $focus -match ' u0 com.sec.android.app.launcher/'){
        $last=$power | Select-String 'lastUserActivityTime=.*\((\d+) ms ago\)' | Select-Object -First 1
        if($last -and [long]$last.Matches[0].Groups[1].Value -gt 8000){return}
        throw 'Activité récente sur le lanceur'
    }
    throw 'Autre application au premier plan'
}
if($Install){
    Assert-SalatWindow $true
    Invoke-SalatDevice install -r app/build/outputs/apk/debug/app-debug.apk
    Start-Sleep -Seconds 9
}
if($Launch){
    Assert-SalatWindow $true
    Invoke-SalatDevice shell am start -W -n com.tsouli.salat/.MainActivity
    Start-Sleep -Seconds 3
}
if($Tap){
    Assert-SalatWindow
    $tree=Invoke-SalatDevice exec-out uiautomator dump /dev/tty
    $doc=[xml](($tree -join '') -replace '</hierarchy>.*','</hierarchy>')
    $node=$doc.SelectNodes('//node') | Where-Object { $_.package -eq 'com.tsouli.salat' -and ($_.text -ceq $Tap -or $_.'content-desc' -ceq $Tap) } | Select-Object -Last 1
    if(!$node -or $node.bounds -notmatch '\[(\d+),(\d+)\]\[(\d+),(\d+)\]'){throw 'Libellé absent'}
    $x=([int]$Matches[1]+[int]$Matches[3]) -shr 1
    $y=([int]$Matches[2]+[int]$Matches[4]) -shr 1
    Assert-SalatWindow
    Invoke-SalatDevice shell input tap $x $y
    Start-Sleep -Milliseconds 800
}
if($Back){Assert-SalatWindow; Invoke-SalatDevice shell input keyevent BACK; Start-Sleep -Milliseconds 700}
if($Shot){
    if($Shot -notmatch '^[a-z0-9_-]+$'){throw 'Nom de capture invalide'}
    Assert-SalatWindow
    New-Item -ItemType Directory -Force reports/private | Out-Null
    & $adb -s $serial exec-out screencap -p > "reports/private/$Shot.png"
    Assert-SalatWindow
    Write-Output "Capture Salat $Shot"
}

