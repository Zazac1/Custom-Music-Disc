# Portage Fabric 26.1.x — 2 décembre 2026

**Validation terminée le 2 décembre 2026 : 560 vérifications ciblées réussies**, plus les démarrages et arrêts du JAR propre sur trois serveurs installés normalement. Le même fichier dessert Minecraft 26.1, 26.1.1 et 26.1.2. La suite unitaire commune de 51 tests est comptée une seule fois.

| Minecraft | Serveur et réseau natifs | Modes CLT | Peinture | Aperçus avant connexion | Serveur installé |
| --- | ---: | ---: | ---: | ---: | --- |
| 26.1 | 92 + 48 | Non disponible | 22 | 2 | PASS |
| 26.1.1 | 92 + 48 | Non disponible | 22 | 2 | PASS |
| 26.1.2 | 92 + 48 | 15 | 22 | 2 | PASS |

Custom Recipe 1.5.4+26.1.x est testé sur les trois versions. Custom Loot Tables 1.2.6 déclare exactement 26.1.2 et aucune version du projet ne cible 26.1/26.1.1 dans les métadonnées consultées. Les modes ajout/remplacement/vide sont donc vérifiés sur 26.1.2. Le refus attendu du chargeur sur les deux anciennes versions représente deux contrôles supplémentaires, conservés avec les hashes de journaux. Aucun JAR, source ou champ de dépendance des compagnons n'a été modifié. Détails : `PORTING-COMPANION-AVAILABILITY.json`.

JAR `custommusicdisc-1.1.2+26.1.x.jar`, **878990 octets**, SHA-256 `9cbb93243cf042f33998a049f257c855d9d846b77c5afa5faadb9e0fa9361bcc`. Les rapports vérifient l'identité réelle de Minecraft dans chaque journal, le SHA de chaque lancement, les textes de boutons et le confinement de la croix. [Capture de peinture](../docs/images/port-painter.png).

Ce worktree `Fabric_26.1.x/`, branche `fabric/26.1.x`, dérive du port Fabric 26.2 `b6c046b`. Le produit reste Custom Music Disc 1.1.2 et la référence principale reste `fabric/26.3`.

## Périmètre

Rejoindre toutes les variantes de Custom Recipe, en conservant toutes les fonctions : bibliothèques globale et par monde, sauvegardes et récupération, partage ZIP avec audio, peinture, butin pondéré et multijoueur avec éditeur opérateur. La famille Fabric 26.1.x comprend 26.1, 26.1.1 et 26.1.2, comme le compagnon. Les 286 téléchargements de cette famille dans l'export Custom Recipe du 3 mai au 30 novembre 2026 motivent sa priorité ; ce ne sont pas des utilisateurs uniques ni une estimation de la demande du présent mod.

## Adaptations et références

- Fabric Loader 0.20.1, Fabric API 0.155.3+26.1.2, Loom 1.17.13, Gradle 9.5.1, Java 25. Les métadonnées officielles Minecraft requièrent Java 25 pour les trois versions ; la release officielle Fabric API annonce les trois versions également.
- La navigation des menus et l'écran courant utilisent les méthodes/champs de Minecraft 26.1, conformément aux sources actuelles de Custom Recipe `Fabric_26.1.x/` et Custom Loot Tables `Fabric_26.1.2/`. Les boutons, textes et conventions d'interaction restent ceux de la bibliothèque existante.
- LWJGL/TinyFD 3.4.1, GLFW et son natif, sans bibliothèque SDL de la 26.3. La ressource silencieuse garde un volume valide de 1 ; son contenu audio reste silencieux.
- Les environnements d'audit sont séparés par version et par présence des compagnons. Les canaux de contrôle des essais attendent réellement l'inventaire client avant le clic sur un disque vierge. Les fenêtres des deux clients sont placées côte à côte dans les seuls profils de QA.
- Les préparations Gradle des six profils sont terminées avant les jeux. Chaque lancement conserve un SHA-256 du JAR distribué et de sa copie de test ; aucun helper n'est inclus dans le JAR publié.

## Commandes

```powershell
./gradlew.bat build --console=plain
foreach ($mc in @('26.1.2','26.1','26.1.1')) {
    ./validation/Prepare-DeepAudit.ps1 -Minecraft $mc
    ./validation/Prepare-DeepAudit.ps1 -Minecraft $mc -Companions
    python validation/Run-FabricProductionSmoke.py --minecraft $mc
}
python validation/Run-PortMatrix.py
```

Pillow vérifie les captures ; FFmpeg local produit les échantillons des tests et reste facultatif pour les joueurs. Les rapports `PORTING-AUDIT-<version>.json` et la synthèse `PORTING-AUDIT.json` sont établis après tous les contrôles. `PORTING-PUBLICATION.json` sera créé seulement après vérification des téléchargements GitHub et Modrinth.

Portée : Windows, serveur local et deux clients séparés pour chaque version. Aucun test ne prétend couvrir tous les systèmes, menus, modpacks ou fichiers MP3 possibles.
