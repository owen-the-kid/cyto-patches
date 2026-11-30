# One-time setup on Windows: upload your bundle signing key as the repository secret BUNDLE_SIGNING_KEY_B64.
# Needs the GitHub CLI (gh), logged in with `gh auth login`.
# The key comes from `reseam bundle keygen --out <path>`; pass its path if it is not in the default place.
# Usage: .\scripts\setup-signing.ps1 [-Key C:\path\to\bundle-signing.key]
param([string]$Key = "$env:USERPROFILE\.reseam\bundle-signing.key")

$ErrorActionPreference = 'Stop'
if (-not (Get-Command gh -ErrorAction SilentlyContinue)) { throw 'Install the GitHub CLI first: https://cli.github.com' }

if (-not (Test-Path $Key)) {
    if (-not (Get-Command reseam -ErrorAction SilentlyContinue)) {
        throw "No key at $Key and the reseam CLI is not installed. Create a key with 'reseam bundle keygen --out $Key', or pass -Key."
    }
    New-Item -ItemType Directory -Force -Path (Split-Path $Key) | Out-Null
    reseam bundle keygen --out $Key
}

[Convert]::ToBase64String([IO.File]::ReadAllBytes($Key)) | gh secret set BUNDLE_SIGNING_KEY_B64
Write-Host "Uploaded BUNDLE_SIGNING_KEY_B64."
Write-Host "Back up $Key now. A bundle signed with a new key asks every user to trust it again."
