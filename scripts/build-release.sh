#!/usr/bin/env bash
# Build rilis Basuki Music: HTML terenkripsi (.bsk) -> bongkar -> patch -> build -> dex -> zipalign -> sign -> verifikasi.
# Aman diulang: selalu mulai dari APK sumber yang bersih (work/rel), bukan dari work/apktool.
set -euo pipefail
cd "$(dirname "$0")/.."

APK_IN="input/Basuki_Music_v11.apk"
NEW_VCODE="${NEW_VCODE:-12}"
NEW_VNAME="${NEW_VNAME:-2.1.1}"
KS="${KS:-$HOME/keys/release.jks}"
EXPECT_FP="E2:6A:BE:3B:51:35:37:9A:A8:2E:D2:A5:AD:DC:6B:DF:BA:82:B8:9B:2D:A6:80:A4:61:5B:37:63:6B:86:26:55"
: "${ANDROID_HOME:?ANDROID_HOME kosong. Jalankan dulu: source ~/.bashrc}"
BT="$ANDROID_HOME/build-tools/35.0.0"
AJAR="$ANDROID_HOME/platforms/android-35/android.jar"
OUT=build; W=work/rel
SEC=patch/src/com/alya/music/security; AND=patch/android/com/alya/music/security

for f in "$APK_IN" "$AJAR" "$BT/d8" "$BT/zipalign" "$BT/apksigner" "$BT/aapt" .tools/apktool.jar "$AND/HtmlSource.java"; do
  [ -e "$f" ] || { echo "HILANG: $f"; exit 1; }
done
grep -qxF 'build/' .gitignore 2>/dev/null || echo 'build/' >> .gitignore

echo "[1/7] membuat index.bsk dan player.bsk dari HTML di APK sumber"
rm -rf "$OUT" "$W"; mkdir -p "$OUT/tools" "$OUT/bsk" "$OUT/cls" "$OUT/dex"
javac -d "$OUT/tools" $SEC/*.java
java -cp "$OUT/tools" com.alya.music.security.BuildEncryptedHtmlFromApk "$APK_IN" "$OUT/bsk"
[ -s "$OUT/bsk/index.bsk" ] && [ -s "$OUT/bsk/player.bsk" ] || { echo "GAGAL: .bsk tidak terbentuk"; exit 1; }

echo "[2/7] membongkar APK sumber ke $W"
java -jar .tools/apktool.jar d "$APK_IN" -o "$W" -f > "$OUT/apktool-d.log" 2>&1 || { tail -n 20 "$OUT/apktool-d.log"; exit 1; }

echo "[3/7] HTML polos dibuang dari assets, diganti .bsk"
rm -f "$W/assets/index.html" "$W/assets/player.html"
cp "$OUT/bsk/index.bsk" "$OUT/bsk/player.bsk" "$W/assets/"

echo "[4/7] menyambung AlyaServer ke HtmlSource (smali)"
cat > "$OUT/patch_smali.py" <<'PYEOF'
import re, sys
p = sys.argv[1]
s = open(p, encoding='utf-8').read()
if 'security/HtmlSource' in s:
    sys.exit('SUDAH DIPATCH: ' + p)
m = re.search(r'\.method private constructor <init>\(Landroid/content/Context;I\)V.*?\.end method', s, re.S)
assert m, 'konstruktor AlyaServer tidak ketemu'
blk = m.group(0)
assert blk.count('return-void') == 1, 'return-void konstruktor tidak unik'
s = s.replace(blk, blk.replace('    return-void',
    '    invoke-static {p1}, Lcom/alya/music/security/HtmlSource;->init(Landroid/content/Context;)V\n\n    return-void'))
m = re.search(r'\.method private asset\(Ljava/lang/String;Ljava/lang/String;\).*?\.end method', s, re.S)
assert m, 'method asset() tidak ketemu'
blk = m.group(0)
old = 'invoke-virtual {v1, p1}, Landroid/content/res/AssetManager;->open(Ljava/lang/String;)Ljava/io/InputStream;'
assert blk.count(old) == 1, 'panggilan AssetManager.open di asset() tidak unik'
s = s.replace(blk, blk.replace(old, 'invoke-static {v1, p1}, Lcom/alya/music/security/HtmlSource;->open(Landroid/content/res/AssetManager;Ljava/lang/String;)Ljava/io/InputStream;'))
open(p, 'w', encoding='utf-8').write(s)
print('smali dipatch: konstruktor + asset()')
PYEOF
N=$(find "$W" -name AlyaServer.smali | wc -l)
[ "$N" = 1 ] || { echo "AlyaServer.smali ditemukan $N kali, seharusnya 1"; exit 1; }
python3 "$OUT/patch_smali.py" "$(find "$W" -name AlyaServer.smali)"

echo "[5/7] debuggable=false dan versi $NEW_VNAME ($NEW_VCODE)"
sed -i 's/android:debuggable="true"/android:debuggable="false"/' "$W/AndroidManifest.xml"
sed -i -E "s/^( *)versionCode: .*/\1versionCode: $NEW_VCODE/; s/^( *)versionName: .*/\1versionName: $NEW_VNAME/" "$W/apktool.yml"
grep -n -E "versionCode|versionName" "$W/apktool.yml"

echo "[6/7] build APK, kompilasi kelas enkripsi jadi dex, sisipkan, zipalign"
java -jar .tools/apktool.jar b "$W" -o "$OUT/base.apk" > "$OUT/apktool-b.log" 2>&1 || { tail -n 25 "$OUT/apktool-b.log"; exit 1; }
javac --release 8 -cp "$AJAR" -d "$OUT/cls" $SEC/EncryptedAssetCodec.java $SEC/AssetKeyMaterial.java $AND/*.java
"$BT/d8" --release --min-api 24 --lib "$AJAR" --output "$OUT/dex" $(find "$OUT/cls" -name '*.class')
python3 - "$OUT/base.apk" "$OUT/dex/classes.dex" <<'PY2'
import re, sys, zipfile
apk, dex = sys.argv[1], sys.argv[2]
z = zipfile.ZipFile(apk, 'a', zipfile.ZIP_DEFLATED)
nums = [int(re.match(r'classes(\d*)\.dex$', n).group(1) or 1) for n in z.namelist() if re.match(r'classes(\d*)\.dex$', n)]
name = 'classes%d.dex' % (max(nums) + 1)
z.write(dex, name); z.close()
print('ditambahkan:', name)
PY2
"$BT/zipalign" -p -f 4 "$OUT/base.apk" "$OUT/aligned.apk"

echo "--- isi APK (harus ada .bsk dan dex baru, TIDAK boleh ada index.html / player.html) ---"
unzip -Z1 "$OUT/aligned.apk" | grep -E '^(classes[0-9]*\.dex|assets/(index|player)\.(html|bsk))$' || true
if unzip -Z1 "$OUT/aligned.apk" | grep -qE '^assets/(index|player)\.html$'; then echo "GAGAL: HTML polos masih ada di APK"; exit 1; fi
"$BT/aapt" dump badging "$OUT/aligned.apk" | grep -E "^package:|^sdkVersion|^targetSdkVersion|application-debuggable" || true

FINAL="$OUT/Basuki_Music_v${NEW_VCODE}.apk"
if [ ! -f "$KS" ]; then
  echo
  echo "[7/7] BELUM DITANDATANGANI: keystore tidak ada di $KS"
  echo "APK sementara: $OUT/aligned.apk  (JANGAN dipasang, belum bertanda tangan)"
  exit 0
fi
echo "[7/7] menandatangani dengan keystore rilis lama"
read -rp "Alias kunci di keystore: " ALIAS
"$BT/apksigner" sign --ks-type PKCS12 --ks "$KS" --ks-key-alias "$ALIAS" --out "$FINAL" "$OUT/aligned.apk"
"$BT/apksigner" verify --verbose --print-certs "$FINAL" > "$OUT/verify.txt"
grep -E "Verifies|v1 scheme|v2 scheme|v3 scheme|SHA-256" "$OUT/verify.txt" | head -n 8
GOT=$(grep -m1 'certificate SHA-256 digest' "$OUT/verify.txt" | sed 's/.*: //' | tr -d ':' | tr 'A-F' 'a-f')
WANT=$(echo "$EXPECT_FP" | tr -d ':' | tr 'A-F' 'a-f')
if [ "$GOT" = "$WANT" ]; then echo "SERTIFIKAT COCOK dengan rilis lama"; else rm -f "$FINAL"; echo "SERTIFIKAT BEDA. APK dihapus, JANGAN dipasang."; exit 1; fi
"$BT/zipalign" -c -v 4 "$FINAL" | tail -n 1
echo "SELESAI: $FINAL  (belum terbukti sampai dipasang dan dites di HP)"
