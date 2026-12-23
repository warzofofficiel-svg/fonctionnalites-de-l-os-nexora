#!/bin/bash
# Copie l'APK du launcher, compilé par Gradle, vers l'arbre AOSP.
set -e; cd "$(dirname "$0")/.."
cp android/launcher/build/outputs/apk/release/launcher-release.apk aosp/vendor/nexora/apps/NexoraLauncher.apk
echo "Copié. Place maintenant aosp/vendor/nexora dans vendor/nexora de ton arbre AOSP."
