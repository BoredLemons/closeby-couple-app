param(
    [string]$ApkUrl = "",
    [string]$Notes = "Release update!",
    [switch]$SkipBuild
)

$ErrorActionPreference = "Stop"
$androidDir = Split-Path -Parent $PSScriptRoot
$repoRoot = Split-Path -Parent $androidDir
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
        Write-Host "Building CloseBy v$versionName ($versionCode) [prod: Demo Mode disabled]..." -ForegroundColor Cyan
        $jdkPath = if (Test-Path "E:\Dev\tools\jdks\corretto-17.0.4.1") {
            "E:\Dev\tools\jdks\corretto-17.0.4.1"
        } else {
            "C:\Users\Serenio\.jdks\corretto-17.0.4.1"
        }
        $env:JAVA_HOME = $jdkPath
        .\gradlew.bat assembleDebug -PenableDemoMode=false
        if ($LASTEXITCODE -ne 0) { throw "Gradle assembleDebug failed." }
        Write-Host "APK ready at: $apkSource" -ForegroundColor Green
    }

    if (-not $ApkUrl) {
        $tag = "v$versionName"
        Write-Host "Uploading APK to GitHub Release $tag..." -ForegroundColor Cyan
        Push-Location $repoRoot
        try {
            $repoSlug = (gh repo view --json nameWithOwner --jq ".nameWithOwner").Trim()
            if (-not $repoSlug) { throw "Could not determine GitHub repository slug via gh." }

            $prevPref = $ErrorActionPreference
            $ErrorActionPreference = "Continue"
            $existing = gh release view $tag --json tagName 2>$null
            $existsCode = $LASTEXITCODE
            $ErrorActionPreference = $prevPref
            if ($existsCode -eq 0 -and $existing) {
                gh release upload $tag $apkSource --clobber
                if ($LASTEXITCODE -ne 0) { throw "gh release upload failed." }
            } else {
                gh release create $tag $apkSource --title "CloseBy $tag" --notes $Notes
                if ($LASTEXITCODE -ne 0) { throw "gh release create failed." }
            }
            $ApkUrl = "https://github.com/$repoSlug/releases/download/$tag/app-debug.apk"
            Write-Host "GitHub Release APK URL: $ApkUrl" -ForegroundColor Green
        } finally {
            Pop-Location
        }
    }

    New-Item -ItemType Directory -Force -Path $hostingDir | Out-Null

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

    Write-Host "DONE! Live at https://boredlemon-couple-app.web.app/updates/version.json" -ForegroundColor Green
} finally {
    Pop-Location
}
