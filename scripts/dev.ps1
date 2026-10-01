param(
    [ValidateSet('windows-check','windows-compile','windows-dev','windows-build','android-check','android-build','android-test-build','device-host','transfer-host','key-host')]
    [string]$Task = 'windows-check',
    [switch]$BuildOnly
)
$ErrorActionPreference = 'Stop'
$repo = Split-Path $PSScriptRoot -Parent
$portableCargo = Join-Path $repo '.tools\cargo\bin'
if (Test-Path (Join-Path $portableCargo 'cargo.exe')) {
    $env:CARGO_HOME = Join-Path $repo '.tools\cargo'
    $env:RUSTUP_HOME = Join-Path $repo '.tools\rustup'
    $env:PATH = $portableCargo + ';' + $env:PATH
}
function Check-Exit { if ($LASTEXITCODE -ne 0) { throw "Command failed with exit code $LASTEXITCODE" } }
Push-Location $repo
try {
    switch ($Task) {
        'windows-check' {
            Push-Location windows
            try {
                & npm.cmd test; Check-Exit
                & npm.cmd run build; Check-Exit
                & cargo test --manifest-path src-tauri/Cargo.toml; Check-Exit
            } finally { Pop-Location }
        }
        'windows-dev' { Push-Location windows; try { & npm.cmd run tauri -- dev; Check-Exit } finally { Pop-Location } }
        'windows-compile' { Push-Location windows; try { & npm.cmd run build; Check-Exit; & cargo check --tests --manifest-path src-tauri/Cargo.toml; Check-Exit } finally { Pop-Location } }
        'windows-build' {
            $common = & git -C $repo rev-parse --path-format=absolute --git-common-dir
            Check-Exit
            $mainRoot = Split-Path $common.Trim() -Parent
            $target = if ($env:CARGO_TARGET_DIR) { $env:CARGO_TARGET_DIR } else { Join-Path $mainRoot '.builds\phone-peripherals\cargo-target' }
            $target = [IO.Path]::GetFullPath($target)
            $env:CARGO_TARGET_DIR = $target
            $release = Join-Path $target 'release'
            $exe = Join-Path $release 'linkos.exe'
            $names = @('linkos.exe','linkos-media-bridge.exe','LinkOSCameraSource.dll')
            $running = @(Get-Process -Name linkos -ErrorAction SilentlyContinue | Where-Object { $_.Path -eq $exe })
            if ($BuildOnly -and $running.Count) { throw 'Use an isolated CARGO_TARGET_DIR for -BuildOnly: this output is running.' }
            $backup = Join-Path ([IO.Path]::GetTempPath()) ('linkos-replace-' + [Guid]::NewGuid().ToString('N'))
            New-Item -ItemType Directory -Path $backup | Out-Null
            foreach ($name in $names) {
                $source = Join-Path $release $name
                if (Test-Path -LiteralPath $source) { Copy-Item -LiteralPath $source -Destination (Join-Path $backup $name) }
            }
            $succeeded = $false
            $native = Join-Path $target 'linkos-native'
            try {
                foreach ($process in $running) { Stop-Process -Id $process.Id; $process.WaitForExit() }
                & (Join-Path $PSScriptRoot 'build-media-bridge.ps1') -OutputDirectory $native
                Push-Location windows
                try {
                    # Windows PowerShell 5 can turn native stderr progress into terminating errors when logged.
                    $ErrorActionPreference = 'Continue'
                    try { & npm.cmd run tauri -- build --no-bundle } finally { $ErrorActionPreference = 'Stop' }
                    Check-Exit
                } finally { Pop-Location }
                foreach ($name in @('linkos-media-bridge.exe','LinkOSCameraSource.dll')) {
                    Copy-Item -LiteralPath (Join-Path $native $name) -Destination (Join-Path $release $name) -Force
                }
                $succeeded = $true
                Write-Host "Desktop replaced: $exe"
            } finally {
                if (-not $succeeded) {
                    foreach ($name in $names) {
                        $saved = Join-Path $backup $name
                        if (Test-Path -LiteralPath $saved) { Copy-Item -LiteralPath $saved -Destination (Join-Path $release $name) -Force }
                    }
                }
                if (($succeeded -and -not $BuildOnly) -or $running.Count) {
                    Start-Process -FilePath $exe -WorkingDirectory $release -WindowStyle Hidden
                }
                if ((Split-Path $backup -Parent) -eq [IO.Path]::GetTempPath().TrimEnd('\')) {
                    Remove-Item -LiteralPath $backup -Recurse -Force
                }
            }
        }
        'device-host' { & cargo test --manifest-path windows/src-tauri/Cargo.toml android_bridge_host -- --ignored --nocapture; Check-Exit }
        'key-host' { & cargo test --manifest-path windows/src-tauri/Cargo.toml android_key_bridge_host -- --ignored --nocapture; Check-Exit }
        'transfer-host' { & cargo test --manifest-path windows/src-tauri/Cargo.toml android_transfer_host -- --ignored --nocapture; Check-Exit }
        { $_ -in @('android-check','android-build','android-test-build') } {
            if (-not $env:ANDROID_HOME) { $env:ANDROID_HOME = Join-Path $env:LOCALAPPDATA 'Android\Sdk' }
            $jdk = Get-ChildItem (Join-Path $repo '.tools\java') -Directory -ErrorAction SilentlyContinue | Select-Object -First 1
            if ($jdk) { $env:JAVA_HOME = $jdk.FullName }
            $env:GRADLE_USER_HOME = Join-Path $repo '.tools\gradle-home'
            $gradleArgs = @(':core:test', ':app:assembleDebug', ':app:lintDebug', '--console=plain')
            if ($Task -eq 'android-test-build') { $gradleArgs = @(':app:assembleDebug', ':app:assembleDebugAndroidTest', '--console=plain') }
            if ($Task -eq 'android-build') { $gradleArgs = @(':core:testClasses', ':app:assembleDebug', ':app:lintDebug', '--console=plain') }
            # Gradle/Java do not automatically use the shell's HTTP proxy variables.
            $proxyAddress = if ($env:HTTPS_PROXY) { $env:HTTPS_PROXY } else { $env:HTTP_PROXY }
            if ($proxyAddress) {
                $proxyUri = [Uri]$proxyAddress
                if ($proxyUri.Scheme -ne 'http' -or $proxyUri.UserInfo) {
                    throw 'Use a local HTTP proxy without credentials, or configure the proxy in private Gradle properties.'
                }
                $gradleArgs += @("-Dhttps.proxyHost=$($proxyUri.Host)", "-Dhttps.proxyPort=$($proxyUri.Port)",
                    "-Dhttp.proxyHost=$($proxyUri.Host)", "-Dhttp.proxyPort=$($proxyUri.Port)")
            }
            Push-Location android
            try { & .\gradlew.bat @gradleArgs; Check-Exit } finally { Pop-Location }
        }
    }
} finally { Pop-Location }
