param(
    [string]$Workspace = "D:\PhpstormProjects\www\Mobiling",
    [string]$Serial = "14a7d7fc",
    [switch]$SkipInstall,
    [switch]$SkipLint
)

$ErrorActionPreference = "Stop"
Set-StrictMode -Version Latest

$android = Join-Path $Workspace "client\android"
$gradle = Join-Path $android "gradlew.bat"
$apk = Join-Path $android "app\build\outputs\apk\debug\app-debug.apk"
$testApk = Join-Path $android "app\build\outputs\apk\androidTest\debug\app-debug-androidTest.apk"
$appId = "app.mobiling.client"
$testAppId = "app.mobiling.client.test"
$instrumentation = "$testAppId/androidx.test.runner.AndroidJUnitRunner"
$component = "$appId/.MainActivity"

$stamp = Get-Date -Format "yyyyMMdd-HHmmss"
$runDir = Join-Path $Workspace "watchdog\runtime\one-shot\$stamp"
New-Item -ItemType Directory -Path $runDir -Force | Out-Null

$summary = [ordered]@{
    generatedAt = (Get-Date).ToString("o")
    workspace = $Workspace
    serial = $Serial
    device = $null
    androidVersion = $null
    stages = @()
    status = "RUNNING"
    firstFailure = $null
}

function Add-Stage {
    param(
        [string]$Name,
        [bool]$Ok,
        [int]$ExitCode,
        [string]$LogFile,
        [string]$Detail = ""
    )

    $script:summary.stages += [ordered]@{
        name = $Name
        ok = $Ok
        exitCode = $ExitCode
        logFile = $LogFile
        detail = $Detail
    }

    if (-not $Ok -and -not $script:summary.firstFailure) {
        $script:summary.firstFailure = $Name
    }
}

function Invoke-Logged {
    param(
        [string]$Name,
        [string]$FilePath,
        [string[]]$Arguments,
        [string]$WorkingDirectory
    )

    $logPath = Join-Path $runDir "$Name.log"

    Push-Location $WorkingDirectory
    $previousErrorActionPreference = $ErrorActionPreference
    $ErrorActionPreference = "Continue"
    try {
        & $FilePath @Arguments *>&1 | Tee-Object -FilePath $logPath | Out-Host
        $code = $LASTEXITCODE
    }
    finally {
        $ErrorActionPreference = $previousErrorActionPreference
        Pop-Location
    }

    Add-Stage -Name $Name -Ok ($code -eq 0) -ExitCode $code -LogFile $logPath
    return $code
}

function Invoke-AdbInstall {
    param(
        [string]$ApkPath,
        [string]$LogPath,
        [switch]$Append
    )

    $startInfo = New-Object System.Diagnostics.ProcessStartInfo
    $startInfo.FileName = $adb
    $startInfo.Arguments = "-s $Serial install -r -t `"$ApkPath`""
    $startInfo.UseShellExecute = $false
    $startInfo.RedirectStandardOutput = $true
    $startInfo.RedirectStandardError = $true
    $startInfo.CreateNoWindow = $true

    $process = New-Object System.Diagnostics.Process
    $process.StartInfo = $startInfo
    [void]$process.Start()
    $stdout = $process.StandardOutput.ReadToEnd()
    $stderr = $process.StandardError.ReadToEnd()
    $process.WaitForExit()

    $output = ($stdout + $stderr).TrimEnd()
    if ($output) {
        $output | Out-Host
        if ($Append) {
            $output | Add-Content $LogPath -Encoding UTF8
        }
        else {
            $output | Set-Content $LogPath -Encoding UTF8
        }
    }

    return $process.ExitCode
}

function Invoke-NativeCapture {
    param(
        [string]$Executable,
        [string]$Arguments,
        [string]$LogPath
    )

    $startInfo = New-Object System.Diagnostics.ProcessStartInfo
    $startInfo.FileName = $Executable
    $startInfo.Arguments = $Arguments
    $startInfo.UseShellExecute = $false
    $startInfo.RedirectStandardOutput = $true
    $startInfo.RedirectStandardError = $true
    $startInfo.CreateNoWindow = $true

    $process = New-Object System.Diagnostics.Process
    $process.StartInfo = $startInfo
    [void]$process.Start()
    $stdout = $process.StandardOutput.ReadToEnd()
    $stderr = $process.StandardError.ReadToEnd()
    $process.WaitForExit()

    ($stdout + $stderr).TrimEnd() | Set-Content $LogPath -Encoding UTF8
    return $process.ExitCode
}

function Save-Summary {
    param([string]$Status)

    $summary.status = $Status
    $summary.completedAt = (Get-Date).ToString("o")
    $summaryPath = Join-Path $runDir "report.json"
    $summary | ConvertTo-Json -Depth 10 | Set-Content $summaryPath -Encoding UTF8

    @"
Mobiling one-shot diagnostic run

Status: $Status
Run directory: $runDir
First failure: $($summary.firstFailure)
Generated: $($summary.generatedAt)
Completed: $($summary.completedAt)
"@ | Set-Content (Join-Path $runDir "summary.txt") -Encoding UTF8
}

if (-not (Test-Path $gradle)) {
    throw "Gradle wrapper not found: $gradle"
}

$adbCommand = Get-Command adb.exe -ErrorAction Stop
$adb = $adbCommand.Source

$deviceLog = Join-Path $runDir "adb-devices.log"
& $adb devices -l *>&1 | Tee-Object -FilePath $deviceLog
$deviceCode = $LASTEXITCODE
$deviceReady = Select-String -Path $deviceLog -Pattern ("^" + [regex]::Escape($Serial) + "\s+device\b") -Quiet
Add-Stage -Name "adb-device" -Ok $deviceReady -ExitCode $deviceCode -LogFile $deviceLog

if (-not $deviceReady) {
    Save-Summary -Status "BLOCKED_DEVICE_NOT_READY"
    throw "ADB device $Serial is not ready. See $deviceLog"
}

$summary.device = (& $adb -s $Serial shell getprop ro.product.model).Trim()
$summary.androidVersion = (& $adb -s $Serial shell getprop ro.build.version.release).Trim()

$compileCode = @(Invoke-Logged -Name "compile" -FilePath $gradle -Arguments @(':app:compileDebugKotlin', '--console=plain', '--stacktrace') -WorkingDirectory $android)[-1]
if ([int]$compileCode -ne 0) {
    Save-Summary -Status "RED_COMPILE"
    exit 1
}

$unitTestCode = @(Invoke-Logged -Name "unit-test" -FilePath $gradle -Arguments @('testDebugUnitTest', '--console=plain', '--stacktrace') -WorkingDirectory $android)[-1]
if ([int]$unitTestCode -ne 0) {
    Save-Summary -Status "RED_UNIT_TEST"
    exit 1
}

$env:ANDROID_SERIAL = $Serial
& $adb -s $Serial shell svc power stayon usb | Out-Null
& $adb -s $Serial shell input keyevent KEYCODE_WAKEUP | Out-Null
& $adb -s $Serial shell wm dismiss-keyguard | Out-Null
& $adb -s $Serial shell settings put global window_animation_scale 0 | Out-Null
& $adb -s $Serial shell settings put global transition_animation_scale 0 | Out-Null
& $adb -s $Serial shell settings put global animator_duration_scale 0 | Out-Null

$behaviorBuildCode = @(Invoke-Logged -Name "behavior-build" -FilePath $gradle -Arguments @(':app:assembleDebug', ':app:assembleDebugAndroidTest', '--console=plain', '--stacktrace') -WorkingDirectory $android)[-1]
if ([int]$behaviorBuildCode -ne 0 -or -not (Test-Path $apk) -or -not (Test-Path $testApk)) {
    Save-Summary -Status "RED_BEHAVIOR_BUILD"
    exit 1
}

$behaviorCacheDir = Join-Path $Workspace "watchdog\runtime\device-cache"
New-Item -ItemType Directory -Path $behaviorCacheDir -Force | Out-Null
$behaviorCacheFile = Join-Path $behaviorCacheDir "$Serial-auth-instrumentation.json"
$appHash = (Get-FileHash $apk -Algorithm SHA256).Hash
$testHash = (Get-FileHash $testApk -Algorithm SHA256).Hash
$installedApp = (& $adb -s $Serial shell pm path $appId 2>$null) -match '^package:'
$installedTest = (& $adb -s $Serial shell pm path $testAppId 2>$null) -match '^package:'
$cachedHashes = if (Test-Path $behaviorCacheFile) { Get-Content $behaviorCacheFile -Raw | ConvertFrom-Json } else { $null }
$installRequired = -not $installedApp -or -not $installedTest -or -not $cachedHashes -or $cachedHashes.appHash -ne $appHash -or $cachedHashes.testHash -ne $testHash

if ($installRequired) {
    $behaviorInstallLog = Join-Path $runDir "behavior-install.log"
    $appInstallCode = Invoke-AdbInstall -ApkPath $apk -LogPath $behaviorInstallLog
    if ($appInstallCode -eq 0) {
        $testInstallCode = Invoke-AdbInstall -ApkPath $testApk -LogPath $behaviorInstallLog -Append
    }
    else {
        $testInstallCode = 1
    }

    $behaviorInstallOk = $appInstallCode -eq 0 -and $testInstallCode -eq 0
    Add-Stage -Name "behavior-install" -Ok $behaviorInstallOk -ExitCode $(if ($behaviorInstallOk) { 0 } else { 1 }) -LogFile $behaviorInstallLog -Detail "cached=$false"
    if (-not $behaviorInstallOk) {
        $installRestricted = (Test-Path $behaviorInstallLog) -and
            (Select-String -Path $behaviorInstallLog -Pattern "INSTALL_FAILED_USER_RESTRICTED|Install canceled by user" -Quiet)
        Save-Summary -Status $(if ($installRestricted) {
            "BLOCKED_DEVICE_INSTALL_RESTRICTED"
        }
        else {
            "RED_BEHAVIOR_INSTALL"
        })
        exit 1
    }

    [ordered]@{ appHash = $appHash; testHash = $testHash; installedAt = (Get-Date).ToString('o') } |
        ConvertTo-Json | Set-Content $behaviorCacheFile -Encoding UTF8
}
else {
    Add-Stage -Name "behavior-install" -Ok $true -ExitCode 0 -LogFile "" -Detail "cached=$true"
}

$behaviorLog = Join-Path $runDir "behavior-test.log"
& $adb -s $Serial logcat -c | Out-Null
$previousErrorActionPreference = $ErrorActionPreference
$ErrorActionPreference = "Continue"
try {
    & $adb -s $Serial shell am instrument -w -r $instrumentation *>&1 | Tee-Object -FilePath $behaviorLog | Out-Host
    $instrumentCommandCode = $LASTEXITCODE
}
finally {
    $ErrorActionPreference = $previousErrorActionPreference
}

$behaviorPassed = (
    $instrumentCommandCode -eq 0 -and
    (Select-String -Path $behaviorLog -Pattern '^OK \(' -Quiet) -and
    -not (Select-String -Path $behaviorLog -Pattern 'FAILURES!!!|Process crashed|INSTRUMENTATION_FAILED|shortMsg=' -Quiet)
)
$behaviorCode = if ($behaviorPassed) { 0 } else { 1 }
Add-Stage -Name "behavior-test" -Ok $behaviorPassed -ExitCode $behaviorCode -LogFile $behaviorLog -Detail "direct-am-instrument"
if (-not $behaviorPassed) {
    $behaviorLogcat = Join-Path $runDir "behavior-logcat.txt"
    Invoke-NativeCapture -Executable $adb -Arguments "-s $Serial logcat -b all -d -v threadtime" -LogPath $behaviorLogcat | Out-Null
    Invoke-NativeCapture -Executable $adb -Arguments "-s $Serial logcat -b all -d -v threadtime AndroidRuntime:E DEBUG:E libc:E ActivityManager:I ActivityTaskManager:I TestRunner:I AndroidJUnitRunner:I MobilingBehavior:I *:S" -LogPath (Join-Path $runDir "behavior-crash-filtered.txt") | Out-Null
    Invoke-NativeCapture -Executable $adb -Arguments "-s $Serial shell dumpsys activity processes" -LogPath (Join-Path $runDir "behavior-processes.txt") | Out-Null
    Invoke-NativeCapture -Executable $adb -Arguments "-s $Serial shell dumpsys package $appId" -LogPath (Join-Path $runDir "behavior-package-app.txt") | Out-Null
    Invoke-NativeCapture -Executable $adb -Arguments "-s $Serial shell dumpsys package $testAppId" -LogPath (Join-Path $runDir "behavior-package-test.txt") | Out-Null
    Add-Stage -Name "behavior-crash-evidence" -Ok $false -ExitCode 1 -LogFile (Join-Path $runDir "behavior-logcat.txt") -Detail "Captured logcat, process state, and package state after instrumentation failure."
    Save-Summary -Status "RED_BEHAVIOR_TEST"
    exit 1
}

if (-not $SkipLint) {
    $lintCode = @(Invoke-Logged -Name "lint" -FilePath $gradle -Arguments @(':app:lintDebug', '--console=plain', '--stacktrace') -WorkingDirectory $android)[-1]
    if ([int]$lintCode -ne 0) {
        Save-Summary -Status "RED_LINT"
        exit 1
    }
}

$assembleCode = @(Invoke-Logged -Name "assemble" -FilePath $gradle -Arguments @(':app:assembleDebug', '--console=plain', '--stacktrace') -WorkingDirectory $android)[-1]
if ([int]$assembleCode -ne 0) {
    Save-Summary -Status "RED_ASSEMBLE"
    exit 1
}

if (-not (Test-Path $apk)) {
    Add-Stage -Name "apk-exists" -Ok $false -ExitCode 1 -LogFile "" -Detail $apk
    Save-Summary -Status "RED_APK_NOT_FOUND"
    exit 1
}

Copy-Item $apk (Join-Path $runDir "app-debug.apk") -Force
Get-FileHash $apk -Algorithm SHA256 |
    Format-List |
    Out-File (Join-Path $runDir "apk-sha256.txt") -Encoding utf8

Add-Stage -Name "install" -Ok $true -ExitCode 0 -LogFile "" -Detail "satisfied-by-behavior-install-cache"

& $adb -s $Serial logcat -c

& $adb -s $Serial shell am force-stop $appId
Start-Sleep -Milliseconds 500

& $adb -s $Serial shell am start -W -n $component *>&1 |
    Tee-Object -FilePath (Join-Path $runDir "launch.log")
$launchCode = $LASTEXITCODE
Add-Stage -Name "launch" -Ok ($launchCode -eq 0) -ExitCode $launchCode -LogFile (Join-Path $runDir "launch.log")

Start-Sleep -Seconds 5

& $adb -s $Serial shell pidof $appId *>&1 |
    Tee-Object -FilePath (Join-Path $runDir "pid.log")
$appProcessId = (Get-Content (Join-Path $runDir "pid.log") -Raw).Trim()
Add-Stage -Name "process" -Ok ([bool]$appProcessId) -ExitCode $(if ($appProcessId) { 0 } else { 1 }) -LogFile (Join-Path $runDir "pid.log") -Detail $appProcessId

& $adb -s $Serial shell dumpsys window *>&1 |
    Set-Content (Join-Path $runDir "window.txt") -Encoding UTF8

$uiAutomatorLog = Join-Path $runDir "uiautomator.log"
$previousErrorActionPreference = $ErrorActionPreference
$ErrorActionPreference = "Continue"
try {
    & $adb -s $Serial shell uiautomator dump /sdcard/mobiling-window.xml *>&1 |
        Set-Content $uiAutomatorLog -Encoding UTF8
    $uiDumpCode = $LASTEXITCODE

    if ($uiDumpCode -eq 0) {
        & $adb -s $Serial pull /sdcard/mobiling-window.xml (Join-Path $runDir "window.xml") *>&1 |
            Add-Content $uiAutomatorLog
        $uiPullCode = $LASTEXITCODE
    }
    else {
        $uiPullCode = 1
    }
}
finally {
    $ErrorActionPreference = $previousErrorActionPreference
}

$uiAutomatorOk = ($uiDumpCode -eq 0 -and $uiPullCode -eq 0 -and (Test-Path (Join-Path $runDir "window.xml")))
Add-Stage -Name "ui-hierarchy" -Ok $uiAutomatorOk -ExitCode $(if ($uiAutomatorOk) { 0 } else { 1 }) -LogFile $uiAutomatorLog -Detail $(if ($uiAutomatorOk) { "captured" } else { "optional MIUI uiautomator failure" })

& $adb -s $Serial exec-out screencap -p > (Join-Path $runDir "screenshot.png")

& $adb -s $Serial logcat -d --pid=$appProcessId -v threadtime *>&1 |
    Set-Content (Join-Path $runDir "logcat.txt") -Encoding UTF8

$fatalPattern = "FATAL EXCEPTION|AndroidRuntime|ANR in |Process: app\.mobiling\.client|Caused by:"
Select-String -Path (Join-Path $runDir "logcat.txt") -Pattern $fatalPattern |
    ForEach-Object { $_.Line } |
    Set-Content (Join-Path $runDir "fatal.txt") -Encoding UTF8

$fatalCount = @(Get-Content (Join-Path $runDir "fatal.txt") -ErrorAction SilentlyContinue).Count
Add-Stage -Name "runtime-fatal-scan" -Ok ($fatalCount -eq 0) -ExitCode $(if ($fatalCount -eq 0) { 0 } else { 1 }) -LogFile (Join-Path $runDir "fatal.txt") -Detail "fatalCount=$fatalCount"

& $adb -s $Serial shell dumpsys package $appId *>&1 |
    Set-Content (Join-Path $runDir "package.txt") -Encoding UTF8

if ($launchCode -ne 0 -or -not $appProcessId -or $fatalCount -gt 0) {
    Save-Summary -Status "RED_RUNTIME"
    Write-Host "RED: $runDir"
    exit 1
}

Save-Summary -Status "GREEN"
Write-Host "GREEN: $runDir"
