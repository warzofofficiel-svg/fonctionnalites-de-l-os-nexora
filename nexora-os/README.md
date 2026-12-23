# NEXORA OS

Projet de système mobile basé sur Android (AOSP). **Ce n'est pas encore un système d'exploitation complet** : aujourd'hui, c'est un écran d'accueil natif, deux apps et un serveur cloud qui fonctionnent, plus une base de configuration pour la future ROM.

## Où en est chaque partie

| Partie | État |
|---|---|
| Launcher (accueil, widgets, recherche, gestes, centre de contrôle, notifications) | Écrit, testé en simulation. Pas encore essayé sur un vrai téléphone |
| NEXORA AI | Commandes vocales françaises comprises sur l'appareil, mot « Nexora » à l'accueil. Pas de conversation libre : les autres questions ouvrent le web |
| NEXORA Settings | Fait. Les réglages système ouvrent ceux d'Android |
| NEXORA Cloud (app et serveur) | Fait et testé ensemble. Serveur à héberger |
| Browser, Gallery, Files, Camera, Messages, Store | À faire |
| ROM AOSP | Fichiers préparés, **jamais compilés** |

## Dossiers

- `android/core` : thème, composants, fond vivant, client cloud. `android/launcher` : accueil, Settings, Cloud.
- `cloud` : serveur Kotlin/Ktor, base SQLite, fichiers chiffrés.
- `aosp` : produit `nexora_cf_x86_64`, réglages par défaut, animation de démarrage.
- `brand` : logo et script de l'animation.

## Android

Il faut un JDK 21 et le SDK Android 36 (Android Studio installe tout).

```bash
cd android
./gradlew :launcher:assembleRelease          # APK dans launcher/build/outputs/apk/release
./gradlew :launcher:installDebug             # installe sur un téléphone branché en USB
```

La clé de signature n'est pas dans le dépôt. Sans elle, l'APK de release n'est pas signé et ne s'installe pas. Pour en créer une :

```bash
export NEXORA_KEY_PASS='ton-mot-de-passe'
keytool -genkeypair -keystore android/dev.keystore -storepass "$NEXORA_KEY_PASS" -alias dev -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Nexora"
```

Garde la clé et le mot de passe : une mise à jour doit être signée avec la même clé.

## Cloud

```bash
cd cloud && ./gradlew installDist
export NEXORA_MASTER_KEY=$(openssl rand -base64 32)   # à garder : sans elle, les données sont perdues
build/install/nexora-cloud/bin/nexora-cloud           # http://127.0.0.1:8080
```

Le serveur parle en HTTP sur la machine locale. Pour l'ouvrir sur Internet, place devant lui un proxy HTTPS (Caddy, par exemple) et mets `NEXORA_TRUST_PROXY=1`. La version finale de l'app refuse le HTTP simple ; la version de développement l'accepte.

Autres réglages : `NEXORA_DATA`, `NEXORA_QUOTA_GB`, `HOST`, `PORT`. Sauvegarde : le dossier de données **et** la clé, séparément.

Sécurité en place : mots de passe PBKDF2 (600 000 tours), sessions courtes renouvelées avec détection de vol, essais limités, contenu chiffré en AES-256-GCM sur le disque. Limites : l'adresse e-mail n'est pas chiffrée, le serveur peut techniquement lire les données (ce n'est pas du bout en bout), et il n'y a encore ni double authentification, ni vérification d'e-mail, ni récupération de mot de passe.

## Tests

```bash
./test-all.sh     # cloud, puis launcher face au vrai serveur ; captures dans android/launcher/build/ecrans
```

## ROM AOSP

Il faut Linux, environ 400 Go de disque et 64 Go de mémoire. À faire sur une machine adaptée :

```bash
repo init -u https://android.googlesource.com/platform/manifest -b android16-release && repo sync -c -j8
(cd NEXORA && android/gradlew -p android :launcher:assembleRelease && aosp/import-apps.sh)
cp -r NEXORA/aosp/vendor/nexora vendor/nexora
source build/envsetup.sh && lunch nexora_cf_x86_64-trunk_staging-userdebug && m
launch_cvd        # démarre le téléphone virtuel Cuttlefish
```

Ces fichiers n'ont pas pu être compilés : il faudra sans doute ajuster des noms selon la version d'AOSP. Ne flashe rien sur un vrai téléphone avant que Cuttlefish démarre : cela efface les données et peut rendre l'appareil inutilisable.

Police : Geist (licence OFL, `android/core/GEIST-LICENSE.txt`).
