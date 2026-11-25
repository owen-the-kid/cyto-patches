#!/usr/bin/env bash
# One-time setup: create a bundle signing key (if you don't have one) and upload it as the repository
# secret BUNDLE_SIGNING_KEY_B64. Needs the reseam CLI and the GitHub CLI (gh), logged in with `gh auth login`.
# Usage: scripts/setup-signing.sh [path-to-key]
set -euo pipefail

key="${1:-$HOME/.reseam/bundle-signing.key}"
command -v gh >/dev/null || { echo "Install the GitHub CLI first: https://cli.github.com" >&2; exit 1; }

if [ -f "$key" ]; then
  echo "Using the existing key at $key"
else
  command -v reseam >/dev/null || { echo "Install the reseam CLI first, or pass the path of an existing key." >&2; exit 1; }
  mkdir -p "$(dirname "$key")"
  reseam bundle keygen --out "$key"
fi

base64 < "$key" | tr -d '\n' | gh secret set BUNDLE_SIGNING_KEY_B64
echo
echo "Uploaded BUNDLE_SIGNING_KEY_B64."
echo "Back up $key now. A bundle signed with a new key asks every user to trust it again."
