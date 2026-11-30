param([switch]$Companions)
$ErrorActionPreference='Stop'
$arguments=@((Join-Path $PSScriptRoot 'Prepare-ForgeAudit.py'))
if ($Companions) {$arguments+='--companions'}
python @arguments
if ($LASTEXITCODE -ne 0) {throw 'Forge audit preparation failed.'}
