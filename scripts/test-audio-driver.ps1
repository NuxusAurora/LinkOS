param(
    [Parameter(Mandatory=$true)][string]$OutputDirectory,
    [string]$MakeNsis=(Join-Path $env:LOCALAPPDATA 'tauri/NSIS/makensis.exe')
)
$ErrorActionPreference='Stop'
$output=[IO.Path]::GetFullPath($OutputDirectory)
if(Test-Path -LiteralPath $output){throw 'Test output must be a new directory'}
New-Item -ItemType Directory -Path $output | Out-Null
$probe=Join-Path $PSScriptRoot 'check-audio-driver.ps1'
. $probe
$cases=@(
    @{Name='empty'; Devices=@(); Expected=$false},
    @{Name='physical audio'; Devices=@(@{Name='Realtek Audio';Manufacturer='Realtek'}); Expected=$false},
    @{Name='base cable'; Devices=@(@{Name='VB-Audio Virtual Cable';Manufacturer='VB-Audio Software'}); Expected=$true},
    @{Name='additional cable'; Devices=@(@{Name='VB-Audio Virtual Cable A';Manufacturer='VB-Audio Software'}); Expected=$true},
    @{Name='voicemeeter'; Devices=@(@{Name='VB-Audio Voicemeeter VAIO';Manufacturer='VB-Audio Software'}); Expected=$true},
    @{Name='renamed endpoint'; Devices=@(@{Name='CABLE Input';Manufacturer='Realtek'}); Expected=$false},
    @{Name='wrong manufacturer'; Devices=@(@{Name='VB-Audio Virtual Cable';Manufacturer='Other'}); Expected=$false},
    @{Name='installed disabled'; Devices=@(@{Name='VB-Audio Virtual Cable';Manufacturer='VB-Audio Software';ConfigManagerErrorCode=22}); Expected=$true}
)
foreach($case in $cases){
    if((Test-LinkOSVirtualAudioDriver -Devices $case.Devices) -ne $case.Expected){throw ('Classifier failed: '+$case.Name)}
}
$ps=Join-Path $env:SystemRoot 'System32/WindowsPowerShell/v1.0/powershell.exe'
$quotedProbe="'"+$probe.Replace("'","''")+"'"
foreach($scenario in @(
    @{Command='function Get-CimInstance { return @() }; & '+$quotedProbe; Exit=10},
    @{Command='function Get-CimInstance { throw "query unavailable" }; & '+$quotedProbe; Exit=20}
)){
    # -Command normalizes an unsuccessful nested script to process exit 1
    # unless its exact code is explicitly forwarded; production uses -File.
    & $ps -NoProfile -NonInteractive -ExecutionPolicy Bypass -Command ($scenario.Command+'; exit $LASTEXITCODE')
    if($LASTEXITCODE -ne $scenario.Exit){throw ('Probe exit mismatch: '+$LASTEXITCODE)}
}
# Compile the actual prompt macro in a sandbox harness. It never invokes the
# cache/uninstall macros, writes application data, or installs an audio driver.
$hooks=Join-Path $PSScriptRoot 'installer-hooks.nsh'
$exe=Join-Path $output 'prompt-harness.exe'
$fixture=Join-Path $output 'prompt-harness.nsi'
$fixtureText=@'
Unicode true
Name "LinkOS audio prompt verification"
OutFile "@EXE@"
RequestExecutionLevel user
AutoCloseWindow true
!include "@HOOKS@"
Section
  StrCpy $INSTDIR "@OUT@"
  !insertmacro LINKOS_AUDIO_DRIVER_PROMPT
SectionEnd
'@
$fixtureText=$fixtureText.Replace('@EXE@',$exe).Replace('@HOOKS@',$hooks).Replace('@OUT@',$output)
[IO.File]::WriteAllText($fixture,$fixtureText,[Text.UTF8Encoding]::new($true))
& $MakeNsis /V2 $fixture
if($LASTEXITCODE -ne 0){throw 'NSIS prompt macro failed to compile'}
# Silent updates must not even launch the probe. A marker detects accidental
# invocation, including when a failing query would otherwise hide the prompt.
$marker=Join-Path $output 'probe-was-invoked.txt'
$stub='[IO.File]::WriteAllText('''+$marker.Replace("'","''")+''',''unexpected''); exit 20'
[IO.File]::WriteAllText((Join-Path $output 'check-audio-driver.ps1'),$stub,[Text.UTF8Encoding]::new($true))
$process=Start-Process -FilePath $exe -ArgumentList '/S' -WindowStyle Hidden -PassThru
if(-not $process.WaitForExit(15000)){$process.Kill();$process.WaitForExit();throw 'NSIS silent harness timed out'}
if($process.ExitCode -ne 0 -or (Test-Path -LiteralPath $marker)){throw 'Silent install invoked the driver probe'}
foreach($code in @(0,20)){
    # Both known installed and unknown must complete without a modal prompt.
    $stub='[IO.File]::WriteAllText('''+$marker.Replace("'","''")+''',''invoked''); exit '+$code
    [IO.File]::WriteAllText((Join-Path $output 'check-audio-driver.ps1'),$stub,[Text.UTF8Encoding]::new($true))
    $process=Start-Process -FilePath $exe -WindowStyle Hidden -PassThru
    if(-not $process.WaitForExit(15000)){$process.Kill();$process.WaitForExit();throw ('NSIS non-silent branch blocked for probe code '+$code)}
    if($process.ExitCode -ne 0 -or -not(Test-Path -LiteralPath $marker)){throw ('NSIS probe branch failed for code '+$code)}
    Remove-Item -LiteralPath $marker
}
Write-Output 'PASS: 8 classification cases, missing/query-error exit codes, actual NSIS compilation and silent/installed/unknown branch execution.'
