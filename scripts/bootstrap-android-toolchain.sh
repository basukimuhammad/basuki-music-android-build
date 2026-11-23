#!/usr/bin/env bash
set -euo pipefail

ROOT="$(pwd)"
ANDROID_HOME="$ROOT/.android-sdk"
TOOLS="$ROOT/.tools"
BUILD="$ROOT/build/toolchain"
mkdir -p "$ANDROID_HOME" "$TOOLS" "$BUILD" "$HOME/.android"
touch "$HOME/.android/repositories.cfg"
export ANDROID_HOME ANDROID_SDK_ROOT="$ANDROID_HOME"
export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$ANDROID_HOME/build-tools/35.0.0:$PATH"

echo "[1/5] Locating Google's current Linux command-line tools..."
python3 - "$BUILD/cmdline-tools.url" <<'PY'
import sys
import urllib.request
import xml.etree.ElementTree as ET

url = "https://dl.google.com/android/repository/repository2-3.xml"
request = urllib.request.Request(url, headers={"User-Agent": "BasukiMusic-AndroidBuild/1.0"})
with urllib.request.urlopen(request, timeout=60) as response:
    root = ET.fromstring(response.read())

selected = None
for package in root.iter():
    if not package.tag.endswith("remotePackage"):
        continue
    if package.attrib.get("path") != "cmdline-tools;latest":
        continue
    for archive in package.iter():
        if not archive.tag.endswith("archive"):
            continue
        host = next((e.text for e in archive if e.tag.endswith("host-os")), None)
        complete = next((e for e in archive if e.tag.endswith("complete")), None)
        if host != "linux" or complete is None:
            continue
        link = next((e.text for e in complete if e.tag.endswith("url")), None)
        if link:
            selected = link
            break
    if selected:
        break

if not selected:
    raise SystemExit("Google repository did not expose a Linux cmdline-tools archive.")
if not selected.startswith("https://dl.google.com/android/repository/"):
    raise SystemExit("Unexpected Android command-line tools download host.")
open(sys.argv[1], "w", encoding="utf-8").write(selected)
print(selected)
PY

echo "[2/5] Installing Android command-line tools..."
CMD_URL="$(cat "$BUILD/cmdline-tools.url")"
curl --fail --location --retry 3 "$CMD_URL" -o "$BUILD/cmdline-tools.zip"
mkdir -p "$ANDROID_HOME/cmdline-tools"
rm -rf "$ANDROID_HOME/cmdline-tools/latest" "$BUILD/cmdline-tools-unpack"
mkdir -p "$BUILD/cmdline-tools-unpack"
unzip -q "$BUILD/cmdline-tools.zip" -d "$BUILD/cmdline-tools-unpack"
SOURCE_DIR="$(find "$BUILD/cmdline-tools-unpack" -mindepth 1 -maxdepth 2 -type d -name bin -printf '%h\n' | head -n 1)"
if [[ -z "$SOURCE_DIR" ]]; then
  echo "Could not locate cmdline-tools/bin in the downloaded archive." >&2
  exit 1
fi
mv "$SOURCE_DIR" "$ANDROID_HOME/cmdline-tools/latest"
SDKMANAGER="$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager"
test -x "$SDKMANAGER"

echo "[3/5] Accepting Android SDK licenses and installing build tools..."
yes | "$SDKMANAGER" --sdk_root="$ANDROID_HOME" --licenses >/dev/null || true
"$SDKMANAGER" --sdk_root="$ANDROID_HOME" \
  "platform-tools" "platforms;android-35" "build-tools;35.0.0"

echo "[4/5] Downloading Apktool and JADX releases..."
python3 - "$BUILD/apktool.url" "$BUILD/jadx.url" <<'PY'
import json
import sys
import urllib.request

headers = {
    "Accept": "application/vnd.github+json",
    "User-Agent": "BasukiMusic-AndroidBuild/1.0",
}
repositories = [
    ("iBotPeaches/Apktool", "apktool"),
    ("skylot/jadx", "jadx"),
]
for (repository, key), output in zip(repositories, sys.argv[1:]):
    request = urllib.request.Request(
        "https://api.github.com/repos/" + repository + "/releases/latest",
        headers=headers,
    )
    with urllib.request.urlopen(request, timeout=60) as response:
        release = json.load(response)
    assets = release.get("assets", [])
    if key == "apktool":
        matches = [
            item for item in assets
            if item["name"].lower().endswith(".jar")
            and "apktool" in item["name"].lower()
        ]
    else:
        matches = [
            item for item in assets
            if item["name"].lower().endswith(".zip")
            and "jadx" in item["name"].lower()
        ]
    if not matches:
        raise SystemExit("No suitable release asset found for " + key)
    selected = max(matches, key=lambda item: item["size"])
    if not selected["browser_download_url"].startswith("https://github.com/"):
        raise SystemExit("Unexpected release asset host for " + key)
    open(output, "w", encoding="utf-8").write(selected["browser_download_url"])
    print(key, release.get("tag_name"), selected["name"])
PY

curl --fail --location --retry 3 "$(cat "$BUILD/apktool.url")" -o "$TOOLS/apktool.jar"
curl --fail --location --retry 3 "$(cat "$BUILD/jadx.url")" -o "$BUILD/jadx.zip"
mkdir -p "$TOOLS/jadx"
unzip -q -o "$BUILD/jadx.zip" -d "$TOOLS/jadx"

echo "[5/5] Checking toolchain..."
java -jar "$TOOLS/apktool.jar" --version
"$ANDROID_HOME/build-tools/35.0.0/apksigner" version
"$ANDROID_HOME/build-tools/35.0.0/zipalign" -h >/dev/null 2>&1 || true
find "$TOOLS/jadx" -type f -path '*/bin/jadx' -print -quit | grep -q .
echo "Android toolchain bootstrap completed."
echo "ANDROID_HOME=$ANDROID_HOME"
echo "APKTOOL_JAR=$TOOLS/apktool.jar"
