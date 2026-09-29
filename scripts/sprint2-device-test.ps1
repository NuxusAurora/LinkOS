param([switch]$SkipBuild, [Parameter(Mandatory=$true)][string]$Serial, [ValidateRange(0,65535)][int]$HostPort=0)
$ErrorActionPreference = 'Stop'
$repo = Split-Path $PSScriptRoot -Parent
$adb = Join-Path $env:LOCALAPPDATA 'Android/Sdk/platform-tools/adb.exe'
$out = Join-Path $repo 'artifacts/sprint2-device'
# Per-process environment inherited only by this bridge host. Device operations always name a serial.
$out = Join-Path $out ($Serial -replace '[^a-zA-Z0-9.-]', '_')
$previousOutput=$env:LINKOS_BRIDGE_OUTPUT
$previousPort=$env:LINKOS_BRIDGE_PORT
$env:LINKOS_BRIDGE_OUTPUT=$out
$env:LINKOS_BRIDGE_PORT=[string]$HostPort
$reversePort=$null
function Check-Exit { if ($LASTEXITCODE -ne 0) { throw "Command failed: $LASTEXITCODE" } }
& $adb -s $Serial get-state; Check-Exit
if (-not $SkipBuild) { & "$PSScriptRoot/dev.ps1" android-test-build; Check-Exit }
New-Item -ItemType Directory -Force -Path $out | Out-Null
# Only named, generated bridge artifacts; never delete the user's identity or trust store.
foreach ($name in @('qr.json','done')) { $path = Join-Path $out $name; if (Test-Path -LiteralPath $path) { Remove-Item -LiteralPath $path } }
& $adb -s $Serial install -r "$repo/android/app/build/outputs/apk/debug/app-debug.apk"; Check-Exit
& $adb -s $Serial install -r "$repo/android/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk"; Check-Exit

$helperArgs = '-NoProfile -ExecutionPolicy Bypass -File "' + $PSScriptRoot + '\dev.ps1" device-host'
$reverseAdded=$false
$hostProcess = Start-Process powershell -ArgumentList $helperArgs -WorkingDirectory $repo -WindowStyle Hidden -PassThru -RedirectStandardOutput "$out/host.log" -RedirectStandardError "$out/host-error.log"
try {
    $deadline = [DateTime]::UtcNow.AddSeconds(90)
    while (-not (Test-Path "$out/qr.json")) {
        if ($hostProcess.HasExited -or [DateTime]::UtcNow -gt $deadline) { throw 'Bridge host did not become ready; inspect artifacts/sprint2-device/host-error.log' }
        Start-Sleep -Milliseconds 200
    }
    $qr=Get-Content -Raw -LiteralPath "$out/qr.json" | ConvertFrom-Json
    $reversePort=([Uri]$qr.endpoint).Port
    & $adb -s $Serial reverse --no-rebind "tcp:$reversePort" "tcp:$reversePort"; Check-Exit
    $reverseAdded=$true
    & $adb -s $Serial push "$out/qr.json" /data/local/tmp/linkos-bridge-qr.json; Check-Exit
    & $adb -s $Serial shell run-as dev.linkos.app mkdir -p files; Check-Exit
    & $adb -s $Serial shell run-as dev.linkos.app cp /data/local/tmp/linkos-bridge-qr.json files/bridge-qr.json; Check-Exit
    & $adb -s $Serial shell rm /data/local/tmp/linkos-bridge-qr.json; Check-Exit
    $result = & $adb -s $Serial shell am instrument -w -r -e class dev.linkos.app.pairing.PairingDeviceTest dev.linkos.app.test/androidx.test.runner.AndroidJUnitRunner
    $result | Set-Content -Encoding UTF8 "$out/instrumentation.txt"
    $result | Write-Output
    if ($LASTEXITCODE -ne 0 -or ($result -join "`n") -notmatch 'OK \(1 test\)') { throw 'Device integration test failed; inspect instrumentation.txt' }
} finally {
    Set-Content -LiteralPath "$out/done" -Value 'done'
    if($reverseAdded) { & $adb -s $Serial reverse --remove "tcp:$reversePort" }
    $hostProcess.WaitForExit(10000) | Out-Null
    $env:LINKOS_BRIDGE_OUTPUT=$previousOutput; $env:LINKOS_BRIDGE_PORT=$previousPort
    if (Test-Path -LiteralPath "$out/qr.json") { Remove-Item -LiteralPath "$out/qr.json" }
}
