# OS Nexora

Un téléphone bleu et noir, avec son interface Nexo UI et l'assistant vocal Nexora AI. Il existe en deux versions : une version web, et un launcher Android.

**Ce n'est pas un système d'exploitation complet** : Nexora s'utilise par-dessus Android et n'efface rien sur ton téléphone.

## Installer

### Launcher Android (Android 10 ou plus)

1. Télécharge [**NEXORA-OS-0.1.apk**](https://github.com/warzofofficiel-svg/fonctionnalites-de-l-os-nexora/raw/main/installation/NEXORA-OS-0.1.apk).
2. Ouvre le fichier depuis tes téléchargements. Autorise la source si Android le demande, puis touche Installer.
3. Ouvre NEXORA Settings et touche « Utiliser NEXORA comme accueil ». Tu peux revenir en arrière au même endroit.

C'est une première version, pas encore essayée sur un vrai téléphone. Google Play Protect peut la bloquer : dans ce cas, utilise la version web.

### Version web

1. Ouvre https://warzofofficiel-svg.github.io/fonctionnalites-de-l-os-nexora/ dans Chrome, sur ton téléphone. Aucun compte n'est demandé.
2. Touche le menu ⋮, puis « Ajouter à l'écran d'accueil ».
3. Ouvre Nexora depuis son icône et suis la configuration.

### Le zip

[`Nexora-OS-installation.zip`](https://github.com/warzofofficiel-svg/fonctionnalites-de-l-os-nexora/raw/main/installation/Nexora-OS-installation.zip) contient l'APK, le guide et tous les fichiers de l'OS. La clé de signature n'y est pas.

## Contenu du dépôt

| Dossier | Contenu | État |
|---|---|---|
| `nexora-web` | Version web pour téléphone : Nexora AI vocale, météo, Play Store, Nexora Net, réveils, contacts, compte, paramètres, configuration, code et visage | En ligne |
| `nexora-one` | Même version web avec un nouveau design en verre | Terminé, pas mis en ligne |
| `nexora` | Première version, pour ordinateur | Terminé |
| `nexora-os` | Launcher Android en Kotlin, serveur Nexora Cloud, fichiers AOSP | Voir `nexora-os/README.md` |
| `nexora-android` | Ancien essai d'app Android | Abandonné |
| `tests-web` | Tests Playwright de `nexora-web` | Demandent des fichiers à télécharger, voir plus bas |

## Lancer la version web

```bash
cd nexora-web && python3 -m http.server 8124
```

Puis ouvre http://localhost:8124. La branche `gh-pages` contient une copie de `nexora-web` pour GitHub Pages.

## Limites

- Nexora AI commande le téléphone, donne la météo (Open-Meteo) et répond avec Wikipédia. Ce n'est pas une IA de conversation libre.
- Le compte et les données restent sur le téléphone. Un fichier de sauvegarde permet de les emmener ailleurs.
- Le réveil sonne seulement si Nexora est ouvert à l'écran.
- Un site ne peut pas lire la carte SIM : les contacts s'importent avec un fichier `.vcf`.
- Le Play Store et les sites web s'ouvrent en dehors de Nexora.
- Le visage peut être trompé par une photo. Le code est plus sûr.

## Tests web

Ils utilisent `http://localhost:8124` et cherchent dans `tests-web/fa/` le paquet npm `@vladmandic/face-api@1.7.15` (`package/`) et des vidéos de visages (`v1.mjpeg`, `v2.mjpeg`).

`nexora-web/face.json` contient les modèles de `@vladmandic/face-api` (licence MIT).
