param(
    [Parameter(Mandatory=$true)][string]$PackageDirectory,
    [ValidateSet('Plan','Install','Uninstall')][string]$Mode='Plan'
)
$ErrorActionPreference='Stop'
$package=(Resolve-Path -LiteralPath $PackageDirectory).Path
$progId='LinkOS.DocumentPhoto'
$classId='{5A5AE05B-64B8-4C13-B9DB-E1E1AE63B210}'
$origin='chrome-extension://nlaamhlhfpnolpmeoodlagohihmejaip/'
$hostName='dev.linkos.document_photo'
$hostPath=Join-Path $package 'LinkOS.DocumentPhoto.Host.exe'
$dll=Join-Path $package 'LinkOS.DocumentPhoto.Office.dll'
$manifest=Join-Path $package 'native-host.json'
$views=@([Microsoft.Win32.RegistryView]::Registry32,[Microsoft.Win32.RegistryView]::Registry64)
$addins=@(('Software\Microsoft\Office\Word\Addins\'+$progId),('Software\Kingsoft\Office\WPS\Addins\'+$progId))
$nativeKeys=@(('Software\Google\Chrome\NativeMessagingHosts\'+$hostName),('Software\Microsoft\Edge\NativeMessagingHosts\'+$hostName))
if($Mode -eq 'Plan'){
    [ordered]@{mode='Plan';package=$package;office=$addins;browser=$nativeKeys;extension=$origin;changes='none'} | ConvertTo-Json -Depth 4
    return
}
if($Mode -eq 'Install'){
    foreach($path in @($hostPath,$dll,(Join-Path $package 'LinkOS.DocumentPhoto.Common.dll'),(Join-Path $package 'browser/manifest.json'))){if(-not(Test-Path -LiteralPath $path -PathType Leaf)){throw "Missing integration component: $path"}}
    if(@(Get-Process -Name WINWORD,wps -ErrorAction SilentlyContinue).Count){throw 'Close Word/WPS before registering the add-in; no process will be stopped'}
    $assembly=[Reflection.AssemblyName]::GetAssemblyName($dll).FullName
    $codeBase=([Uri]$dll).AbsoluteUri
    # Refuse to replace another installation. Reinstall uses its exact same absolute directory.
    foreach($view in $views){
        $root=[Microsoft.Win32.RegistryKey]::OpenBaseKey([Microsoft.Win32.RegistryHive]::CurrentUser,$view)
        try{
            $key=$root.OpenSubKey(('Software\Classes\CLSID\'+$classId+'\InprocServer32'))
            if($key){try{if($key.GetValue('CodeBase') -ne $codeBase){throw 'A different document-photo installation is registered'}}finally{$key.Dispose()}}
            foreach($name in $nativeKeys){$key=$root.OpenSubKey($name);if($key){try{if($key.GetValue('') -ne $manifest){throw 'A different native host is registered'}}finally{$key.Dispose()}}}
        }finally{$root.Dispose()}
    }
    [IO.File]::WriteAllText($manifest,([ordered]@{name=$hostName;description='LinkOS document photo bridge';path=$hostPath;type='stdio';allowed_origins=@($origin)}|ConvertTo-Json),[Text.UTF8Encoding]::new($false))
}
foreach($view in $views){
    $root=[Microsoft.Win32.RegistryKey]::OpenBaseKey([Microsoft.Win32.RegistryHive]::CurrentUser,$view)
    try{
        if($Mode -eq 'Install'){
            $values=@{}
            $values['Software\Classes\'+$progId+'\CLSID']=@{''=$classId}
            $values['Software\Classes\CLSID\'+$classId+'\ProgId']=@{''=$progId}
            $values['Software\Classes\CLSID\'+$classId+'\InprocServer32']=@{''='mscoree.dll';ThreadingModel='Both';Class='LinkOS.DocumentPhoto.OfficeAddin';Assembly=$assembly;RuntimeVersion='v4.0.30319';CodeBase=$codeBase}
            foreach($entry in $values.GetEnumerator()){$key=$root.CreateSubKey($entry.Key);try{foreach($value in $entry.Value.GetEnumerator()){$key.SetValue($value.Key,$value.Value)}}finally{$key.Dispose()}}
            foreach($name in $addins){$key=$root.CreateSubKey($name);try{$key.SetValue('FriendlyName','LinkOS 手机照片');$key.SetValue('Description','插入手机照片');$key.SetValue('LoadBehavior',3,[Microsoft.Win32.RegistryValueKind]::DWord)}finally{$key.Dispose()}}
            # WPS explicitly lists compatible COM add-ins. Do not touch any other allow-list entry.
            $key=$root.CreateSubKey('Software\Kingsoft\Office\WPS\AddinsWL');try{$key.SetValue($progId,'')}finally{$key.Dispose()}
            foreach($name in $nativeKeys){$key=$root.CreateSubKey($name);try{$key.SetValue('',$manifest)}finally{$key.Dispose()}}
        }else{
            $key=$root.OpenSubKey(('Software\Classes\CLSID\'+$classId+'\InprocServer32'))
            $ours=$false;if($key){try{$ours=$key.GetValue('CodeBase') -eq ([Uri]$dll).AbsoluteUri}finally{$key.Dispose()}}
            if($ours){
                foreach($name in $addins){$root.DeleteSubKeyTree($name,$false)}
                $root.DeleteSubKeyTree(('Software\Classes\'+$progId),$false);$root.DeleteSubKeyTree(('Software\Classes\CLSID\'+$classId),$false)
                $key=$root.OpenSubKey('Software\Kingsoft\Office\WPS\AddinsWL',$true);if($key){try{$key.DeleteValue($progId,$false)}finally{$key.Dispose()}}
            }
            foreach($name in $nativeKeys){$key=$root.OpenSubKey($name);$ours=$false;if($key){try{$ours=$key.GetValue('') -eq $manifest}finally{$key.Dispose()}};if($ours){$root.DeleteSubKeyTree($name,$false)}}
        }
    }finally{$root.Dispose()}
}
Write-Output "Document photo integration registration: $Mode ($package)"
