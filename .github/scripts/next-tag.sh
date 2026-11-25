#!/usr/bin/env bash
# Prints the next release tag: v1.0.0 for the first release, otherwise the latest vMAJOR.MINOR.PATCH
# tag bumped by $1 (patch, minor or major; default patch). Pre-release tags such as v2.0.0-rc.1 are ignored.
set -euo pipefail
bump="${1:-patch}"
last=$(git tag --list 'v*' | grep -E '^v[0-9]+\.[0-9]+\.[0-9]+$' | sort -V | tail -n 1 || true)
if [ -z "$last" ]; then
  echo "v1.0.0"
  exit 0
fi
IFS=. read -r major minor patch <<< "${last#v}"
case "$bump" in
  major) major=$((major + 1)); minor=0; patch=0 ;;
  minor) minor=$((minor + 1)); patch=0 ;;
  patch) patch=$((patch + 1)) ;;
  *) echo "unknown bump '$bump' (use patch, minor or major)" >&2; exit 1 ;;
esac
echo "v$major.$minor.$patch"
