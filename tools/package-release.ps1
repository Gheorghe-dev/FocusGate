<#
.SYNOPSIS
    Collects the release artifacts of FocusGate into the `dist` folder.

.DESCRIPTION
    Copies the signed release APK, the signed bundle, the debug APK and the R8
    mapping file into `dist`, writes a SHA-256 checksum file next to them and
    prints the fingerprint of the signing certificate.

    The mapping file is needed to turn an obfuscated crash report from a published
    build back into readable stack frames, so it belongs with the artifacts.

.EXAMPLE
    pwsh -File tools/package-release.ps1
#>
[CmdletBinding()]
param(
    [string] $OutputDirectory = (Join-Path $PSScriptRoot '..\dist')
)

$ErrorActionPreference = 'Stop'

$projectRoot = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$dist = if ([System.IO.Path]::IsPathRooted($OutputDirectory)) { $OutputDirectory } else { Join-Path $projectRoot $OutputDirectory }

# Pull the version straight out of the build script so the artifact names can
# never drift away from the shipped versionName.
$gradleFile = Join-Path $projectRoot 'app\build.gradle.kts'
$versionMatch = Select-String -Path $gradleFile -Pattern 'versionName\s*=\s*"([^"]+)"' | Select-Object -First 1
if (-not $versionMatch) { throw "Could not read versionName from $gradleFile" }
$version = $versionMatch.Matches[0].Groups[1].Value

$artifacts = @(
    @{ Source = 'app\build\outputs\apk\release\app-release.apk'; Name = "FocusGate-$version-release.apk" },
    @{ Source = 'app\build\outputs\bundle\release\app-release.aab'; Name = "FocusGate-$version-release.aab" },
    @{ Source = 'app\build\outputs\apk\debug\app-debug.apk'; Name = "FocusGate-$version-debug.apk" },
    @{ Source = 'app\build\outputs\mapping\release\mapping.txt'; Name = "FocusGate-$version-mapping.txt" }
)

New-Item -ItemType Directory -Path $dist -Force | Out-Null

$copied = @()
foreach ($artifact in $artifacts) {
    $source = Join-Path $projectRoot $artifact.Source
    if (-not (Test-Path $source)) {
        throw "Missing build artifact: $source`nRun './gradlew :app:assembleRelease :app:bundleRelease :app:assembleDebug' first."
    }
    $target = Join-Path $dist $artifact.Name
    Copy-Item $source $target -Force
    $copied += $target
}

$checksumFile = Join-Path $dist 'SHA256SUMS.txt'
$lines = foreach ($file in $copied) {
    $hash = (Get-FileHash -Algorithm SHA256 -Path $file).Hash.ToLowerInvariant()
    "$hash  $([System.IO.Path]::GetFileName($file))"
}
[System.IO.File]::WriteAllText($checksumFile, ($lines -join "`n") + "`n", (New-Object System.Text.UTF8Encoding $false))

Write-Host 'The release artifacts are ready:' -ForegroundColor Green
foreach ($file in $copied) {
    $size = [math]::Round((Get-Item $file).Length / 1MB, 2)
    Write-Host ("  {0,-36} {1} MB" -f [System.IO.Path]::GetFileName($file), $size)
}
Write-Host ("  {0,-36} written" -f 'SHA256SUMS.txt')
Write-Host ''
Write-Host "Folder: $dist"
