param([Parameter(Mandatory=$true)][string]$Serial,[Parameter(Mandatory=$true)][string]$HostTestBinary)
$ErrorActionPreference='Stop'
$repo=Split-Path $PSScriptRoot -Parent
$adb=Join-Path $env:LOCALAPPDATA 'Android/Sdk/platform-tools/adb.exe'
$out=Join-Path $repo '.builds/shared-headphones-20261013/transport'
New-Item -ItemType Directory -Force -Path $out | Out-Null
$previousOutput=$env:LINKOS_BRIDGE_OUTPUT;$previousPort=$env:LINKOS_BRIDGE_PORT
$env:LINKOS_BRIDGE_OUTPUT=$out;$env:LINKOS_BRIDGE_PORT='0'
foreach($name in @('qr.json','done','host-passed.json')){ $path=Join-Path $out $name;if(Test-Path -LiteralPath $path){Remove-Item -LiteralPath $path} }
$hostProcess=$null;$reversePort=$null;$reverseAdded=$false
try {
    & $adb -s $Serial get-state;if($LASTEXITCODE -ne 0){throw 'ADB target unavailable'}
    $hostProcess=Start-Process -FilePath $HostTestBinary -ArgumentList 'android_audio_bridge_host --ignored --nocapture' -WindowStyle Hidden -PassThru -RedirectStandardOutput "$out/host.log" -RedirectStandardError "$out/host-error.log"
    $deadline=[DateTime]::UtcNow.AddSeconds(20)
    while(-not(Test-Path "$out/qr.json")){if($hostProcess.HasExited -or [DateTime]::UtcNow -gt $deadline){throw 'Audio host failed to start'};Start-Sleep -Milliseconds 100}
    $qr=Get-Content -Raw -LiteralPath "$out/qr.json" | ConvertFrom-Json
    $reversePort=([Uri]$qr.endpoint).Port
    & $adb -s $Serial reverse --no-rebind "tcp:$reversePort" "tcp:$reversePort";if($LASTEXITCODE -ne 0){throw 'Reverse mapping failed'};$reverseAdded=$true
    & $adb -s $Serial push "$out/qr.json" /data/local/tmp/linkos-audio-qr.json
    & $adb -s $Serial shell run-as dev.linkos.app cp /data/local/tmp/linkos-audio-qr.json files/audio-qr.json
    & $adb -s $Serial shell rm /data/local/tmp/linkos-audio-qr.json
    $result=& $adb -s $Serial shell am instrument -w -r -e class dev.linkos.app.audio.AudioTransportDeviceTest dev.linkos.app.test/androidx.test.runner.AndroidJUnitRunner
    $result | Set-Content -Encoding UTF8 "$out/instrumentation.txt";$result | Write-Output
    if($LASTEXITCODE -ne 0 -or ($result -join "`n") -notmatch 'OK \(1 test\)'){throw 'Android audio transport failed'}
    $deadline=[DateTime]::UtcNow.AddSeconds(5)
    while(-not(Test-Path "$out/host-passed.json")){if($hostProcess.HasExited -or [DateTime]::UtcNow -gt $deadline){throw 'Audio host did not confirm both resources released'};Start-Sleep -Milliseconds 100}
} finally {
    Set-Content -LiteralPath "$out/done" -Value 'done'
    if($reverseAdded){& $adb -s $Serial reverse --remove "tcp:$reversePort"}
    if($hostProcess){if(-not $hostProcess.WaitForExit(10000)){Stop-Process -Id $hostProcess.Id;$hostProcess.WaitForExit()}}
    $env:LINKOS_BRIDGE_OUTPUT=$previousOutput;$env:LINKOS_BRIDGE_PORT=$previousPort
    & $adb -s $Serial shell run-as dev.linkos.app rm -f files/audio-qr.json
    if(Test-Path -LiteralPath "$out/qr.json"){Remove-Item -LiteralPath "$out/qr.json"}
}
