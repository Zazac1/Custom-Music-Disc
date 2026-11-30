# Deuxième lot de portages — 30 novembre 2026

Cette branche porte **Custom Music Disc 1.1.2 sur Fabric / Minecraft 1.21.1** depuis `fabric/26.3`, commit `2f4e908`. Les rapports `AUDIT-1.1.x.json`, `RELEASE-1.1.x.md` et `PUBLICATION-1.1.x.json` hérités restent des preuves historiques de la 26.3. Ils ne prouvent pas la publication de ce portage.

## Choix des cibles

L'export Custom Recipe fourni par le propriétaire couvre le 3 mai au 30 novembre 2026. Le classement additionne les téléchargements de toutes les versions du mod pour chaque couple Minecraft/chargeur explicitement présent dans le nom de version. Les lignes `Loader=Unknown` comptent lorsque ce nom identifie clairement la cible. Les 14 lignes à identifiant opaque, représentant 33 téléchargements, sont exclues. Le total se réconcilie : 8 998 téléchargements identifiés + 33 exclus = 9 031.

| Cible | Téléchargements | Traitement |
| --- | ---: | --- |
| Fabric 1.21.11 | 2 374 | Publié, branche `fabric/1.21.11` |
| Fabric 26.3 | 1 652 | Version principale existante |
| Fabric 26.2 | 1 083 | Publié, branche `fabric/26.2` |
| NeoForge 1.21.1 | 961 | Deuxième lot, branche `neoforge/1.21.1` |
| Fabric 1.21.1 | 871 | Deuxième lot, cette branche |
| Forge 1.20.1 | 696 | Autre portage de chargeur à prévoir |

Ce sont des téléchargements cumulés de Custom Recipe, pas des utilisateurs uniques ni une mesure directe de la demande pour Custom Music Disc. La période favorise aussi les versions disponibles plus longtemps. Calcul reproductible : `python validation/Analyze-VersionDemand.py <export.csv> --output validation/PORTING-PRIORITIES.json`. Le rapport conserve le SHA-256 de l'export, sans recopier les données privées dans le dépôt.

## Adaptations

- Même bibliothèque globale/par monde, fichiers de configuration, sauvegardes, partage ZIP et protocole multijoueur que la 1.1.2.
- Mappings officiels Mojang et variante remappante de Loom pour la version obfusquée 1.21.1. Le JAR distribué est remappé en intermediary. Voir la [documentation Fabric](https://docs.fabricmc.net/develop/porting/mappings/).
- Pont vers les anciennes signatures natives de clic, glissement, clavier et saisie. Les outils de peinture et Ctrl+Z/Ctrl+Y sont exercés par ces callbacks.
- Rendu des 256 pixels peints par `BlockEntityWithoutLevelRenderer` / Fabric `BuiltinItemRendererRegistry`, avec faces latérales, pixels transparents et données persistées sur l'objet. Minecraft 1.21.1 ne dispose pas des fournisseurs de teinte des versions modernes.
- Composants d'objets disponibles dès le bootstrap : l'aperçu fonctionne avant tout monde ou connexion.
- Événements d'inventaire, permissions, recettes au format objet `{ "item": "..." }`, textures et API de butin adaptés à la cible.
- L'en-tête des collections exportées indique la version Minecraft réellement chargée.
- Environnements de validation isolés pour les variantes avec et sans compagnons. La preuve distingue le SHA-256 du JAR distribué de celui du JAR remappé par Loom pour les essais de développement.
- Lanceur local basé sur les versions Minecraft/Gradle de la branche. La présence d'assets ne force plus un build hors ligne ; ce mode se choisit explicitement avec `-Offline`.

Compilation : Gradle 9.8.2 et Loom 1.19.6 exécutés sur JDK 25, avec une toolchain JDK 21 pour compiler le mod. Le jeu et le mod fonctionnent sur Java 21. Fabric Loader 0.19.5 / API 0.116.17+1.21.1 pour les essais seuls ; Loader 0.20.1 / API 0.116.17+1.21.1, Custom Recipe 1.5.3 et Custom Loot Tables 1.2.6 pour les essais avec compagnons. L'outillage est aligné sur les exigences du JAR Custom Loot Tables actuel.

## Vérifications actuelles

| Vérification | Résultat |
| --- | ---: |
| Tests unitaires | 51 / 51 |
| Serveur dédié : butin, mondes, persistance, corruption, formats futurs, codecs et limites | 92 / 92 |
| Deux clients natifs : droits, catalogue, audio, jukebox, import/export et récupération distante | 48 / 48 |
| Custom Loot Tables : ajout, remplacement et table vide | 15 / 15 |
| Peinture avant tout monde, sans puis avec les compagnons | 11 + 11 |
| Peinture avant connexion des deux clients | 2 / 2 |

Les deux captures vérifient aussi la présence des textes de boutons et le confinement de la croix dans son bouton. Rapport actuel : [PORTING-AUDIT.json](PORTING-AUDIT.json). Capture : [éditeur de peinture](../docs/images/port-painter.png).

Commandes depuis cette branche :

```powershell
./gradlew.bat build --no-watch-fs --console=plain
./validation/Prepare-DeepAudit.ps1
python validation/Run-DeepServerAudit.py core restart corrupt future legacy codec storage-bounds external-recovery null-placement null-table network
Copy-Item build/deep-server-project/qa-launch-candidate.json build/deep-server-project/qa-launch-paint-patched.json
python validation/Run-PaintRegression.py --phase patched
./validation/Prepare-DeepAudit.ps1 -Companions
python validation/Run-DeepServerAudit.py --variant companions clt-append clt-replace clt-empty
Copy-Item build/deep-server-companions-project/qa-launch-companions.json build/deep-server-companions-project/qa-launch-paint-companions.json
python validation/Run-PaintRegression.py --phase companions
python validation/Verify-Port.py
```

Le script de synthèse nécessite Pillow. Les scripts de test audio utilisent FFmpeg local pour produire leurs échantillons, sans le rendre obligatoire pour les joueurs. Exécuter les préparations Gradle avant les essais Minecraft : les fichiers de mappings peuvent être verrouillés sous Windows pendant une partie.

Portée : Windows, serveur local et deux clients séparés. Les tests ne couvrent pas tous les menus, systèmes, modpacks ou fichiers MP3 possibles. Le rapport est établi avant publication ; les identifiants de publication sont consignés séparément dans `PORTING-PUBLICATION.json`.
