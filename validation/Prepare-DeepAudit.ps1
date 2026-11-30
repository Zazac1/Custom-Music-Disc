param([switch]$Companions)
$ErrorActionPreference='Stop'
$arguments=@((Join-Path $PSScriptRoot 'Prepare-NeoAudit.py'))
if ($Companions) {$arguments+='--companions'}
python @arguments
if ($LASTEXITCODE -ne 0) {throw 'NeoForge audit preparation failed.'}
