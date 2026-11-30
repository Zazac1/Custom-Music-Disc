param([ValidateSet('before', 'after', 'worlds', 'worlds-fr')][string]$Phase = 'before', [string]$CaptureSet = '')

$ErrorActionPreference = 'Stop'
if (-not $CaptureSet) { $CaptureSet = $Phase }
if ($CaptureSet -notmatch '^[a-z0-9-]+$') { throw 'Invalid capture set name.' }
$projectRoot = Split-Path -Parent $PSScriptRoot
$companionRoot = Split-Path -Parent (Split-Path -Parent $projectRoot)
$captureProject = Join-Path $projectRoot 'build\menu-audit-project'
$runtime = Join-Path $projectRoot 'validation\runtime\menu-audit'
$resolvedCapture = [IO.Path]::GetFullPath($captureProject)
if (-not $resolvedCapture.StartsWith([IO.Path]::GetFullPath($projectRoot) + '\', [StringComparison]::OrdinalIgnoreCase)) {
    throw 'The capture build must stay inside this project.'
}

# A launcher may already be using the normal Loom cache. Keep both the build
# and the game directory independent, while reading the real current sources.
New-Item -ItemType Directory -Force -Path $captureProject, $runtime | Out-Null
foreach ($name in @('build.gradle', 'gradle.properties', 'settings.gradle', 'gradlew', 'gradlew.bat')) {
    Copy-Item -LiteralPath (Join-Path $projectRoot $name) -Destination $captureProject -Force
}
foreach ($name in @('gradle', 'libs')) {
    Copy-Item -LiteralPath (Join-Path $projectRoot $name) -Destination $captureProject -Recurse -Force
}
$sourceLink = Join-Path $captureProject 'src'
if (-not (Test-Path -LiteralPath $sourceLink)) {
    New-Item -ItemType Junction -Path $sourceLink -Target (Join-Path $projectRoot 'src') | Out-Null
}
$optionsPath = Join-Path $runtime 'options.txt'
$options = if (Test-Path -LiteralPath $optionsPath) { [IO.File]::ReadAllText($optionsPath) } else { '' }
$language = if ($Phase -eq 'worlds-fr') { 'fr_fr' } else { 'en_us' }
if ($options -match '(?m)^lang:') { $options = [regex]::Replace($options, '(?m)^lang:[^\r\n]*', "lang:$language") }
else { $options += "`nlang:$language`n" }
[IO.File]::WriteAllText($optionsPath, $options, (New-Object Text.UTF8Encoding $false))
$env:JAVA_HOME = 'C:\Program Files\Eclipse Adoptium\jdk-25.0.4.101-hotspot'
$startedAt = (Get-Date).ToUniversalTime()
Push-Location -LiteralPath $captureProject
try {
    & .\gradlew.bat runVisualAuditClient '-PvisualAudit' '-Ploader_version=0.20.1' `
        '-Pfabric_api_version=0.165.0+26.3' '-Pmodmenu_version=21.0.0' `
        "-PcompanionRoot=$companionRoot" "-PauditRunDir=$runtime" "-PauditOutput=$CaptureSet" `
        --offline --no-daemon --no-watch-fs --console=plain
    if ($LASTEXITCODE -ne 0) { throw "Visual capture failed (exit $LASTEXITCODE)." }
    $dateFolder = if ($CaptureSet -eq "worlds-1-1-1-paint") { "2026-11-30" } else { "2026-11-29" }
    $captureRoot = Join-Path $projectRoot "validation\menu-audit\$dateFolder\$CaptureSet"
    $manifestPath = Join-Path $captureRoot 'manifest.json'
    $manifestFile = Get-Item -LiteralPath $manifestPath
    if ($manifestFile.LastWriteTimeUtc -lt $startedAt) { throw 'The capture manifest was not refreshed.' }
    $manifest = Get-Content -LiteralPath $manifestPath -Raw | ConvertFrom-Json
    $expected = if ($CaptureSet -eq 'worlds-1-1-1-paint') { 34 } elseif ($CaptureSet.EndsWith('-paint')) { 31 } elseif ($CaptureSet -eq 'worlds-polish-after') { 26 } elseif ($Phase -eq 'before') { 52 } elseif ($Phase -eq 'after') { 11 } else { 18 }
    if ($manifest.Count -ne $expected) { throw "Expected $expected screenshots, received $($manifest.Count)." }
    foreach ($capture in $manifest) {
        if ($capture.PSObject.Properties.Name -contains 'error') { throw "$($capture.name): $($capture.error)" }
        if (-not (Test-Path -LiteralPath (Join-Path $captureRoot "$($capture.name).png"))) {
            throw "Missing screenshot: $($capture.name)"
        }
    }
    if ($Phase -ne 'before') {
        $checks = Get-Content -LiteralPath (Join-Path $captureRoot 'interaction-checks.json') -Raw | ConvertFrom-Json
        $expectedChecks = if ($CaptureSet -eq 'worlds-1-1-1-paint') { 85 } elseif ($CaptureSet.EndsWith('-paint')) { 79 } elseif ($CaptureSet -eq 'worlds-polish-after') { 66 } elseif ($Phase -eq 'after') { 15 } else { 27 }
        if ($checks.Count -ne $expectedChecks) { throw "Expected $expectedChecks layout/interaction checks, received $($checks.Count)." }
    }
    Write-Host "$($manifest.Count) captures verified: $captureRoot"
} finally {
    Pop-Location
}
