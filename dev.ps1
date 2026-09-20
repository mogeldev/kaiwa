<#
    Fast development loop: build, install and launch in one step.

    Both the emulator and the real keitai can be attached at the same time, and plain
    `adb install` then fails with "more than one device". So the target is always named
    explicitly here.

        .\dev.ps1                        # the emulator (default)
        .\dev.ps1 -Serial <serial>   # the NP902KC

    Start the emulator first, if it is not already running:

        & "$env:LOCALAPPDATA\Android\Sdk\emulator\emulator.exe" -avd kaiwa -gpu auto

    Keyboard in the emulator window:
        arrow keys      -> D-pad
        Enter           -> D-pad centre, and sends from the message box
        Esc             -> Back
    #>
param(
    [string]$Serial = "emulator-5554"
)

$ErrorActionPreference = "Stop"
$root = $PSScriptRoot
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
$adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
$apk = "$root\app\build\outputs\apk\debug\app-debug.apk"
$activity = "com.kaiwa.chat.debug/com.kaiwa.chat.MainActivity"

$devices = & $adb devices
if (-not ($devices | Select-String -SimpleMatch $Serial)) {
    throw "Device '$Serial' is not attached.`n`n$($devices -join "`n")"
}

Push-Location $root
try {
    & "$root\gradlew.bat" :app:assembleDebug --console=plain
    if ($LASTEXITCODE -ne 0) { throw "Build failed." }

    & $adb -s $Serial install -r $apk
    if ($LASTEXITCODE -ne 0) { throw "Install failed." }

    & $adb -s $Serial shell am start -n $activity
} finally {
    Pop-Location
}
