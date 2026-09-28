param(
    [switch]$Apply,
    [switch]$Undo
)
$ErrorActionPreference = 'Stop'
if ($Apply -and $Undo) { throw 'Choose either -Apply or -Undo.' }
if ($Apply -or $Undo) {
    $principal = [Security.Principal.WindowsPrincipal][Security.Principal.WindowsIdentity]::GetCurrent()
    if (-not $principal.IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator)) {
        throw 'This repair requires an Administrator PowerShell. Without switches the script only inspects.'
    }
}

# Only the single connected Huawei/Honor ADB interface is eligible. Never print its serial.
$devices = @(Get-PnpDevice -PresentOnly |
    Where-Object { $_.FriendlyName -eq 'ADB Interface' -and $_.InstanceId -like 'USB\VID_12D1*' })
if ($devices.Count -ne 1) { throw 'Expected exactly one connected Huawei/Honor ADB Interface.' }
$device = $devices[0]
$compatible = (Get-PnpDeviceProperty -InstanceId $device.InstanceId -KeyName DEVPKEY_Device_CompatibleIds).Data
$service = (Get-PnpDeviceProperty -InstanceId $device.InstanceId -KeyName DEVPKEY_Device_Service).Data
if ($compatible -notcontains 'USB\Class_ff&SubClass_42&Prot_01' -or $service -ne 'WINUSB') {
    throw 'The selected interface is not an ADB interface using WinUSB. Nothing changed.'
}
$key = 'Registry::HKEY_LOCAL_MACHINE\SYSTEM\CurrentControlSet\Enum\' + $device.InstanceId + '\Device Parameters'
$properties = Get-ItemProperty -LiteralPath $key
$adbGuid = '{F72FE0D4-CBCB-407D-8814-9ED673D0DD6B}'
$marker = 'LinkOSAddedAdbInterfaceGuid'

if (-not $Apply -and -not $Undo) {
    [pscustomobject]@{
        Interface = 'Huawei/Honor ADB (FF/42/01)'
        Service = $service
        DeviceInterfaceGUIDs = $properties.DeviceInterfaceGUIDs
        DeviceInterfaceGUID = $properties.DeviceInterfaceGUID
        RepairMarker = $properties.$marker
    } | Format-List
    exit 0
}

if ($Undo) {
    if ($properties.$marker -ne 1 -or @($properties.DeviceInterfaceGUIDs).Count -ne 1 -or
        $properties.DeviceInterfaceGUIDs -ne $adbGuid -or $properties.DeviceInterfaceGUID) {
        throw 'Rollback refused: the interface is not in the exact state created by this script.'
    }
    Remove-ItemProperty -LiteralPath $key -Name DeviceInterfaceGUIDs
    Remove-ItemProperty -LiteralPath $key -Name $marker
    Write-Output 'Restored the original missing-GUID state for this ADB interface.'
} else {
    if (@($properties.DeviceInterfaceGUIDs) -contains $adbGuid -or $properties.DeviceInterfaceGUID -eq $adbGuid) {
        Write-Output 'The standard ADB interface GUID is already registered. Nothing changed.'
        exit 0
    }
    if ($properties.PSObject.Properties.Name -contains 'DeviceInterfaceGUIDs' -or
        $properties.PSObject.Properties.Name -contains 'DeviceInterfaceGUID' -or
        $properties.PSObject.Properties.Name -contains $marker) {
        throw 'Existing interface registration found. Refusing to overwrite it.'
    }
    New-ItemProperty -LiteralPath $key -Name DeviceInterfaceGUIDs -PropertyType MultiString -Value @($adbGuid) | Out-Null
    try { New-ItemProperty -LiteralPath $key -Name $marker -PropertyType DWord -Value 1 | Out-Null }
    catch { Remove-ItemProperty -LiteralPath $key -Name DeviceInterfaceGUIDs; throw }
    Write-Output 'Registered the standard ADB interface GUID. Existing driver and phone data were not modified.'
}

# Restart this interface only, and suppress device-instance identifiers from the output.
$restartOutput = & pnputil.exe /restart-device $device.InstanceId 2>&1
if ($LASTEXITCODE -eq 0) { Write-Output 'The ADB interface restarted successfully.' }
else { Write-Output 'Unplug and reconnect the phone to reload this interface registration.' }
