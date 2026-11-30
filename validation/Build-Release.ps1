param([string]$JavaHome = 'C:\Program Files\Eclipse Adoptium\jdk-25.0.4.101-hotspot')
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$project = Join-Path $root 'build/release-project'
New-Item -ItemType Directory -Force -Path $project | Out-Null
foreach ($name in @('build.gradle', 'gradle.properties', 'settings.gradle', 'gradlew', 'gradlew.bat', 'LICENSE')) {
    Copy-Item -LiteralPath (Join-Path $root $name) -Destination $project -Force
}
foreach ($name in @('gradle', 'libs')) {
    Copy-Item -LiteralPath (Join-Path $root $name) -Destination $project -Recurse -Force
}
if (-not (Test-Path -LiteralPath (Join-Path $project 'src'))) {
    New-Item -ItemType Junction -Path (Join-Path $project 'src') -Target (Join-Path $root 'src') | Out-Null
}
$env:JAVA_HOME = $JavaHome
& (Join-Path $root 'gradlew.bat') -p $project build --no-watch-fs --console=plain
if ($LASTEXITCODE -ne 0) { throw 'Release build failed.' }
$versionLine = Get-Content -LiteralPath (Join-Path $root 'gradle.properties') | Where-Object { $_ -match '^mod_version=' }
$version = $versionLine.Split('=', 2)[1].Trim()
$filename = "custommusicdisc-$version.jar"
$source = Join-Path $project "build/libs/$filename"
$target = Join-Path $root "build/libs/$filename"
New-Item -ItemType Directory -Force -Path (Split-Path -Parent $target) | Out-Null
Copy-Item -LiteralPath $source -Destination $target -Force
Get-FileHash -LiteralPath $target -Algorithm SHA256
