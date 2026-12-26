$ErrorActionPreference = 'Stop'
$env:JAVA_HOME = 'C:\Program Files\Android\openjdk\jdk-21.0.8'
$env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
$gradle = 'C:\Users\Alex\.gradle\wrapper\dists\gradle-8.14.3-all\10utluxaxniiv4wxiphsi49nj\gradle-8.14.3\bin\gradle.bat'

Write-Host "=== Java ==="
java -version 2>&1 | Out-String | Write-Host

Write-Host "=== Generating Gradle wrapper ==="
& $gradle wrapper --gradle-version 8.14.3 --distribution-type all
if ($LASTEXITCODE -ne 0) { throw "wrapper generation failed ($LASTEXITCODE)" }

Write-Host "=== First validation build (assembleDebug) ==="
& $gradle :app:assembleDebug --stacktrace
if ($LASTEXITCODE -ne 0) { throw "assembleDebug failed ($LASTEXITCODE)" }

Write-Host "=== BUILD OK ==="
Get-ChildItem -Recurse -Filter '*.apk' | ForEach-Object { Write-Host $_.FullName }
