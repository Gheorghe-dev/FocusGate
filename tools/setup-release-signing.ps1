<#
.SYNOPSIS
    Creates the production signing key for FocusGate and stores its credentials.

.DESCRIPTION
    The release build must never be signed with the Android debug key - the Play Store
    rejects such an artifact, and a published debug key would let anybody sign an update
    that installs over the user's app.

    This script creates a private key with a strong random password, writes the
    credentials to `keystore.properties` in the project root and tells the user where
    everything is. The keystore and the properties file are listed in `.gitignore`, so
    neither of them ever ends up in version control.

.PARAMETER StoreFile
    Where the keystore is written. Defaults to `focusgate-release.jks` in the project root.

.PARAMETER KeyAlias
    The alias of the key. Defaults to `focusgate`.

.PARAMETER AliasPassword
    Use this password for the key alias instead of the generated one.

.EXAMPLE
    pwsh -File tools/setup-release-signing.ps1
#>
[CmdletBinding()]
param(
    [string] $StoreFile = (Join-Path $PSScriptRoot '..\focusgate-release.jks'),
    [string] $KeyAlias = 'focusgate',
    [string] $AliasPassword = ''
)

$ErrorActionPreference = 'Stop'

$projectRoot = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$storePath = if ([System.IO.Path]::IsPathRooted($StoreFile)) { $StoreFile } else { Join-Path $projectRoot $StoreFile }
$propertiesPath = Join-Path $projectRoot 'keystore.properties'

# keytool ships with the JDK that Android Studio and the build use.
$keytool = $null
foreach ($candidate in @($env:JAVA_HOME, 'C:\Program Files\Android\openjdk\jdk-21.0.8')) {
    if ($candidate) {
        $possible = Join-Path $candidate 'bin\keytool.exe'
        if (Test-Path $possible) { $keytool = $possible; break }
    }
}
if (-not $keytool) {
    $found = Get-Command keytool -ErrorAction SilentlyContinue
    if ($found) { $keytool = $found.Source }
}
if (-not $keytool) {
    throw 'keytool was not found. Set JAVA_HOME to a JDK 17+ installation and run this script again.'
}

function New-RandomPassword {
    $bytes = New-Object 'System.Byte[]' 24
    [System.Security.Cryptography.RandomNumberGenerator]::Fill($bytes)
    # Base64 contains characters that would need escaping in a properties file.
    ($bytes | ForEach-Object { $_.ToString('x2') }) -join ''
}

if (Test-Path $storePath) {
    Write-Host "A keystore already exists at $storePath." -ForegroundColor Yellow
    Write-Host 'Delete it first if you want to create a new signing identity.' -ForegroundColor Yellow
    Write-Host 'An existing key cannot be rotated without invalidating every published update.' -ForegroundColor Yellow
    exit 1
}

$storePassword = New-RandomPassword
if ([string]::IsNullOrWhiteSpace($AliasPassword)) { $AliasPassword = $storePassword }

Write-Host "Creating the production keystore $storePath ..." -ForegroundColor Cyan
& $keytool -genkeypair `
    -keystore $storePath `
    -storetype PKCS12 `
    -alias $KeyAlias `
    -keyalg RSA `
    -keysize 4096 `
    -validity 10000 `
    -storepass $storePassword `
    -keypass $AliasPassword `
    -dname 'CN=FocusGate, OU=FocusGate, O=FocusGate, L=NA, ST=NA, C=NA'
if ($LASTEXITCODE -ne 0) { throw "keytool failed with exit code $LASTEXITCODE" }

$properties = @(
    "# Credentials for the FocusGate release build. Keep this file private - it is in .gitignore.",
    "storeFile=$([System.IO.Path]::GetFileName($storePath))",
    "storePassword=$storePassword",
    "keyAlias=$KeyAlias",
    "keyPassword=$AliasPassword"
) -join "`n"

[System.IO.File]::WriteAllText($propertiesPath, $properties + "`n", (New-Object System.Text.UTF8Encoding $false))

Write-Host ''
Write-Host 'The production signing key is ready.' -ForegroundColor Green
Write-Host "  keystore   : $storePath"
Write-Host "  alias      : $KeyAlias"
Write-Host "  credentials: $propertiesPath"
Write-Host ''
Write-Host 'Back up both files somewhere safe. Without the keystore you can never publish an' -ForegroundColor Yellow
Write-Host 'update for an app that is already installed - keep them out of version control but' -ForegroundColor Yellow
Write-Host 'do not delete them.' -ForegroundColor Yellow
