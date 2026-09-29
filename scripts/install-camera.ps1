param([Parameter(Mandatory=$true)][string]$Components,[switch]$Uninstall)
$ErrorActionPreference='Stop'
$identity=[Security.Principal.WindowsIdentity]::GetCurrent()
if(-not ([Security.Principal.WindowsPrincipal]$identity).IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator)){throw '安装摄像头组件需要以管理员身份运行本脚本。'}
$destination=Join-Path $env:ProgramFiles 'LinkOS\Camera'
if($Uninstall){
    $dll=Join-Path $destination 'LinkOSCameraSource.dll'
    if(Test-Path -LiteralPath $dll){& "$env:SystemRoot\System32\regsvr32.exe" /s /u $dll;if($LASTEXITCODE -ne 0){throw '摄像头组件注销失败'};Remove-Item -LiteralPath $dll}
    Write-Output 'LinkOS 摄像头组件已注销。';exit
}
$source=(Resolve-Path -LiteralPath (Join-Path $Components 'LinkOSCameraSource.dll')).Path
New-Item -ItemType Directory -Path $destination -Force | Out-Null
Copy-Item -LiteralPath $source -Destination (Join-Path $destination 'LinkOSCameraSource.dll') -Force
& "$env:SystemRoot\System32\regsvr32.exe" /s (Join-Path $destination 'LinkOSCameraSource.dll')
if($LASTEXITCODE -ne 0){throw '摄像头组件注册失败'}
Write-Output 'LinkOS 摄像头组件已安装。外设会随 LinkOS 会话启停。'
