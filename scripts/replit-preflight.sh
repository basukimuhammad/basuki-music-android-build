#!/usr/bin/env bash
set -euo pipefail

echo "Basuki Music Android reconstruction workspace"
echo "This step only checks the Linux workspace; it does not change the APK."

printf '\nJava:\n'
java -version 2>&1 | head -n 3

printf '\nRequired commands:\n'
for command in java javac curl unzip zip git python3 openssl; do
  if command -v "$command" >/dev/null 2>&1; then
    printf '  OK  %s\n' "$command"
  else
    printf '  MISSING  %s\n' "$command"
  fi
done

printf '\nRepository:\n'
git status --short --branch 2>/dev/null || true

printf '\nInput APK:\n'
if [[ -s "input/Basuki_Music_v11.apk" ]]; then
  sha256sum "input/Basuki_Music_v11.apk"
  stat -c 'Size: %s bytes' "input/Basuki_Music_v11.apk"
else
  echo "input/Basuki_Music_v11.apk is not present in this workspace yet."
fi

echo
echo "Preflight complete. No signing key or password was accessed."
