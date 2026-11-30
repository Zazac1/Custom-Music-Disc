# Deuxième lot de portages — 30 novembre 2026

Cette branche porte **Custom Music Disc 1.1.2 sur NeoForge / Minecraft 1.21.1** depuis `fabric/26.3`, commit `2f4e908`. Les rapports `AUDIT-1.1.x.json`, `RELEASE-1.1.x.md` et `PUBLICATION-1.1.x.json` hérités restent des preuves historiques de la 26.3. Ils ne prouvent pas la publication de ce portage.

## Choix des cibles

L'export Custom Recipe fourni par le propriétaire couvre le 3 mai au 30 novembre 2026. Le classement additionne les téléchargements de toutes les versions du mod pour chaque couple Minecraft/chargeur explicitement présent dans le nom de version. Les lignes `Loader=Unknown` comptent lorsque ce nom identifie clairement la cible. Les 14 lignes à identifiant opaque, représentant 33 téléchargements, sont exclues. Le total se réconcilie : 8 998 téléchargements identifiés + 33 exclus = 9 031.

| Cible | Téléchargements | Traitement |
| --- | ---: | --- |
| Fabric 1.21.11 | 2 374 | Publié, branche `fabric/1.21.11` |
| Fabric 26.3 | 1 652 | Version principale existante |
| Fabric 26.2 | 1 083 | Publié, branche `fabric/26.2` |
| NeoForge 1.21.1 | 961 | Deuxième lot, cette branche |
| Fabric 1.21.1 | 871 | Deuxième lot, branche `fabric/1.21.1` |
| Forge 1.20.1 | 696 | Autre portage de chargeur à prévoir |

Ce sont des téléchargements cumulés de Custom Recipe, pas des utilisateurs uniques ni une mesure directe de la demande pour Custom Music Disc. La période favorise aussi les versions disponibles plus longtemps. Calcul reproductible : `python validation/Analyze-VersionDemand.py <export.csv> --output validation/PORTING-PRIORITIES.json`. Le rapport conserve le SHA-256 de l'export, sans recopier les données privées dans le dépôt.

## Adaptations

- Même bibliothèque globale/par monde, fichiers de configuration, sauvegardes, partage ZIP et protocole multijoueur que la 1.1.2.
- API natives NeoForge : registres différés pour les objets, événements serveur et inventaire créatif, `RegisterCommandsEvent`, `RegisterPayloadHandlersEvent` et `PacketDistributor`. Les codecs et contrôles d'autorité restent ceux de la 1.1.2.
- Actions réseau côté client isolées pour que le serveur dédié ne charge aucune classe graphique.
- La ressource sonore silencieuse utilise un volume strictement positif, comme requis par Minecraft 1.21.1.
- Création des objets dans les fournisseurs du registre différé, après découverte d'un gel du registre au premier essai de démarrage.
- L'éditeur s'ouvre depuis l'entrée de configuration native de l'écran Mods. Les raccourcis titre/pause conservent les écarts des compagnons NeoForge.
- Pont vers les signatures d'entrée Minecraft 1.21.1. La peinture est rendue par `BlockEntityWithoutLevelRenderer` via `RegisterClientExtensionsEvent`, avec pixels transparents et faces latérales.
- Injection du butin via `LootTableLoadEvent` en priorité HIGH, avant le traitement normal de Custom Loot Tables : ses modes remplacement et vide gardent leur effet final.
- Recettes, permissions, textures et en-têtes d'archives adaptés à la version 1.21.1.
- Java 21, NeoForge 21.1.235, NeoGradle 7.1.38 et Gradle 8.14.3. Référence d'outillage : [NeoGradle](https://docs.neoforged.net/toolchain/docs/plugins/ng/).
- Les essais utilisent un JAR d'instrumentation isolé : les classes de production sont copiées du paquet final sans aucune modification ; seules les classes auxiliaires et la déclaration du second mod de test sont ajoutées. La préparation et chaque lancement vérifient les octets des classes et les SHA. Le JAR publié ne contient aucun auxiliaire de test.
- Le lanceur de validation exporte les paramètres JVM complets de NeoGradle, dont les options de modules. Seules les variables de lancement `MOD_CLASSES` et `MCP_MAPPINGS` sont exportées, jamais l'environnement Windows complet.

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
./gradlew.bat build --console=plain
python validation/Prepare-NeoAudit.py
python validation/Run-DeepServerAudit.py core restart corrupt future legacy codec storage-bounds external-recovery null-placement null-table network
Copy-Item build/deep-server-project/qa-launch-candidate.json build/deep-server-project/qa-launch-paint-patched.json
python validation/Run-PaintRegression.py --phase patched
python validation/Prepare-NeoAudit.py --companions
python validation/Run-DeepServerAudit.py --variant companions clt-append clt-replace clt-empty
Copy-Item build/deep-server-companions-project/qa-launch-companions.json build/deep-server-companions-project/qa-launch-paint-companions.json
python validation/Run-PaintRegression.py --phase companions
python validation/Verify-Port.py
```

Le script de synthèse nécessite Pillow. Les scripts de test audio utilisent FFmpeg local pour produire leurs échantillons, sans le rendre obligatoire pour les joueurs. Exécuter les préparations Gradle avant les essais Minecraft.

Portée : Windows, serveur local et deux clients séparés. Les tests ne couvrent pas tous les menus, systèmes, modpacks ou fichiers MP3 possibles. Le rapport est établi avant publication ; les identifiants de publication sont consignés séparément dans `PORTING-PUBLICATION.json`.
