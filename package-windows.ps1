#requires -Version 5.1
<#
.SYNOPSIS
    Builds the portable Windows desktop app or a Windows installer for
    "Watt's the Problem?" with jpackage.

.DESCRIPTION
    The default build produces a self-contained app-image folder with an .exe
    and a private Java runtime. Use -Installer to create a WiX-based Windows
    installer instead. WiX Toolset v3 (candle.exe/light.exe) must be installed
    and on PATH for the installer build.

.EXAMPLE
    .\package-windows.ps1

.EXAMPLE
    .\package-windows.ps1 -Installer
#>
[CmdletBinding()]
param(
    [switch]$Installer,
    [string]$Version = "1.0.0"
)

$ErrorActionPreference = "Stop"

$root = Split-Path -Parent $MyInvocation.MyCommand.Path
Set-Location $root

$appName = "Watt's the Problem"
$jarName = "wattstheproblem-0.0.1-SNAPSHOT.jar"
$stage = Join-Path $root "target\jpackage\input"
$finalOutput = Join-Path $root "target\jpackage\output"
# Build the app image in a local folder first. jpackage/jlink write runtime
# files such as ucrtbase.dll very quickly, which OneDrive can lock while it
# syncs the project folder, causing intermittent AccessDeniedException errors.
$output = Join-Path ([System.IO.Path]::GetTempPath()) "watt-jpackage-output"
$icon = Join-Path $root "src\main\resources\icons\watt.ico"

if (-not (Test-Path $icon)) {
    throw "Application icon not found at $icon."
}

if ($Installer) {
    $missingWix = @("candle.exe", "light.exe") | Where-Object {
        -not (Get-Command $_ -ErrorAction SilentlyContinue)
    }
    if ($missingWix.Count -gt 0) {
        throw "The -Installer build requires WiX Toolset v3 ($($missingWix -join ', ') not found). Install it from https://github.com/wixtoolset/wix3/releases and add candle.exe/light.exe to PATH."
    }
}

$runningApp = Get-Process | Where-Object {
    $_.MainWindowTitle -eq "Watt's the Problem?"
}
if ($runningApp) {
    throw "Close the running desktop app before packaging."
}

# Remove the old build with PowerShell rather than Maven's clean goal. OneDrive
# can leave reparse-point folders under target/ that maven-clean cannot unlink.
if (Test-Path (Join-Path $root "target")) {
    Write-Host "Removing previous build output..."
    Remove-Item (Join-Path $root "target") -Recurse -Force
}

Write-Host "Building the Spring Boot fat jar..."
& "$root\mvnw.cmd" -DskipTests package
if ($LASTEXITCODE -ne 0) {
    throw "Maven build failed with exit code $LASTEXITCODE."
}

$builtJar = Join-Path $root "target\$jarName"
if (-not (Test-Path $builtJar)) {
    throw "Expected jar not found at $builtJar."
}

if (Test-Path $stage) {
    Remove-Item $stage -Recurse -Force
}
New-Item -ItemType Directory -Path $stage -Force | Out-Null
Copy-Item $builtJar $stage

$type = if ($Installer) { "exe" } else { "app-image" }

# No --main-class here: the Spring Boot loader is the jar's Main-Class and
# starts DesktopLauncher through Start-Class. The private JavaFX runtime is
# loaded from BOOT-INF/lib in classpath mode.
$jpackageArgs = @(
    "--type", $type,
    "--name", $appName,
    "--app-version", $Version,
    "--description", "Barangay streetlight and electrical hazard ticketing system",
    "--vendor", $appName,
    "--input", $stage,
    "--main-jar", $jarName,
    "--icon", $icon,
    "--dest", $output,
    "--java-options", "--enable-native-access=ALL-UNNAMED"
)

if ($Installer) {
    $jpackageArgs += @(
        "--win-menu",
        "--win-shortcut",
        "--win-dir-chooser"
    )
}

Write-Host "Running jpackage ($type)..."
$maxAttempts = 3
$packaged = $false

for ($attempt = 1; $attempt -le $maxAttempts; $attempt++) {
    if (Test-Path $output) {
        Remove-Item $output -Recurse -Force
    }
    New-Item -ItemType Directory -Path $output -Force | Out-Null

    & jpackage @jpackageArgs
    if ($LASTEXITCODE -eq 0) {
        $packaged = $true
        break
    }

    if ($attempt -lt $maxAttempts) {
        Write-Warning "jpackage failed with exit code $LASTEXITCODE. Retrying ($attempt of $maxAttempts)..."
        Start-Sleep -Seconds 2
    }
}

if (-not $packaged) {
    throw "jpackage failed after $maxAttempts attempts. Close any running copy of the app and try again."
}

# Copy the finished output into the project folder after jpackage is done.
if (Test-Path $finalOutput) {
    Remove-Item $finalOutput -Recurse -Force
}
New-Item -ItemType Directory -Path $finalOutput -Force | Out-Null
Get-ChildItem -LiteralPath $output -Force | Move-Item -Destination $finalOutput
Remove-Item $output -Recurse -Force -ErrorAction SilentlyContinue
$output = $finalOutput

if ($Installer) {
    $installer = Get-ChildItem $output -Filter "*.exe" | Select-Object -First 1
    if (-not $installer) {
        throw "jpackage finished but no installer was found in $output."
    }
    Write-Host ""
    Write-Host "Installer created: $($installer.FullName)"
} else {
    $portableExe = Join-Path $output "$appName\$appName.exe"
    Write-Host ""
    Write-Host "Portable app created: $portableExe"
    Write-Host "Run that .exe directly; no Java installation is required on the target PC."
}
