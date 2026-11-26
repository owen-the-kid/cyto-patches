# One-time setup on Windows: upload your bundle signing key as the repository secret BUNDLE_SIGNING_KEY_B64.
# Needs the GitHub CLI (gh), logged in with `gh auth login`.
# The key is created with `reseam bundle keygen --out <path>` if it does not already exist.
# Usage: .\scripts\setup-signing.ps1 [-Reseam B:\path\to\reseam-windows-x64.exe] [-Key C:\path\to\bundle-signing.key]
param(
    [string]$Reseam = 'reseam',
    [string]$Key = "$env:USERPROFILE\.reseam\bundle-signing.key"
)

$ErrorActionPreference = 'Stop'
if (-not (Get-Command gh -ErrorAction SilentlyContinue)) { throw 'Install the GitHub CLI first: https://cli.github.com' }

if (-not (Test-Path $Key)) {
    $reseamCommand = Get-Command $Reseam -ErrorAction SilentlyContinue
    if (-not $reseamCommand) {
        throw "No key at $Key and the Reseam CLI '$Reseam' was not found. Install it, add it to PATH, or pass -Reseam with its executable path."
    }
    New-Item -ItemType Directory -Force -Path (Split-Path $Key) | Out-Null
    & $reseamCommand.Source bundle keygen --out $Key
    if ($LASTEXITCODE -ne 0) { throw "Reseam key generation failed with exit code $LASTEXITCODE." }
    if (-not (Test-Path $Key)) { throw "Reseam reported success but did not create the key at $Key." }
}

[Convert]::ToBase64String([IO.File]::ReadAllBytes($Key)) | gh secret set BUNDLE_SIGNING_KEY_B64
if ($LASTEXITCODE -ne 0) { throw "Uploading BUNDLE_SIGNING_KEY_B64 failed with exit code $LASTEXITCODE." }
Write-Host "Uploaded BUNDLE_SIGNING_KEY_B64."
Write-Host "Back up $Key now. A bundle signed with a new key asks every user to trust it again."
