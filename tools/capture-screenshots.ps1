<#
.SYNOPSIS
    Captures the FocusGate screenshots used in the README and the docs.

.DESCRIPTION
    Installs the production signed release APK on the connected emulator, grants
    the runtime permissions FocusGate needs, enables the accessibility service,
    walks through the four main sections and stores one screenshot per section.

    The navigation is done by dumping the view hierarchy and tapping the node
    that carries the wanted label, so the script does not depend on hard coded
    screen coordinates.

.EXAMPLE
    pwsh -File tools/capture-screenshots.ps1
#>
[CmdletBinding()]
param(
    [string] $Apk = 'app\build\outputs\apk\release\app-release.apk',
    [string] $OutputDirectory = 'docs\screenshots',
    [string] $Package = 'com.focusgate',
    [switch] $SkipInstall
)

$ErrorActionPreference = 'Stop'

$projectRoot = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$sdk = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } else { 'C:\Users\Alex\AppData\Local\Android\Sdk' }
$adb = Join-Path $sdk 'platform-tools\adb.exe'

if (-not (Test-Path $adb)) { throw "adb not found at $adb" }

$outDir = if ([System.IO.Path]::IsPathRooted($OutputDirectory)) { $OutputDirectory } else { Join-Path $projectRoot $OutputDirectory }
New-Item -ItemType Directory -Path $outDir -Force | Out-Null

function Invoke-Adb {
    param(
        [Parameter(Mandatory)][string[]] $Arguments,
        [int] $Attempts = 3
    )
    for ($attempt = 1; $attempt -le $Attempts; $attempt++) {
        $output = & $adb @Arguments 2>&1
        if ($LASTEXITCODE -eq 0) { return $output }
        # The emulator occasionally answers "Can't find service" while the system
        # server is still starting up. That is worth another try.
        if ($attempt -lt $Attempts) {
            Write-Host "  adb retry ($attempt/$Attempts): $($Arguments -join ' ')" -ForegroundColor DarkYellow
            Start-Sleep -Seconds 3
            continue
        }
        throw "adb $($Arguments -join ' ') failed: $output"
    }
}

function Save-Screenshot {
    param([Parameter(Mandatory)][string] $Name)
    $remote = "/sdcard/focusgate-$Name.png"
    Invoke-Adb @('shell', 'screencap', '-p', $remote) | Out-Null
    $target = Join-Path $outDir "$Name.png"
    Invoke-Adb @('pull', $remote, $target) | Out-Null
    Invoke-Adb @('shell', 'rm', '-f', $remote) | Out-Null
    Write-Host "  captured $Name.png" -ForegroundColor DarkGray
}

function Get-UiHierarchy {
    $remote = '/sdcard/focusgate-ui.xml'
    Invoke-Adb @('shell', 'uiautomator', 'dump', '--compressed', $remote) | Out-Null
    $local = Join-Path $env:TEMP 'focusgate-ui.xml'
    Invoke-Adb @('pull', $remote, $local) | Out-Null
    Invoke-Adb @('shell', 'rm', '-f', $remote) | Out-Null
    return [xml](Get-Content -Raw -Encoding UTF8 $local)
}

function Find-NodeByLabel {
    param(
        [Parameter(Mandatory)] $Hierarchy,
        [Parameter(Mandatory)][string] $Label
    )
    $stack = New-Object System.Collections.Stack
    if ($Hierarchy -is [System.Xml.XmlDocument]) {
        $stack.Push($Hierarchy.DocumentElement)
    } else {
        $stack.Push($Hierarchy)
    }
    while ($stack.Count -gt 0) {
        $node = $stack.Pop()
        if ($node -is [System.Xml.XmlElement]) {
            foreach ($attribute in @('text', 'content-desc')) {
                $value = $node.GetAttribute($attribute)
                if ($value -and $value.Trim() -eq $Label) { return $node }
            }
            foreach ($child in $node.ChildNodes) { $stack.Push($child) }
        }
    }
    return $null
}

function Tap-Label {
    param([Parameter(Mandatory)][string] $Label)
    $hierarchy = Get-UiHierarchy
    $node = Find-NodeByLabel -Hierarchy $hierarchy -Label $Label
    if (-not $node) { throw "Could not find a node labelled '$Label'" }
    $bounds = $node.GetAttribute('bounds')
    if ($bounds -notmatch '\[(\d+),(\d+)\]\[(\d+),(\d+)\]') { throw "Unexpected bounds '$bounds'" }
    $x = [int](($Matches[1] -as [int]) + ($Matches[3] -as [int])) / 2
    $y = [int](($Matches[2] -as [int]) + ($Matches[4] -as [int])) / 2
    Invoke-Adb @('shell', 'input', 'tap', [string][int]$x, [string][int]$y) | Out-Null
    Start-Sleep -Milliseconds 1200
}

Write-Host 'Preparing the emulator ...' -ForegroundColor Cyan

if (-not $SkipInstall) {
    $apkPath = if ([System.IO.Path]::IsPathRooted($Apk)) { $Apk } else { Join-Path $projectRoot $Apk }
    if (-not (Test-Path $apkPath)) { throw "APK not found: $apkPath" }
    Write-Host '  installing the release APK ...'
    Invoke-Adb @('install', '-r', $apkPath) | Out-Null
}

Invoke-Adb @('shell', 'appops', 'set', $Package, 'SYSTEM_ALERT_WINDOW', 'allow') | Out-Null
Invoke-Adb @('shell', 'appops', 'set', $Package, 'android:get_usage_stats', 'allow') | Out-Null
Invoke-Adb @('shell', 'pm', 'grant', $Package, 'android.permission.POST_NOTIFICATIONS') | Out-Null

# Installing a package and force-stopping it both reset the enabled accessibility
# services, and the system does that asynchronously - a "settings put" right after
# the reset is silently overwritten. The service is therefore enabled afterwards and
# then verified, with a second attempt if the reset still had not been processed.
function Enable-AccessibilityService {
    for ($attempt = 1; $attempt -le 5; $attempt++) {
        Invoke-Adb @('shell', 'settings', 'put', 'secure', 'enabled_accessibility_services',
            "$Package/$Package.service.FocusAccessibilityService") | Out-Null
        Invoke-Adb @('shell', 'settings', 'put', 'secure', 'accessibility_enabled', '1') | Out-Null
        Start-Sleep -Seconds 2
        $state = Invoke-Adb @('shell', 'dumpsys', 'accessibility')
        if ($state -match 'Bound services:.*FocusGate') {
            Write-Host "  accessibility service bound (attempt $attempt)" -ForegroundColor DarkGray
            return
        }
        Write-Host "  accessibility service not bound yet, retrying ..." -ForegroundColor DarkYellow
        Start-Sleep -Seconds 2
    }
    throw 'The FocusGate accessibility service did not bind.'
}

Invoke-Adb @('shell', 'am', 'force-stop', $Package) | Out-Null
Start-Sleep -Seconds 2

Invoke-Adb @('shell', 'am', 'start', '-n', "$Package/.MainActivity") | Out-Null
Start-Sleep -Seconds 3

# The dashboard is captured first, while the accessibility service is still off,
# so the screenshot shows the real "the service is not running yet" state that a
# fresh installation sees.
Write-Host 'Capturing the screens ...' -ForegroundColor Cyan
Save-Screenshot -Name 'home'
Tap-Label -Label 'AntiReels'
Save-Screenshot -Name 'antireels'
Tap-Label -Label 'AntiScroll'
Save-Screenshot -Name 'antiscroll'
Tap-Label -Label 'Settings'
Save-Screenshot -Name 'settings'
Tap-Label -Label 'Home'
Start-Sleep -Milliseconds 800

# With the service running the dashboard reports the live state instead.
Enable-AccessibilityService
Start-Sleep -Seconds 2
Save-Screenshot -Name 'service-active'

# The blocking overlay, drawn on top of the browser. "example.com" has to be on
# the blocked list of the installed application for this to work.
Write-Host 'Capturing the blocking overlay ...' -ForegroundColor Cyan
Invoke-Adb @('shell', 'am', 'force-stop', 'com.android.chrome') | Out-Null
Invoke-Adb @('shell', 'am', 'start', '-a', 'android.intent.action.VIEW', '-d', 'https://example.com') | Out-Null

# A cold browser start needs a moment before the address bar exists, the
# accessibility service reports it and the overlay is drawn. The script waits
# for the overlay window instead of guessing a delay.
$overlayShown = $false
for ($attempt = 1; $attempt -le 15; $attempt++) {
    Start-Sleep -Seconds 2
    $windows = Invoke-Adb @('shell', 'dumpsys', 'window', 'windows')
    if ($windows -match 'Window\{[^\}]+ u0 com\.focusgate\}') {
        $overlayShown = $true
        break
    }
}
if (-not $overlayShown) {
    Write-Warning 'The blocking overlay did not appear - is "example.com" on the blocked list?'
}
Start-Sleep -Seconds 2
Save-Screenshot -Name 'website-blocked'
Invoke-Adb @('shell', 'am', 'start', '-n', "$Package/.MainActivity") | Out-Null
Start-Sleep -Seconds 2

Write-Host ''
Write-Host "Screenshots written to $outDir" -ForegroundColor Green
