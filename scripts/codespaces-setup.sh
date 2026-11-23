#!/usr/bin/env bash
set -euo pipefail
ROOT="$(git rev-parse --show-toplevel)"
cd "$ROOT"
echo "[1/3] Installing basic Linux dependencies..."
sudo apt-get update
sudo apt-get install -y --no-install-recommends curl unzip zip python3 git openssl file ca-certificates
echo "[2/3] Installing Android SDK, Apktool and JADX..."
bash scripts/bootstrap-android-toolchain.sh
echo "[3/3] Verifying tools..."
test -s ".tools/apktool.jar"
test -x ".android-sdk/build-tools/35.0.0/apksigner"
find ".tools/jadx" -type f -path "*/bin/jadx" -print -quit | grep -q .
echo "Codespaces Android toolchain setup completed."
