# Fonctionnalités de l'OS Nexora

Nexora OS est un téléphone qui s'utilise dans le navigateur, avec un projet d'écran d'accueil Android natif. **Ce n'est pas un système d'exploitation complet.**

| Dossier | Contenu | État |
|---|---|---|
| `nexora-web` | Version web pour téléphone : Nexora AI vocale, Play Store, Nexora Net, réveils, contacts, compte, paramètres, configuration, code et visage | En cours, pas encore en ligne |
| `nexora-one` | Même version web avec un nouveau design en verre | Terminé, pas mis en ligne |
| `nexora` | Première version, pour ordinateur | Terminé |
| `nexora-os` | Launcher Android en Kotlin, serveur Nexora Cloud, fichiers AOSP | Voir `nexora-os/README.md` |
| `nexora-android` | Ancien essai d'app Android | Abandonné |
| `tests-web` | Tests Playwright de `nexora-web` | Demandent des fichiers à télécharger, voir plus bas |

## Lancer la version web

```bash
cd nexora-web && python3 -m http.server 8124
```

Puis ouvre http://localhost:8124. L'IA, la voix et le compte ont besoin de claude.ai ; le reste marche en local.

## Reste à faire sur `nexora-web`

- Tester l'enregistrement et le déverrouillage par le visage de bout en bout. Le modèle se charge et distingue les visages sur des photos de test.
- Vérifier le reste des écrans, puis mettre en ligne.

## Tests web

Ils utilisent `http://localhost:8124` et cherchent dans `tests-web/fa/` le paquet npm `@vladmandic/face-api@1.7.15` (`package/`) et des vidéos de visages (`v1.mjpeg`, `v2.mjpeg`).

`nexora-web/face.json` contient les modèles de `@vladmandic/face-api` (licence MIT).
