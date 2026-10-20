param([Parameter(Mandatory=$true)][string]$ArgumentsBase64)
$ErrorActionPreference='Stop'
$TestArguments=[string[]]([Text.Encoding]::UTF8.GetString([Convert]::FromBase64String($ArgumentsBase64)) | ConvertFrom-Json)
Add-Type -AssemblyName System.Windows.Forms
Add-Type -AssemblyName System.Drawing
Add-Type 'using System.Runtime.InteropServices; public static class PhotoClipboardSequence { [DllImport("user32.dll")] public static extern uint GetClipboardSequenceNumber(); }'
$before=[PhotoClipboardSequence]::GetClipboardSequenceNumber()
$original=[System.Windows.Forms.Clipboard]::GetDataObject()
$snapshot=New-Object System.Windows.Forms.DataObject
$hasData=$false
if($null -ne $original){
  foreach($format in $original.GetFormats($false)){
    $value=$original.GetData($format,$false)
    if($null -eq $value){throw 'Cannot preserve an existing clipboard format; no test started.'}
    if([Runtime.InteropServices.Marshal]::IsComObject($value)){throw 'Clipboard has a delayed COM format; no test started.'}
    if($value -is [System.IO.MemoryStream]){$value=New-Object System.IO.MemoryStream(,$value.ToArray())}
    elseif($value -is [System.ICloneable]){$value=$value.Clone()}
    $snapshot.SetData($format,$false,$value);$hasData=$true
  }
}
$env:LINKOS_PHOTO_CLIPBOARD_GUARD='1'
$code=1
try {
  & node (Join-Path $PSScriptRoot '../photo-preview-device-test.mjs') @TestArguments
  $code=$LASTEXITCODE
} finally {
  if([PhotoClipboardSequence]::GetClipboardSequenceNumber() -ne $before){
    $files=@([System.Windows.Forms.Clipboard]::GetFileDropList())
    $testRoot=[IO.Path]::GetFullPath((Join-Path $env:LOCALAPPDATA 'LinkOS/TestInstances'))+'\'
    # Restore only our received test photo. Never replace a later user clipboard.
    if($files.Count -gt 0 -and @($files | Where-Object { -not [IO.Path]::GetFullPath($_).StartsWith($testRoot,[StringComparison]::OrdinalIgnoreCase) }).Count -eq 0){
      if($hasData){[System.Windows.Forms.Clipboard]::SetDataObject($snapshot,$true)}else{[System.Windows.Forms.Clipboard]::Clear()}
      Write-Output 'Original clipboard restored after test photo.'
    }
  }
}
exit $code
