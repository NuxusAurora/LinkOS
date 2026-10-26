param(
 [Parameter(Mandatory=$true)][string]$ApkPath,
 [Parameter(Mandatory=$true)][string]$ReferenceApkPath,
 [Parameter(Mandatory=$true)][string]$ExePath,
 [Parameter(Mandatory=$true)][string]$OutputDirectory,
 [string]$SigningKeyPath=(Join-Path $env:USERPROFILE '.codex/secrets/linkos-updates/signing.key')
)
$ErrorActionPreference='Stop'
$repo=Split-Path $PSScriptRoot -Parent
$output=[IO.Path]::GetFullPath($OutputDirectory)
if(Test-Path -LiteralPath $output){throw 'Use a new component output directory'}
$sdk=if($env:ANDROID_HOME){$env:ANDROID_HOME}else{Join-Path $env:LOCALAPPDATA 'Android/Sdk'}
$tools=Get-ChildItem -LiteralPath (Join-Path $sdk 'build-tools') -Directory | Sort-Object Name -Descending | Select-Object -First 1
function ToolText([string]$tool,[string[]]$toolArgs){$ErrorActionPreference='Continue';$text=& $tool @toolArgs 2>&1;if($LASTEXITCODE -ne 0){throw 'Component validation failed'};($text|ForEach-Object{$_.ToString()}) -join "`n"}
function HashFile([string]$path){$sha=[Security.Cryptography.SHA256]::Create();$stream=[IO.File]::OpenRead($path);try{[BitConverter]::ToString($sha.ComputeHash($stream)).Replace('-','').ToLowerInvariant()}finally{$stream.Dispose();$sha.Dispose()}}
function CertHash([string]$apk){$text=ToolText (Join-Path $tools.FullName 'apksigner.bat') @('verify','--print-certs',$apk);if($text -notmatch 'Signer #1 certificate SHA-256 digest: ([0-9a-fA-F]{64})'){throw 'APK signer missing'};$Matches[1].ToLowerInvariant()}
$info=ToolText (Join-Path $tools.FullName 'aapt.exe') @('dump','badging',$ApkPath)
if($info -notmatch "package: name='dev.linkos.gamepad' versionCode='([0-9]+)' versionName='([0-9.]+)'"){throw 'Unexpected companion APK'}
$code=[long]$Matches[1];$phoneVersion=$Matches[2]
$reference=ToolText (Join-Path $tools.FullName 'aapt.exe') @('dump','badging',$ReferenceApkPath)
if($reference -notmatch "package: name='dev.linkos.app'" -or (CertHash $ApkPath) -ne (CertHash $ReferenceApkPath)){throw 'Companion must match the main APK signer'}
$cargo=Get-Content -LiteralPath (Join-Path $repo 'modules/gamepad/Cargo.toml') -Raw
if($cargo -notmatch 'version="([0-9.]+)"'){throw 'Component version missing'};$version=$Matches[1]
$base='https://nuxusaurora.cn/updates/linkos/modules/gamepad/'
function Manifest([string]$platform,[string]$path,[string]$folder,[string]$file,[string]$v,[string]$segment){
 $destination=Join-Path $output "$folder/$segment"
 New-Item -ItemType Directory -Path $destination -Force | Out-Null
 Copy-Item -LiteralPath $path -Destination (Join-Path $destination $file)
 $o=[ordered]@{v=1;module='gamepad';platform=$platform;version=$v;url="$base$folder/$segment/$file";size=(Get-Item -LiteralPath $path).Length;sha256=(HashFile $path)}
 if($platform -eq 'android'){$o.code=$code}
 if($o.size -le 0 -or $o.size -gt 32MB){throw 'Component exceeds delivery budget'}
 $manifest=Join-Path $output "$folder/latest.json"
 [IO.File]::WriteAllText($manifest,($o|ConvertTo-Json),[Text.UTF8Encoding]::new($false))
 return $manifest
}
$null=Manifest 'android' $ApkPath 'android' 'LinkOS-Gamepad.apk' $phoneVersion "$code"
$manifest=Manifest 'windows-x86_64' $ExePath 'windows-x86_64' 'linkos-gamepad.exe' $version $version
& node (Join-Path $repo 'windows/node_modules/@tauri-apps/cli/tauri.js') signer sign --private-key-path $SigningKeyPath $manifest
if($LASTEXITCODE -ne 0){throw 'Component manifest signing failed'}
# Tauri signatures are base64-wrapped Minisign text; store the raw text our manager verifies.
$sig=[IO.File]::ReadAllText($manifest+'.sig').Trim()
if(-not $sig.StartsWith('untrusted comment:')){[IO.File]::WriteAllBytes($manifest+'.sig',[Convert]::FromBase64String($sig))}
Write-Output "Prepared independent component payloads: $output. No upload, driver installation or main-app bundling performed."
