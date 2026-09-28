param([switch]$SkipBuild)
$ErrorActionPreference='Stop'
$repo=Split-Path $PSScriptRoot -Parent
$adb=Join-Path $env:LOCALAPPDATA 'Android/Sdk/platform-tools/adb.exe'
$out=Join-Path $repo 'artifacts/sprint3-device'
function Check-Exit {if($LASTEXITCODE -ne 0) {throw "Command failed: $LASTEXITCODE"}}
function Get-TransferHash([string]$Path) {
    $stream=[IO.File]::OpenRead($Path);$digest=[Security.Cryptography.SHA256]::Create()
    try {return ([BitConverter]::ToString($digest.ComputeHash($stream))).Replace('-','').ToLowerInvariant()}
    finally {$stream.Dispose();$digest.Dispose()}
}
& $adb get-state;Check-Exit
if(-not $SkipBuild) {& "$PSScriptRoot/dev.ps1" android-test-build;Check-Exit}
if(-not(Test-Path "$out/benchmark.mp4")) {Push-Location $repo;try {& node "$PSScriptRoot/make-transfer-fixture.mjs";Check-Exit}finally {Pop-Location}}
New-Item -ItemType Directory -Force -Path $out | Out-Null
foreach($name in @('qr.json','done')) {if(Test-Path -LiteralPath "$out/$name") {Remove-Item -LiteralPath "$out/$name"}}
if(Test-Path -LiteralPath "$out/Received/benchmark.mp4") {Remove-Item -LiteralPath "$out/Received/benchmark.mp4"}
& $adb install -r "$repo/android/app/build/outputs/apk/debug/app-debug.apk";Check-Exit
& $adb install -r "$repo/android/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk";Check-Exit
$hostProcess=$null
$reverseAdded=$false
try {
& $adb push "$out/benchmark.mp4" /data/local/tmp/linkos-benchmark.mp4;Check-Exit
& $adb shell run-as dev.linkos.app mkdir -p files;Check-Exit
& $adb shell run-as dev.linkos.app cp /data/local/tmp/linkos-benchmark.mp4 files/benchmark.mp4;Check-Exit
& $adb shell rm /data/local/tmp/linkos-benchmark.mp4;Check-Exit
& $adb reverse tcp:53317 tcp:53317;Check-Exit;$reverseAdded=$true
$helperArgs='-NoProfile -ExecutionPolicy Bypass -File "'+$PSScriptRoot+'\dev.ps1" transfer-host'
$hostProcess=Start-Process powershell -ArgumentList $helperArgs -WorkingDirectory $repo -WindowStyle Hidden -PassThru -RedirectStandardOutput "$out/host.log" -RedirectStandardError "$out/host-error.log"
    $deadline=[DateTime]::UtcNow.AddSeconds(90)
    while(-not(Test-Path "$out/qr.json")) {if($hostProcess.HasExited -or [DateTime]::UtcNow -gt $deadline) {throw 'File test host not ready; inspect host-error.log'};Start-Sleep -Milliseconds 200}
    & $adb push "$out/qr.json" /data/local/tmp/linkos-transfer-qr.json;Check-Exit
    & $adb shell run-as dev.linkos.app cp /data/local/tmp/linkos-transfer-qr.json files/transfer-qr.json;Check-Exit
    & $adb shell rm /data/local/tmp/linkos-transfer-qr.json;Check-Exit
    $sample=Start-Process powershell -ArgumentList ('-NoProfile -ExecutionPolicy Bypass -File "'+$PSScriptRoot+'\sample-transfer-memory.ps1" -Out "'+$out+'"') -WindowStyle Hidden -PassThru
    try {$result=& $adb shell am instrument -w -r -e class dev.linkos.app.transfer.TransferDeviceTest dev.linkos.app.test/androidx.test.runner.AndroidJUnitRunner}
    finally {Set-Content -LiteralPath "$out/done" -Value 'done';$sample.WaitForExit(5000)|Out-Null}
    $result|Set-Content -Encoding UTF8 "$out/instrumentation.txt";$result|Write-Output
    if($LASTEXITCODE -ne 0 -or ($result -join "`n") -notmatch 'OK \(1 test\)') {throw 'File device integration failed'}
    $metrics=& $adb shell run-as dev.linkos.app cat files/transfer-benchmark.json;Check-Exit
    $metrics|Set-Content -Encoding UTF8 "$out/benchmark.json";$metrics|Write-Output
    $expected=Get-TransferHash "$out/benchmark.mp4"
    if((Get-TransferHash "$out/Received/benchmark.mp4") -ne $expected) {throw 'Windows received hash mismatch'}
    Write-Output "100 MiB both directions verified; SHA-256: $expected"
} finally {
    Set-Content -LiteralPath "$out/done" -Value 'done'
    if($reverseAdded) {& $adb reverse --remove tcp:53317}
    & $adb shell rm -f /data/local/tmp/linkos-benchmark.mp4 /data/local/tmp/linkos-transfer-qr.json
    & $adb shell run-as dev.linkos.app rm -f files/benchmark.mp4 files/transfer-qr.json files/transfer-benchmark.json
    if($hostProcess) {$hostProcess.WaitForExit(10000)|Out-Null}
    if(Test-Path -LiteralPath "$out/qr.json") {Remove-Item -LiteralPath "$out/qr.json"}
}
