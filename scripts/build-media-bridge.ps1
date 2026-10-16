param([string]$OutputDirectory)
$ErrorActionPreference='Stop'
$repo=Split-Path $PSScriptRoot -Parent
if(-not $OutputDirectory){$OutputDirectory=Join-Path $repo 'artifacts\phone-peripherals\native'}
$output=[IO.Path]::GetFullPath($OutputDirectory)
New-Item -ItemType Directory -Path $output -Force | Out-Null
$version='1.0.250325.1'
$package=Join-Path $repo ".tools\wil.$version.nupkg"
$wil=Join-Path $repo ".tools\wil.$version"
if(-not (Test-Path -LiteralPath $package)){
    New-Item -ItemType Directory -Path (Split-Path $package) -Force | Out-Null
    Invoke-WebRequest -UseBasicParsing -Uri "https://api.nuget.org/v3-flatcontainer/microsoft.windows.implementationlibrary/$version/microsoft.windows.implementationlibrary.$version.nupkg" -OutFile $package
}
$stream=[IO.File]::OpenRead($package)
try{$hash=[BitConverter]::ToString([Security.Cryptography.SHA256]::Create().ComputeHash($stream)).Replace('-','').ToLowerInvariant()}finally{$stream.Dispose()}
if($hash -ne 'b3e3ac9077c4f5f96bd8f90785bcae47bac6ba9688d896cd04422c8972ec5b2b'){throw 'WIL dependency SHA256 mismatch'}
if(-not (Test-Path -LiteralPath (Join-Path $wil 'include\wil\cppwinrt.h'))){Add-Type -AssemblyName System.IO.Compression.FileSystem;[IO.Compression.ZipFile]::ExtractToDirectory($package,$wil)}
$vswhere=Join-Path ${env:ProgramFiles(x86)} 'Microsoft Visual Studio\Installer\vswhere.exe'
$vs=& $vswhere -latest -products '*' -requires Microsoft.VisualStudio.Component.VC.Tools.x86.x64 -property installationPath
if(-not $vs){throw '需要 Visual Studio C++ Build Tools 和 Windows 11 SDK'}
$source=Join-Path $repo 'windows\native-camera\source'
$commandFile=Join-Path $output 'compile.cmd'
$lines=@(
    '@echo off',
    ('call "'+(Join-Path $vs 'Common7\Tools\VsDevCmd.bat')+'" -arch=x64 -host_arch=x64 >nul'),
    ('cd /d "'+$output+'"'),
    ('cl /nologo /std:c++20 /EHsc /MD /O2 /DWIN32 /D_WINDOWS /D_UNICODE /DUNICODE /I"'+(Join-Path $wil 'include')+'" /I"%WindowsSdkDir%Include\%WindowsSDKVersion%cppwinrt" /I"'+$source+'" /LD "'+$source+'\*.cpp" /link /DEF:"'+$source+'\VirtualCameraMediaSource.def" /OUT:LinkOSCameraSource.dll mf.lib mfplat.lib mfuuid.lib mfreadwrite.lib mfsensorgroup.lib windowsapp.lib ole32.lib oleaut32.lib advapi32.lib shlwapi.lib windowscodecs.lib'),
    'if errorlevel 1 exit /b 1',
    ('cl /nologo /std:c++20 /EHsc /MD /O2 /DUNICODE /D_UNICODE "'+(Join-Path $repo 'windows\native-camera\bridge.cpp')+'" /Fe:linkos-media-bridge.exe /link mfplat.lib mfuuid.lib mfsensorgroup.lib ole32.lib winmm.lib propsys.lib uuid.lib'),
    'if errorlevel 1 exit /b 1',
    ('cl /nologo /std:c++20 /EHsc /MD /O2 /DUNICODE /D_UNICODE /I"'+(Join-Path $wil 'include')+'" /I"%WindowsSdkDir%Include\%WindowsSDKVersion%cppwinrt" /I"'+$source+'" "'+(Join-Path $repo 'windows\native-camera\verify.cpp')+'" SimpleFrameGenerator.obj /Fe:linkos-media-verify.exe /link mf.lib mfplat.lib mfuuid.lib mfsensorgroup.lib windowsapp.lib ole32.lib shlwapi.lib windowscodecs.lib'),
    'if errorlevel 1 exit /b 1'
)
[IO.File]::WriteAllLines($commandFile,$lines,[Text.Encoding]::Default)
& $env:ComSpec /d /c $commandFile
if($LASTEXITCODE -ne 0){throw '原生外设组件构建失败'}
Write-Output "外设组件输出：$output"
