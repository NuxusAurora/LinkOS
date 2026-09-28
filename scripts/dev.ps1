param(
    [ValidateSet('windows-check','windows-dev','windows-build','android-check')]
    [string]$Task = 'windows-check'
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
        'windows-build' { Push-Location windows; try { & npm.cmd run tauri -- build --no-bundle; Check-Exit } finally { Pop-Location } }
        'android-check' {
            if (-not $env:ANDROID_HOME) { $env:ANDROID_HOME = Join-Path $env:LOCALAPPDATA 'Android\Sdk' }
            $jdk = Get-ChildItem (Join-Path $repo '.tools\java') -Directory -ErrorAction SilentlyContinue | Select-Object -First 1
            if ($jdk) { $env:JAVA_HOME = $jdk.FullName }
            $env:GRADLE_USER_HOME = Join-Path $repo '.tools\gradle-home'
            Push-Location android
            try { & .\gradlew.bat :core:test :app:assembleDebug :app:lintDebug --console=plain; Check-Exit } finally { Pop-Location }
        }
    }
} finally { Pop-Location }
