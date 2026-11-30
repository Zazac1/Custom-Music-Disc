param(
    [string[]]$Cases = @('none', 'recipes', 'loot', 'both', 'both-modmenu'),
    [string]$CaptureSet = 'shortcuts',
    [switch]$LogoCapture
)
$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $PSScriptRoot
$companionRoot = Split-Path -Parent (Split-Path -Parent $projectRoot)
$captureProject = Join-Path $projectRoot 'build\menu-audit-project'
$runtime = Join-Path $projectRoot 'validation\runtime\shortcut-compat'
$output = Join-Path $projectRoot "validation\menu-audit\2026-11-30\$CaptureSet"
New-Item -ItemType Directory -Force -Path $runtime, $output | Out-Null
foreach ($name in @('build.gradle', 'gradle.properties', 'settings.gradle', 'gradlew.bat')) {
    Copy-Item -LiteralPath (Join-Path $projectRoot $name) -Destination $captureProject -Force
}
$sourceWorld = Join-Path $projectRoot 'validation\runtime\world-scope\audit-a'
$targetWorld = Join-Path $runtime 'saves\shortcut-world'
if (-not (Test-Path -LiteralPath (Join-Path $targetWorld 'level.dat'))) {
    if (-not (Test-Path -LiteralPath (Join-Path $sourceWorld 'level.dat'))) { throw 'Run Test-WorldScope.ps1 once to create the isolated seed world.' }
    New-Item -ItemType Directory -Force -Path $targetWorld | Out-Null
    Get-ChildItem -LiteralPath $sourceWorld -Force | Where-Object { $_.Name -ne 'session.lock' } |
        Copy-Item -Destination $targetWorld -Recurse -Force
}
[IO.File]::WriteAllText((Join-Path $runtime 'options.txt'), "lang:fr_fr`nguiScale:3`nrenderDistance:2`nsimulationDistance:5`nmaxFps:60`n", (New-Object Text.UTF8Encoding $false))
$env:JAVA_HOME = 'C:\Program Files\Eclipse Adoptium\jdk-25.0.4.101-hotspot'
Push-Location -LiteralPath $captureProject
try {
    foreach ($case in $Cases) {
        if ($case -notin @('none', 'recipes', 'loot', 'both', 'both-modmenu')) { throw "Unknown combination: $case" }
        $companions = $case.Replace('-modmenu', '')
        $started = (Get-Date).ToUniversalTime()
        $arguments = @('runShortcutAuditClient', '-PshortcutAudit', '-Ploader_version=0.20.1', '-Pfabric_api_version=0.165.0+26.3', '-Pmodmenu_version=21.0.0', "-PcompanionRoot=$companionRoot", "-PshortcutRunDir=$runtime", "-PshortcutOutput=$output", "-PshortcutCompanions=$companions", '--offline', '--no-daemon', '--no-watch-fs', '--console=plain')
        if ($case.EndsWith('-modmenu')) { $arguments += '-PshortcutModMenu' }
        if ($LogoCapture) { $arguments += '-PlogoCapture' }
        $ErrorActionPreference = 'Continue'
        & .\gradlew.bat @arguments *> (Join-Path $output "$case.log")
        $ErrorActionPreference = 'Stop'
        if ($LASTEXITCODE -ne 0) { throw "Launch failed for $case. See $output\$case.log" }
        $reportPath = Join-Path $output "$case.json"
        if ((Get-Item -LiteralPath $reportPath).LastWriteTimeUtc -lt $started) { throw "Stale report for $case" }
        $report = Get-Content -LiteralPath $reportPath -Raw | ConvertFrom-Json
        $hasLogoScreen = $LogoCapture -and $case.EndsWith('-modmenu')
        $expectedScreens = if ($hasLogoScreen) { 3 } else { 2 }
        $expectedChecks = if ($hasLogoScreen) { 4 } else { 3 }
        if ($report.screens.Count -ne $expectedScreens -or $report.checks.Count -ne $expectedChecks) { throw "Incomplete report for $case" }
        foreach ($capture in $report.screens) {
            if ($capture.PSObject.Properties.Name -contains 'error') { throw "$case : $($capture.error)" }
            if (-not (Test-Path -LiteralPath (Join-Path $output $capture.image))) { throw "Missing image for $case" }
        }
        Write-Host "$case : title and real solo-world pause captured and verified."
    }
} finally { Pop-Location }
