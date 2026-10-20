param([Parameter(Mandatory=$true)][string]$OutputDirectory)
$ErrorActionPreference='Stop'
$repo=Split-Path $PSScriptRoot -Parent
$source=Join-Path $repo 'integrations/document-photo'
$output=[IO.Path]::GetFullPath($OutputDirectory)
if(Test-Path -LiteralPath $output){throw 'Use a new task-specific output directory'}
$compiler=Join-Path $env:WINDIR 'Microsoft.NET/Framework64/v4.0.30319/csc.exe'
if(-not(Test-Path -LiteralPath $compiler)){throw '.NET Framework C# compiler is unavailable'}
New-Item -ItemType Directory -Path $output | Out-Null
$refs=@('/nologo','/target:library','/platform:anycpu','/langversion:5','/r:System.Web.Extensions.dll','/r:System.Security.dll','/r:System.Windows.Forms.dll','/r:System.Drawing.dll','/r:Microsoft.CSharp.dll')
rtk proxy $compiler @refs ('/out:'+(Join-Path $output 'LinkOS.DocumentPhoto.Common.dll')) (Join-Path $source 'bridge/PhotoSession.cs') (Join-Path $source 'bridge/PhonePicker.cs') (Join-Path $source 'bridge/BrowserTarget.cs')
if($LASTEXITCODE -ne 0){throw 'Document photo bridge build failed'}
$common='/r:'+(Join-Path $output 'LinkOS.DocumentPhoto.Common.dll')
rtk proxy $compiler @refs $common ('/out:'+(Join-Path $output 'LinkOS.DocumentPhoto.Office.dll')) ('/resource:'+(Join-Path $source 'office/ribbon.xml')+',LinkOS.DocumentPhoto.ribbon.xml') (Join-Path $source 'office/OfficeAddin.cs')
if($LASTEXITCODE -ne 0){throw 'Office photo add-in build failed'}
rtk proxy $compiler /nologo /target:exe /platform:anycpu /langversion:5 /r:System.Web.Extensions.dll $common ('/out:'+(Join-Path $output 'LinkOS.DocumentPhoto.Host.exe')) (Join-Path $source 'bridge/NativeHost.cs')
if($LASTEXITCODE -ne 0){throw 'Browser native photo host build failed'}
Copy-Item -LiteralPath (Join-Path $source 'browser') -Destination (Join-Path $output 'browser') -Recurse
Copy-Item -LiteralPath (Join-Path $PSScriptRoot 'install-document-photo.ps1') -Destination $output
Add-Type -AssemblyName System.IO.Compression.FileSystem
$writerDirectory=Join-Path $output 'writer-package'
Copy-Item -LiteralPath (Join-Path $source 'writer') -Destination $writerDirectory -Recurse
Copy-Item -LiteralPath (Join-Path $output 'LinkOS.DocumentPhoto.Host.exe'),(Join-Path $output 'LinkOS.DocumentPhoto.Common.dll') -Destination $writerDirectory
[IO.Compression.ZipFile]::CreateFromDirectory($writerDirectory,(Join-Path $output 'LinkOS-PhonePhoto.oxt'))
Write-Output "Document photo integration built: $output"
