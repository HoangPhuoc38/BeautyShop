$ErrorActionPreference = 'Stop'

$script = Join-Path $PSScriptRoot 'scripts\run-backend.ps1'
& $script