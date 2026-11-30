$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $PSScriptRoot
$captureProject = Join-Path $projectRoot 'build\menu-audit-project'
$runtime = Join-Path $projectRoot 'validation\runtime\world-scope'
New-Item -ItemType Directory -Force -Path $runtime | Out-Null
Copy-Item -LiteralPath (Join-Path $projectRoot 'build.gradle') -Destination $captureProject -Force
[IO.File]::WriteAllText((Join-Path $runtime 'eula.txt'), "eula=true`n")
$env:JAVA_HOME = 'C:\Program Files\Eclipse Adoptium\jdk-25.0.4.101-hotspot'
Push-Location -LiteralPath $captureProject
try {
    foreach ($world in @('audit-a', 'audit-b')) {
        $properties = "level-name=$world`nonline-mode=false`nserver-ip=127.0.0.1`nserver-port=0`nview-distance=2`nsimulation-distance=2`nmax-players=1`nlevel-type=minecraft:flat`nspawn-protection=0`n"
        [IO.File]::WriteAllText((Join-Path $runtime 'server.properties'), $properties)
        $resultPath = Join-Path $runtime "$world-result.json"
        if (Test-Path -LiteralPath $resultPath) { Remove-Item -LiteralPath $resultPath }
        $ErrorActionPreference = 'Continue'
        & .\gradlew.bat runWorldAuditServer '-PworldAudit' "-PworldAuditRunDir=$runtime" "-PauditWorld=$world" --offline --no-daemon --console=plain *> (Join-Path $runtime "$world.log")
        $ErrorActionPreference = 'Stop'
        if ($LASTEXITCODE -ne 0) { throw "World test failed: $world. See $runtime\$world.log" }
        $result = Get-Content -LiteralPath $resultPath -Raw | ConvertFrom-Json
        if (-not $result.passed) { throw "$world : $($result.error)" }
        Write-Host "$world : runtime discs and reloaded loot are isolated from the other world and global templates."
    }
} finally { Pop-Location }
