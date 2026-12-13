$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
Set-Location (Join-Path $root 'mobile-edge')
$env:PORT = '8080'
npm run dev
exit $LASTEXITCODE
