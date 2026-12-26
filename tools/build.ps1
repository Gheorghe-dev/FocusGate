$ErrorActionPreference = 'Stop'
$env:JAVA_HOME = 'C:\Program Files\Android\openjdk\jdk-21.0.8'
$env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
Set-Location 'C:\Users\Alex\Desktop\FocusGate'

$gradle = '.\gradlew.bat'
if (-not (Test-Path $gradle)) {
    $gradle = 'C:\Users\Alex\.gradle\wrapper\dists\gradle-8.14.3-all\10utluxaxniiv4wxiphsi49nj\gradle-8.14.3\bin\gradle.bat'
}

$tasks = $args
if (-not $tasks) { $tasks = @(':app:assembleDebug') }

Write-Host "=== Gradle tasks: $($tasks -join ' ') ==="
& $gradle @tasks --stacktrace
if ($LASTEXITCODE -ne 0) { throw "Gradle failed with exit code $LASTEXITCODE" }

Write-Host "=== BUILD OK ==="
Get-ChildItem -Recurse -Filter '*.apk' -ErrorAction SilentlyContinue | ForEach-Object { Write-Host ("APK: " + $_.FullName + "  (" + [math]::Round($_.Length/1MB,2) + " MB)") }
