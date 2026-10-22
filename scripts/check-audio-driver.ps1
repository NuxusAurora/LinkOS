# Read-only installer probe. Exit codes: 0 installed, 10 missing, 20 query failed.
# Device labels are never used to grant a LinkOS session or capture permission.
$ErrorActionPreference = 'Stop'

function Test-LinkOSVirtualAudioDriver {
    param([object[]]$Devices)
    foreach ($device in $Devices) {
        # Query the hardware adapter, not user-renamable endpoint labels.
        # Disabled/problem devices are still installed: never offer a reinstall.
        if ($device.Manufacturer -eq 'VB-Audio Software' -and
            ($device.Name -eq 'VB-Audio Virtual Cable' -or
             $device.Name -like 'VB-Audio Virtual Cable *' -or
             $device.Name -like 'VB-Audio Voicemeeter *')) {
            return $true
        }
    }
    return $false
}

if ($MyInvocation.InvocationName -ne '.') {
    try {
        $devices = @(Get-CimInstance -ClassName Win32_SoundDevice -ErrorAction Stop)
        if (Test-LinkOSVirtualAudioDriver -Devices $devices) { exit 0 }
        exit 10
    } catch {
        # WMI unavailable is unknown, not proof that the driver is absent.
        exit 20
    }
}
