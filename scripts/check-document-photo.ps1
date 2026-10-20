param([Parameter(Mandatory=$true)][int]$Ticket,[Parameter(Mandatory=$true)][string]$Owner,[Parameter(Mandatory=$true)][string]$Python,[Parameter(Mandatory=$true)][string]$PackageDirectory,[Parameter(Mandatory=$true)][string]$OutputDirectory,[Parameter(Mandatory=$true)][string]$PlaywrightModule,[Parameter(Mandatory=$true)][string]$Browser)
$ErrorActionPreference='Stop'
$repo=Split-Path $PSScriptRoot -Parent
# Never infer readiness from an empty queue or launch after a waiting request.
$queueJson=rtk proxy $Python -B (Join-Path $repo '.agents/skills/linkos-test-queue/scripts/reserve.py') --project $repo status
if($LASTEXITCODE -ne 0){throw 'Unable to verify the LinkOS test queue'}
$queue=$queueJson | ConvertFrom-Json
$grant=@($queue.tickets | Where-Object {$_.ticket -eq $Ticket -and $_.owner -eq $Owner -and $_.state -eq 'active' -and [IO.Path]::GetFullPath($_.worktree) -eq [IO.Path]::GetFullPath($repo)})
if($grant.Count -ne 1){throw 'This worktree must own an active test ticket before any test/build/UI/clipboard operation'}
$package=(Resolve-Path -LiteralPath $PackageDirectory).Path
$output=[IO.Path]::GetFullPath($OutputDirectory)
if(Test-Path -LiteralPath $output){throw 'Use a new isolated test directory'}
New-Item -ItemType Directory -Path $output | Out-Null
$source=Join-Path $repo 'integrations/document-photo'
$compiler=Join-Path $env:WINDIR 'Microsoft.NET/Framework64/v4.0.30319/csc.exe'
Copy-Item -LiteralPath (Join-Path $package 'LinkOS.DocumentPhoto.Common.dll'),(Join-Path $package 'LinkOS.DocumentPhoto.Office.dll') -Destination $output
$refs=@('/nologo','/target:exe','/platform:anycpu','/langversion:5','/r:System.Web.Extensions.dll','/r:System.Security.dll','/r:System.Windows.Forms.dll','/r:System.Drawing.dll','/r:Microsoft.CSharp.dll',('/r:'+(Join-Path $output 'LinkOS.DocumentPhoto.Common.dll')),('/r:'+(Join-Path $output 'LinkOS.DocumentPhoto.Office.dll')))
rtk proxy $compiler @refs /main:BridgeTests ('/out:'+(Join-Path $output 'BridgeTests.exe')) (Join-Path $source 'tests/BridgeTests.cs') (Join-Path $source 'bridge/NativeHost.cs')
if($LASTEXITCODE -ne 0){throw 'Bridge regression build failed'}
rtk proxy (Join-Path $output 'BridgeTests.exe') $output
if($LASTEXITCODE -ne 0){throw 'Bridge regression failed'}
# Exercise registration/CLR COM activation without launching or writing any document.
try{
    & (Join-Path $PSScriptRoot 'install-document-photo.ps1') -PackageDirectory $package -Mode Install
    $addin=New-Object -ComObject LinkOS.DocumentPhoto
    $menus=[xml]$addin.GetCustomUI('Microsoft.Word.Document')
    if($menus.GetElementsByTagName('contextMenu').Count -ne 5){throw 'Registered COM menu resource is unavailable'}
    if([Runtime.InteropServices.Marshal]::IsComObject($addin)){[void][Runtime.InteropServices.Marshal]::ReleaseComObject($addin)}
    $addin=$null
    Write-Output 'PASS current-user COM activation and Ribbon resource; no real document edited'
}finally{& (Join-Path $PSScriptRoot 'install-document-photo.ps1') -PackageDirectory $package -Mode Uninstall}
rtk proxy $compiler @refs /main:NativeTestHost ('/out:'+(Join-Path $output 'NativeTestHost.exe')) (Join-Path $source 'tests/NativeTestHost.cs') (Join-Path $source 'bridge/NativeHost.cs')
if($LASTEXITCODE -ne 0){throw 'Native test adapter build failed'}
$nativeName='dev.linkos.document_photo'
$manifest=Join-Path $output 'test-native-host.json'
[IO.File]::WriteAllText($manifest,(@{name=$nativeName;description='LinkOS isolated document photo test';path=(Join-Path $output 'NativeTestHost.exe');type='stdio';allowed_origins=@('chrome-extension://nlaamhlhfpnolpmeoodlagohihmejaip/')}|ConvertTo-Json),[Text.UTF8Encoding]::new($false))
$browserRegistry=if([IO.Path]::GetFileNameWithoutExtension($Browser) -eq 'msedge'){'Microsoft\Edge'}else{'Google\Chrome'}
$keyPath='Software\'+$browserRegistry+'\NativeMessagingHosts\'+$nativeName
$registry=[Microsoft.Win32.RegistryKey]::OpenBaseKey([Microsoft.Win32.RegistryHive]::CurrentUser,[Microsoft.Win32.RegistryView]::Registry32)
$old=$registry.OpenSubKey($keyPath)
if($old){$old.Dispose();$registry.Dispose();throw 'Native host already registered; preserve the other installation and use a test profile with its own registration'}
Add-Type -AssemblyName System.Windows.Forms
Add-Type -AssemblyName System.Drawing
$original=[Windows.Forms.Clipboard]::GetDataObject();$snapshot=New-Object Windows.Forms.DataObject;$hasData=$false
if($null -ne $original){foreach($format in $original.GetFormats($false)){$value=$original.GetData($format,$false);if($null -eq $value -or [Runtime.InteropServices.Marshal]::IsComObject($value)){throw 'Cannot preserve original clipboard; no browser test started'};if($value -is [IO.MemoryStream]){$value=New-Object IO.MemoryStream(,$value.ToArray())}elseif($value -is [ICloneable]){$value=$value.Clone()};$snapshot.SetData($format,$false,$value);$hasData=$true}}
try{
    $key=$registry.CreateSubKey($keyPath);try{$key.SetValue('',$manifest)}finally{$key.Dispose()}
    $env:PLAYWRIGHT_MODULE=$PlaywrightModule;$env:LINKOS_BROWSER=$Browser;$env:LINKOS_DOCUMENT_PHOTO_PACKAGE=$package;$env:LINKOS_DOCUMENT_PHOTO_OUTPUT=$output
    rtk proxy node (Join-Path $source 'tests/browser-check.cjs')
    if($LASTEXITCODE -ne 0){throw 'Document browser integration failed'}
}finally{
    $key=$registry.OpenSubKey($keyPath);$ours=$false;if($key){try{$ours=$key.GetValue('') -eq $manifest}finally{$key.Dispose()}};if($ours){$registry.DeleteSubKeyTree($keyPath)};$registry.Dispose()
    $files=@([Windows.Forms.Clipboard]::GetFileDropList());if($files.Count -eq 1 -and [IO.Path]::GetFullPath($files[0]) -in @((Join-Path $output 'photo.jpg'),(Join-Path $output 'other.jpg'))){if($hasData){[Windows.Forms.Clipboard]::SetDataObject($snapshot,$true)}else{[Windows.Forms.Clipboard]::Clear()}}
}
Write-Output 'Document photo first-stage checks passed (test editor/API adapter; real vendors remain pending).'
