param([switch]$SkipBuild, [Parameter(Mandatory=$true)][ValidateSet('emulator-5580','emulator-5582')][string]$Serial)
$ErrorActionPreference = 'Stop'
$repo = Split-Path $PSScriptRoot -Parent
$adb = Join-Path $env:LOCALAPPDATA 'Android/Sdk/platform-tools/adb.exe'
$out = Join-Path $repo "artifacts/pairing-key-device/$Serial"
$previousOutput=$env:LINKOS_BRIDGE_OUTPUT
$env:LINKOS_BRIDGE_OUTPUT=$out
$reverseAdded=$false
$hostProcess=$null
function Check-Exit { if ($LASTEXITCODE -ne 0) { throw "Command failed: $LASTEXITCODE" } }
try {
    & $adb -s $Serial get-state; Check-Exit
    if (-not $SkipBuild) { & "$PSScriptRoot/dev.ps1" android-test-build; Check-Exit }
    New-Item -ItemType Directory -Force -Path $out | Out-Null
    foreach ($name in @('key.json','done')) { $path=Join-Path $out $name; if(Test-Path -LiteralPath $path){Remove-Item -LiteralPath $path} }
    & $adb -s $Serial install -r "$repo/android/app/build/outputs/apk/debug/app-debug.apk"; Check-Exit
    & $adb -s $Serial install -r -t "$repo/android/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk"; Check-Exit
    $helperArgs = '-NoProfile -ExecutionPolicy Bypass -File "' + $PSScriptRoot + '\dev.ps1" key-host'
    $hostProcess=Start-Process powershell -ArgumentList $helperArgs -WorkingDirectory $repo -WindowStyle Hidden -PassThru -RedirectStandardOutput "$out/host.log" -RedirectStandardError "$out/host-error.log"
    $deadline=[DateTime]::UtcNow.AddSeconds(90)
    while(-not (Test-Path "$out/key.json")) {
        if($hostProcess.HasExited -or [DateTime]::UtcNow -gt $deadline){throw 'Key host not ready; inspect host logs'}
        Start-Sleep -Milliseconds 200
    }
    $info=Get-Content -Raw -LiteralPath "$out/key.json" | ConvertFrom-Json
    $reversePort=([Uri]$info.endpoint).Port
    & $adb -s $Serial reverse --no-rebind "tcp:$reversePort" "tcp:$reversePort"; Check-Exit
    $reverseAdded=$true
    & $adb -s $Serial push "$out/key.json" /data/local/tmp/linkos-bridge-key.json; Check-Exit
    & $adb -s $Serial shell run-as dev.linkos.app mkdir -p files; Check-Exit
    & $adb -s $Serial shell run-as dev.linkos.app cp /data/local/tmp/linkos-bridge-key.json files/bridge-key.json; Check-Exit
    & $adb -s $Serial shell rm /data/local/tmp/linkos-bridge-key.json; Check-Exit
    $result=& $adb -s $Serial shell am instrument -w -r -e class dev.linkos.app.pairing.PairingKeyDeviceTest dev.linkos.app.test/androidx.test.runner.AndroidJUnitRunner
    $result | Set-Content -Encoding UTF8 "$out/instrumentation.txt"
    $result | Write-Output
    if($LASTEXITCODE -ne 0 -or ($result -join "`n") -notmatch 'OK \(1 test\)'){throw 'Five-digit binding integration failed'}
} finally {
    New-Item -ItemType Directory -Force -Path $out | Out-Null
    New-Item -ItemType File -Force -Path "$out/done" | Out-Null
    if($reverseAdded){ & $adb -s $Serial reverse --remove "tcp:$reversePort" }
    & $adb -s $Serial shell rm -f /data/local/tmp/linkos-bridge-key.json
    & $adb -s $Serial shell run-as dev.linkos.app rm -f files/bridge-key.json
    $keyPath=Join-Path $out 'key.json'
    if(Test-Path -LiteralPath $keyPath){Remove-Item -LiteralPath $keyPath}
    $env:LINKOS_BRIDGE_OUTPUT=$previousOutput
    if($hostProcess -and -not $hostProcess.WaitForExit(20000)){throw "Key host still running (PID $($hostProcess.Id)); retain active ticket until cleanup"}
}
