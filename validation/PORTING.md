# Portage Fabric 1.20.1 — 2 décembre 2026

Cette branche porte **Custom Music Disc 1.1.2 sur Fabric / Minecraft 1.20.1**. La référence fonctionnelle principale reste `fabric/26.3`. La base Minecraft 1.20.1 vient du port Forge validé `d3dc50bb8dd47405f4c1db9687f038e89fea3a98` ; la nouvelle branche a été créée depuis sa documentation de publication `fbe1106`.

## Priorité et références

Fabric 1.20.1 représente **305 téléchargements** dans l'export Custom Recipe du 3 mai au 30 novembre 2026, après les sept variantes déjà publiées. Il s'agit de téléchargements cumulés, pas d'utilisateurs uniques ni d'une estimation de la demande de Custom Music Disc. Le calcul et le SHA-256 du CSV privé restent dans `PORTING-PRIORITIES.json` ; le CSV n'est pas publié.

Les intégrations ont été comparées aux sources actuelles de Custom Recipe et Custom Loot Tables dans leurs projets `Fabric_1.20.1/` : cycle de vie des mondes, sauvegardes, menus, canaux réseau et injection du butin. Les anciens rapports `AUDIT-1.1.x`, `RELEASE-1.1.x` et `PUBLICATION-1.1.x` hérités concernent leurs versions 26.3 et restent historiques.

## Adaptations

- Branche `fabric/1.20.1`. Fabric Loader 0.20.1, Fabric API 0.92.9+1.20.1, Loom 1.19.6, Gradle 9.8.2. Gradle tourne sur JDK 25 ; compilation et jeux sur Java 17. Mod Menu 7.2.2 reste facultatif.
- Registres, événements et commandes Fabric. Les anciens canaux 1.20.1 encodent les mêmes messages bornés, décodés avant leur traitement sur le thread du jeu. Les classes clientes restent séparées de l'initialisation du serveur dédié.
- NBT des objets, texture peinte de 256 pixels, recette au format 1.20.1, tag vanilla `music_discs`, insertion dans les jukebox et les entonnoirs. Les identifiants internes et chemins de configuration restent compatibles.
- Rendu natif via `BuiltinItemRendererRegistry` et `BlockEntityWithoutLevelRenderer`, avec transparence et faces latérales. Les boutons conservent leurs dimensions ; le petit bouton de bibliothèque est construit directement à 16 pixels de hauteur.
- Le premier essai a trouvé qu'un callback Fabric MODIFY réajoutait un disque après le remplacement d'une table par Custom Loot Tables. L'injection finale prépare le JSON des vraies ressources dans `LootDataType.deserialize`, avant les overlays Fabric. Les modes ajout, remplacement et vide sont vérifiés en jeu ; le décodage synthétique des pools du compagnon n'est pas réinjecté.
- La fonction de quantité dédiée conserve des tirages de 1 à 64 disques non empilables. Le tirage pondéré reste unique, puis Minecraft répartit les objets en piles valides.
- Les scripts d'audit chargent le JAR distribué remappé par Loom, jamais les classes de production du projet. Chaque lancement conserve son SHA-256 et une copie immuable ; les helpers restent dans une source de test séparée, absente du JAR publié.

## Validation du JAR publié

| Vérification | Résultat |
| --- | ---: |
| Tests unitaires | 51 / 51 |
| Serveur dédié : butin, mondes, persistance, corruption, formats futurs, codecs et limites | 95 / 95 |
| Deux clients natifs : droits, catalogue, audio, jukebox, import/export et récupération distante | 48 / 48 |
| Custom Loot Tables : ajout, remplacement et table vide | 15 / 15 |
| Peinture avant tout monde, sans puis avec les compagnons | 11 + 11 |
| Peinture avant connexion des deux clients | 2 / 2 |
| JAR distribué sur serveur Fabric installé normalement : démarrage et arrêt | PASS |

**233 vérifications ciblées** réussies, plus le démarrage et l'arrêt du serveur installé normalement. Les compagnons testés sont Custom Recipe 1.5.4+1.20.1 et Custom Loot Tables 1.2.6+1.20.1. Les captures vérifient les textes de boutons et le confinement de la croix dans son bouton. Rapport : [PORTING-AUDIT.json](PORTING-AUDIT.json). Capture : [éditeur de peinture](../docs/images/port-painter.png).

Commandes depuis cette branche, après avoir sélectionné JDK 25 pour Gradle :

```powershell
./gradlew.bat build --console=plain
./validation/Prepare-DeepAudit.ps1
./validation/Prepare-DeepAudit.ps1 -Companions
Copy-Item build/deep-server-project/qa-launch-candidate.json build/deep-server-project/qa-launch-paint-patched.json
Copy-Item build/deep-server-companions-project/qa-launch-companions.json build/deep-server-companions-project/qa-launch-paint-companions.json
python validation/Run-DeepServerAudit.py core restart corrupt future legacy codec storage-bounds external-recovery null-placement null-table network
python validation/Run-DeepServerAudit.py --variant companions clt-append clt-replace clt-empty
python validation/Run-PaintRegression.py --phase patched
python validation/Run-PaintRegression.py --phase companions
python validation/Run-FabricProductionSmoke.py
python validation/Verify-Port.py
```

Préparer les deux classpaths avant de lancer les clients Windows. Pillow sert à vérifier les captures. Les tests produisent leurs échantillons avec FFmpeg local ; FFmpeg reste facultatif pour les joueurs.

Portée : Windows, serveur local et deux clients séparés. Ces essais ne couvrent pas tous les menus, systèmes, modpacks ou fichiers MP3 possibles. Le rapport est établi avant publication ; les identifiants vérifiés sont consignés ensuite dans `PORTING-PUBLICATION.json`.
