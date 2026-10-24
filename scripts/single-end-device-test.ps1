param([Parameter(Mandatory)][int]$Ticket,[Parameter(Mandatory)][string]$Owner,[Parameter(Mandatory)][string]$HostTestBinary,[Parameter(Mandatory)][string]$OutputDirectory,[string]$Serial='emulator-5580')
$ErrorActionPreference='Stop'
$repo=Split-Path $PSScriptRoot -Parent
$status=(& py -3 -B "$repo/.agents/skills/linkos-test-queue/scripts/reserve.py" --project $repo status | ConvertFrom-Json)
$active=@($status.tickets | Where-Object {$_.ticket -eq $Ticket -and $_.owner -eq $Owner -and $_.state -eq 'active' -and $_.ready -eq $true -and [IO.Path]::GetFullPath($_.worktree) -eq [IO.Path]::GetFullPath($repo)})
if($active.Count -ne 1){throw 'Current worktree active FIFO ticket required'}
if($Serial -notmatch '^emulator-558[02]$'){throw 'Explicit dedicated API36 emulator required'}
$adb=Join-Path $env:LOCALAPPDATA 'Android/Sdk/platform-tools/adb.exe'
$output=[IO.Path]::GetFullPath($OutputDirectory)
New-Item -ItemType Directory -Path $output -Force | Out-Null
New-Item -ItemType Directory -Path "$output/received" -Force | Out-Null
$env:LINKOS_BRIDGE_OUTPUT=$output
$env:LINKOS_BRIDGE_PORT='0'
$process=$null
try {
    $process=Start-Process -FilePath $HostTestBinary -ArgumentList @('android_single_end_host','--ignored','--nocapture','--test-threads=1') -WorkingDirectory $repo -RedirectStandardOutput "$output/host.stdout.log" -RedirectStandardError "$output/host.stderr.log" -PassThru -WindowStyle Hidden
    $until=(Get-Date).AddSeconds(30)
    while(!(Test-Path -LiteralPath "$output/qr.json")) {if($process.HasExited -or (Get-Date) -gt $until){throw 'Host QR not ready'};Start-Sleep -Milliseconds 100}
    & $adb -s $Serial push "$output/qr.json" /data/local/tmp/linkos-single-end-qr.json
    if($LASTEXITCODE -ne 0){throw 'QR push failed'}
    & $adb -s $Serial shell 'run-as dev.linkos.app sh -c "cat /data/local/tmp/linkos-single-end-qr.json > files/single-end-qr.json"'
    if($LASTEXITCODE -ne 0){throw 'QR private copy failed'}
    & $adb -s $Serial shell am instrument -w -r -e class dev.linkos.app.peripherals.SingleEndDeviceTest dev.linkos.app.test/androidx.test.runner.AndroidJUnitRunner | Tee-Object -FilePath "$output/instrumentation.log"
    if($LASTEXITCODE -ne 0 -or !(Select-String -LiteralPath "$output/instrumentation.log" -Pattern 'OK \(1 test\)')){throw 'Single end instrumentation failed'}
    Set-Content -LiteralPath "$output/done" -Value 'done'
    if(!$process.WaitForExit(15000)){throw 'Host did not finish'}
    if($process.ExitCode -ne 0 -or !(Test-Path -LiteralPath "$output/result.json")){throw 'Host checks failed'}
    Get-Content -LiteralPath "$output/result.json"
} finally {
    if($process -and !$process.HasExited){Stop-Process -Id $process.Id;$process.WaitForExit()}
    & $adb -s $Serial shell rm -f /data/local/tmp/linkos-single-end-qr.json
    & $adb -s $Serial shell run-as dev.linkos.app rm -f files/single-end-qr.json
    Remove-Item Env:LINKOS_BRIDGE_OUTPUT,Env:LINKOS_BRIDGE_PORT -ErrorAction SilentlyContinue
}
