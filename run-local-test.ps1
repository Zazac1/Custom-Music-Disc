param(
    [ValidateSet('Client','Server')][string]$Mode='Client',
    [switch]$PrepareAssetsOnly,
    [switch]$Offline
)
$ErrorActionPreference='Stop'
$projectRoot=Split-Path -Parent $MyInvocation.MyCommand.Path
Set-Location -LiteralPath $projectRoot
$jdk=@('C:\Program Files\Eclipse Adoptium','C:\Program Files\Java') | ForEach-Object {
    if (Test-Path -LiteralPath $_) {Get-ChildItem -LiteralPath $_ -Directory -Filter 'jdk-25*'}
} | Where-Object {Test-Path -LiteralPath (Join-Path $_.FullName 'bin/java.exe')} | Sort-Object Name -Descending | Select-Object -First 1
if (-not $jdk) {throw 'JDK 25 introuvable : requis pour Gradle/Loom. Installer aussi JDK 17 pour la compilation et Minecraft.'}
$env:JAVA_HOME=$jdk.FullName
$task=if ($PrepareAssetsOnly) {'downloadAssets'} elseif ($Mode -eq 'Server') {'runServer'} else {'runClient'}
$arguments=@($task,'--no-daemon','--console=plain')
if ($Offline) {$arguments+='--offline'}
& (Join-Path $projectRoot 'gradlew.bat') @arguments
if ($LASTEXITCODE -ne 0) {throw "Lancement Fabric échoué ($LASTEXITCODE)."}
