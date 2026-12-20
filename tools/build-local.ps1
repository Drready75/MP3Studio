param(
    [string]$Tasks = "testDebugUnitTest lintDebug assembleDebug"
)

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$tooling = Join-Path $root ".tooling"
$jdk = Join-Path $tooling "jdk"
$androidSdk = Join-Path $tooling "android-sdk"
$androidHome = Join-Path $tooling "android-home"
$gradleHome = Join-Path $tooling "gradle-home"
$gitCmd = Join-Path $tooling "git\cmd"

if (-not (Test-Path -LiteralPath (Join-Path $jdk "bin\java.exe"))) {
    throw "JDK local absent de .tooling/. Utiliser Android Studio ou installer JDK 17 + SDK 35."
}
if (-not (Test-Path -LiteralPath (Join-Path $androidSdk "platforms\android-35\android.jar"))) {
    throw "SDK Android local absent de .tooling/. Installer la plateforme android-35 et les build-tools 35.0.0."
}

New-Item -ItemType Directory -Force -Path $androidHome | Out-Null
$env:JAVA_HOME = $jdk
$env:ANDROID_HOME = $androidSdk
$env:ANDROID_SDK_ROOT = $androidSdk
$env:ANDROID_USER_HOME = $androidHome
$env:GRADLE_USER_HOME = $gradleHome
$env:JAVA_TOOL_OPTIONS = "-Duser.home=$androidHome"
$env:Path = (Join-Path $jdk "bin") + ";" + $gitCmd + ";" + $env:Path

$gradleArgs = @("--no-daemon", "--no-watch-fs", "--console=plain") + ($Tasks -split " ")
& (Join-Path $root "gradlew.bat") @gradleArgs
exit $LASTEXITCODE
