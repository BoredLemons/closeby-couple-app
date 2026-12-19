param(
    [string]$ApkUrl = "",
    [string]$Notes = "Unified barista café wing, 3D clay floating notes, separate latte art & note windows, and live auto-updates!",
    [switch]$SkipBuild
)

$ErrorActionPreference = "Stop"
$androidDir = Split-Path -Parent $PSScriptRoot
$gradleFile = Join-Path $androidDir "app\build.gradle.kts"
$apkSource = Join-Path $androidDir "app\build\outputs\apk\debug\app-debug.apk"
$hostingDir = Join-Path $androidDir "hosting_public\updates"

# Read versionCode & versionName from build.gradle.kts
$gradleContent = Get-Content $gradleFile -Raw
$versionCode = [int]([regex]::Match($gradleContent, 'versionCode\s*=\s*(\d+)').Groups[1].Value)
$versionName = [regex]::Match($gradleContent, 'versionName\s*=\s*"([^"]+)"').Groups[1].Value
if (-not $versionCode -or -not $versionName) {
    throw "Could not parse versionCode/versionName from $gradleFile"
}

Push-Location $androidDir
try {
    if (-not $SkipBuild) {
        Write-Host "Building CloseBy v$versionName ($versionCode)..." -ForegroundColor Cyan
        $env:JAVA_HOME = "C:\Users\Serenio\.jdks\corretto-17.0.4.1"
        .\gradlew.bat assembleDebug
        if ($LASTEXITCODE -ne 0) { throw "Gradle assembleDebug failed." }
        Write-Host "APK ready at: $apkSource" -ForegroundColor Green
    }

    New-Item -ItemType Directory -Force -Path $hostingDir | Out-Null

    # Safety: Firebase Spark blocks executable (.apk) files on Hosting.
    # Upload app-debug.apk to GitHub Releases and pass its direct HTTPS URL via -ApkUrl.
    $staleApk = Join-Path $hostingDir "closeby-latest.apk"
    if (Test-Path $staleApk) { Remove-Item $staleApk -Force }

    $manifest = [ordered]@{
        versionCode = $versionCode
        versionName = $versionName
        apkUrl      = $ApkUrl
        notes       = $Notes
    } | ConvertTo-Json -Depth 2
    $manifestPath = Join-Path $hostingDir "version.json"
    [System.IO.File]::WriteAllText($manifestPath, $manifest, [System.Text.UTF8Encoding]::new($false))

    Write-Host "Publishing version.json for v$versionName ($versionCode) to Firebase Hosting..." -ForegroundColor Cyan
    npx -y firebase-tools@latest deploy --only hosting --project boredlemon-couple-app --non-interactive
    if ($LASTEXITCODE -ne 0) { throw "Firebase Hosting deploy failed." }

    Write-Host "DONE! Manifest live at https://boredlemon-couple-app.web.app/updates/version.json" -ForegroundColor Green
    if (-not $ApkUrl) {
        Write-Host "Next: upload app-debug.apk to a GitHub Release, then re-run with -SkipBuild -ApkUrl <direct-https-apk-url>" -ForegroundColor Yellow
    }
} finally {
    Pop-Location
}
