param([switch]$Companions)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$projectName = if ($Companions) { 'deep-server-companions-project' } else { 'deep-server-project' }
$project = Join-Path $root ('build/' + $projectName)
New-Item -ItemType Directory -Force -Path $project | Out-Null
foreach ($name in @('gradlew.bat', 'gradlew', 'settings.gradle', 'gradle.properties')) {
    Copy-Item -LiteralPath (Join-Path $root $name) -Destination $project -Force
}
Copy-Item -LiteralPath (Join-Path $root 'gradle') -Destination $project -Recurse -Force
Copy-Item -LiteralPath (Join-Path $PSScriptRoot 'deep-audit.gradle') -Destination (Join-Path $project 'build.gradle') -Force
$source = Join-Path $project 'src'
if (-not (Test-Path -LiteralPath $source)) {
    New-Item -ItemType Junction -Path $source -Target (Join-Path $root 'src/deepAudit') | Out-Null
}
$variant = if ($Companions) { 'companions' } else { 'candidate' }
$arguments = @('-p', $project, 'exportQaLaunch', "-PqaLaunchFile=qa-launch-$variant.json", '--no-watch-fs', '--no-daemon', '--console=plain')
if ($Companions) { $arguments += '-PqaCompanions' }
& (Join-Path $root 'gradlew.bat') @arguments
if ($LASTEXITCODE -ne 0) { throw 'Deep-audit compilation failed.' }
Write-Host "Ready: python validation/Run-DeepServerAudit.py --variant $variant"
