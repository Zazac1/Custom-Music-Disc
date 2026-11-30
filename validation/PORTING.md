# Troisième lot de portages — 30 novembre 2026

Cette branche porte **Custom Music Disc 1.1.2 sur Forge / Minecraft 1.20.1** depuis `fabric/26.3`, commit `2f4e908`. Les rapports `AUDIT-1.1.x.json`, `RELEASE-1.1.x.md` et `PUBLICATION-1.1.x.json` hérités restent des preuves historiques de la 26.3. Ils ne prouvent pas la publication de ce portage.

## Choix des cibles

L'export Custom Recipe fourni par le propriétaire couvre le 3 mai au 30 novembre 2026. Le classement additionne les téléchargements de toutes les versions du mod pour chaque couple Minecraft/chargeur explicitement présent dans le nom de version. Les lignes `Loader=Unknown` comptent lorsque ce nom identifie clairement la cible. Les 14 lignes à identifiant opaque, représentant 33 téléchargements, sont exclues. Le total se réconcilie : 8 998 téléchargements identifiés + 33 exclus = 9 031.

| Cible | Téléchargements | Traitement |
| --- | ---: | --- |
| Fabric 1.21.11 | 2 374 | Publié, branche `fabric/1.21.11` |
| Fabric 26.3 | 1 652 | Version principale existante |
| Fabric 26.2 | 1 083 | Publié, branche `fabric/26.2` |
| NeoForge 1.21.1 | 961 | Publié, branche `neoforge/1.21.1` |
| Fabric 1.21.1 | 871 | Publié, branche `fabric/1.21.1` |
| Forge 1.20.1 | 696 | Troisième lot, cette branche |

Ce sont des téléchargements cumulés de Custom Recipe, pas des utilisateurs uniques ni une mesure directe de la demande pour Custom Music Disc. La période favorise aussi les versions disponibles plus longtemps. Calcul reproductible : `python validation/Analyze-VersionDemand.py <export.csv> --output validation/PORTING-PRIORITIES.json`. Le rapport conserve le SHA-256 de l'export, sans recopier les données privées dans le dépôt.

## Adaptations

- Branche `forge/1.20.1`, base du port NeoForge 1.21.1 `2a5a589`, lui-même issu de la 1.1.2 principale. Les anciens rapports restent historiques.
- Java 17, Forge 47.4.10, ForgeGradle 6.0.54 et Gradle 8.9 ; mêmes choix que les compagnons Forge correspondants.
- Registres différés, événements Forge, commandes et `SimpleChannel`. Les messages conservent leurs limites, leur validation et l'autorité du serveur. Référence : [SimpleImpl](https://docs.minecraftforge.net/en/1.20.1/networking/simpleimpl/).
- Remplacement des composants d'objets par le NBT, en conservant les identifiants, noms, descriptions et 256 pixels peints. `RecordItem` et le tag vanilla `music_discs` assurent la compatibilité du disque avec le jukebox et les entonnoirs ; les durées sont pilotées par l'audio réel.
- Peinture via `BlockEntityWithoutLevelRenderer` et `IClientItemExtensions`, avec transparence et faces latérales. Événements clavier/souris, défilement, infobulles, ressources et recette adaptés à 1.20.1 ; métadonnées de pack au format 15.
- Préparation du JSON des vraies ressources dans `LootDataType.deserialize`, méthode ajoutée par Forge, avant les overlays finaux. Ce point couvre aussi les datapacks et évite de réinjecter dans le décodage synthétique des pools de Custom Loot Tables.
- Fonction de quantité dédiée, bornée de 1 à 64 : le `set_count` vanilla de 1.20.1 réduit sinon les disques non empilables à un seul exemplaire. Le tirage pondéré reste unique, puis le moteur répartit la quantité en piles valides.
- Les helpers d'audit sont ajoutés au JAR transformé par ForgeGradle, jamais au paquet publié. Les SHA distinguent le JAR SRG distribué, le JAR transformé et le bundle de test ; toutes les classes de production transformées sont conservées octet pour octet.
- Le lanceur réutilise l'expansion de paramètres de `MinecraftRunTask.exec` de ForgeGradle. Les variables exportées se limitent à MOD_CLASSES et MCP_MAPPINGS. Les profils de test désactivent seulement l'écran d'accueil d'accessibilité dans leurs propres options.
- Essais compagnons : Custom Recipe 1.5.3 et Custom Loot Tables 1.2.6 ; Cloth Config 11.1.136 est ajouté uniquement aux clients, car Custom Recipe Forge le requiert.

## Vérifications actuelles

| Vérification | Résultat |
| --- | ---: |
| Tests unitaires | 51 / 51 |
| Serveur dédié : butin, mondes, persistance, corruption, formats futurs, codecs et limites | 95 / 95 |
| Deux clients natifs : droits, catalogue, audio, jukebox, import/export et récupération distante | 48 / 48 |
| Custom Loot Tables : ajout, remplacement et table vide | 15 / 15 |
| Peinture avant tout monde, sans puis avec les compagnons | 11 + 11 |
| Peinture avant connexion des deux clients | 2 / 2 |
| JAR distribué sur serveur Forge installé normalement : démarrage et arrêt | PASS |

Les deux captures vérifient aussi la présence des textes de boutons et le confinement de la croix dans son bouton. Rapport actuel : [PORTING-AUDIT.json](PORTING-AUDIT.json). Capture : [éditeur de peinture](../docs/images/port-painter.png).

Commandes depuis cette branche :

```powershell
./gradlew.bat build --console=plain
python validation/Prepare-ForgeAudit.py
python validation/Run-DeepServerAudit.py core restart corrupt future legacy codec storage-bounds external-recovery null-placement null-table network
Copy-Item build/deep-server-project/qa-launch-candidate.json build/deep-server-project/qa-launch-paint-patched.json
python validation/Run-PaintRegression.py --phase patched
python validation/Prepare-ForgeAudit.py --companions
python validation/Run-DeepServerAudit.py --variant companions clt-append clt-replace clt-empty
Copy-Item build/deep-server-companions-project/qa-launch-companions.json build/deep-server-companions-project/qa-launch-paint-companions.json
python validation/Run-PaintRegression.py --phase companions
python validation/Run-ForgeProductionSmoke.py
python validation/Verify-Port.py
```

Le script de synthèse nécessite Pillow. Les scripts de test audio utilisent FFmpeg local pour produire leurs échantillons, sans le rendre obligatoire pour les joueurs. Exécuter les préparations Gradle avant les essais Minecraft.

Portée : Windows, serveur local et deux clients séparés. Les tests ne couvrent pas tous les menus, systèmes, modpacks ou fichiers MP3 possibles. Le rapport est établi avant publication ; les identifiants de publication sont consignés séparément dans `PORTING-PUBLICATION.json`.
