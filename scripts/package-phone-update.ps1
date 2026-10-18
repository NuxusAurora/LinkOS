param(
    [Parameter(Mandatory=$true)][string]$ApkPath,
    [Parameter(Mandatory=$true)][string]$ReferenceApkPath,
    [Parameter(Mandatory=$true)][string]$PlatformToolsPath,
    [Parameter(Mandatory=$true)][string]$BuildToolsPath,
    [Parameter(Mandatory=$true)][string]$OutputDirectory
)
$ErrorActionPreference = 'Stop'
function HashFile([string]$path) {
    $algorithm = [Security.Cryptography.SHA256]::Create(); $stream = [IO.File]::OpenRead($path)
    try { [BitConverter]::ToString($algorithm.ComputeHash($stream)).Replace('-','').ToLowerInvariant() }
    finally { $stream.Dispose(); $algorithm.Dispose() }
}
function ToolText([string]$tool,[string[]]$toolArgs) {
    $ErrorActionPreference = 'Continue'
    $result = & $tool @toolArgs 2>&1
    if ($LASTEXITCODE -ne 0) { throw "Validation tool failed: $tool" }
    ($result | ForEach-Object { $_.ToString() }) -join "`n"
}
$aapt = Join-Path $BuildToolsPath 'aapt.exe'
$signer = Join-Path $BuildToolsPath 'apksigner.bat'
$badging = ToolText $aapt @('dump','badging',$ApkPath)
$phoneBuild = Get-Content -LiteralPath (Join-Path $PSScriptRoot '../android/app/build.gradle.kts') -Raw
if ($phoneBuild -notmatch 'versionCode\s*=\s*(\d+)') { throw 'Phone version code unavailable' }; $versionCode = [long]$Matches[1]
if ($phoneBuild -notmatch 'versionName\s*=\s*"(\d+\.\d+\.\d+)"') { throw 'Phone version name unavailable' }; $versionName = $Matches[1]
if ($badging -notmatch "package: name='dev.linkos.app' versionCode='$versionCode' versionName='$([regex]::Escape($versionName))'" -or $badging -notmatch "sdkVersion:'31'") { throw 'Unexpected phone APK package/version/minSdk' }
if ((Get-Item -LiteralPath $ApkPath).Length -gt 200MB) { throw 'Phone APK exceeds release budget' }
function CertHash([string]$apk) {
    $result = ToolText $signer @('verify','--print-certs',$apk)
    if ($result -notmatch 'Signer #1 certificate SHA-256 digest: ([0-9a-fA-F]{64})') { throw 'APK signing certificate unavailable' }
    $Matches[1].ToLowerInvariant()
}
$referenceInfo = ToolText $aapt @('dump','badging',$ReferenceApkPath)
if ($referenceInfo -notmatch "package: name='dev.linkos.app'") { throw 'Reference must be a previously verified LinkOS APK' }
$certificate = CertHash $ApkPath
if ($certificate -ne (CertHash $ReferenceApkPath)) { throw 'New APK signing identity differs from the reference release' }
$output = [IO.Path]::GetFullPath($OutputDirectory)
New-Item -ItemType Directory -Path $output -Force | Out-Null
Copy-Item -LiteralPath $ApkPath -Destination (Join-Path $output 'LinkOS.apk') -Force
foreach ($name in @('adb.exe','AdbWinApi.dll','AdbWinUsbApi.dll','NOTICE.txt')) {
    Copy-Item -LiteralPath (Join-Path $PlatformToolsPath $name) -Destination (Join-Path $output $name) -Force
}
$files = [ordered]@{}
foreach ($name in @('LinkOS.apk','adb.exe','AdbWinApi.dll','AdbWinUsbApi.dll','NOTICE.txt')) {
    $path = Join-Path $output $name
    $files[$name] = @{sha256=(HashFile $path);size=(Get-Item -LiteralPath $path).Length}
}
$manifest = [ordered]@{format=1;package='dev.linkos.app';version_code=$versionCode;version_name=$versionName;min_sdk=31;certificate_sha256=$certificate;files=$files}
[IO.File]::WriteAllText((Join-Path $output 'manifest.json'),($manifest | ConvertTo-Json -Depth 5),[Text.UTF8Encoding]::new($false))
Write-Output "Verified phone update package: $output; version $versionName/code$versionCode; signing identity preserved"
