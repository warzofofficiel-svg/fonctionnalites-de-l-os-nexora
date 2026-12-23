#!/bin/bash
# Fabrique NexoraOS.apk avec les outils Android d'Ubuntu (aapt, dalvik-exchange, zipalign, apksigner).
set -e; cd "$(dirname "$0")"; J=/usr/lib/android-sdk/platforms/android-23/android.jar; rm -rf out assets; mkdir -p out/c assets
cp ../nexora-one/*.{js,css,html,woff2} assets/
export JAVA_TOOL_OPTIONS=
aapt package -f -0 arsc -M AndroidManifest.xml -S res -A assets -I $J -F out/a.apk
javac -nowarn -source 8 -target 8 -encoding UTF-8 -bootclasspath $J -cp $J -d out/c src/com/nexora/os/*.java stubs/android/webkit/*.java
rm -rf out/c/android; dalvik-exchange --dex --min-sdk-version=26 --output=out/classes.dex out/c
(cd out && aapt add a.apk classes.dex >/dev/null); zipalign -f -p 4 out/a.apk out/b.apk
[ -f nexora.keystore ] || keytool -genkeypair -keystore nexora.keystore -storepass "${NEXORA_KEY_PASS:?mot de passe de la clé}" -alias nexora -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Nexora OS" 2>/dev/null
apksigner sign --ks nexora.keystore --ks-pass env:NEXORA_KEY_PASS --out NexoraOS.apk out/b.apk; apksigner verify --verbose NexoraOS.apk | head -5; ls -la NexoraOS.apk
