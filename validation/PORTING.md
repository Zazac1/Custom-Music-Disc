# Port NeoForge 1.21.11 — 2 décembre 2026

Custom Music Disc **1.1.2+1.21.11-neoforge** conserve toutes les fonctions de la version principale : bibliothèques globale/par monde, peinture, MP3 et jukebox, butin pondéré, éditeur opérateur et synchronisation multijoueur, sauvegardes, récupération et partage ZIP.

La branche `neoforge/1.21.11` dérive de NeoForge 26.3 `2b5005c`, en réutilisant les adaptations Minecraft du port Fabric 1.21.11 validé `c6903f2`. Les rapports hérités AUDIT/RELEASE/PUBLICATION 1.1.x décrivent leurs versions 26.3 et restent historiques.

## Adaptations

- Java 21, NeoForge 21.11.45 minimum, NeoGradle 7.1.38, Gradle 8.14.3, comme les compagnons NeoForge_1.21.11. Source des menus et interactions comparée aux compagnons correspondants.
- GuiGraphics, champs/écrans et entrées de 1.21.11, son natif via `resolve`, fournisseurs numériques du butin directs et valeurs d'objets disponibles au bootstrap. Le tint est enregistré avec l'événement NeoForge ; aucune modification d'un registre privé.
- Logo déclaré avec `logoFile` dans le TOML. Les boutons conservent le logo et les positions de la bibliothèque existante.
- Sélecteur de fichiers via GLFW et TinyFD 3.3.3 fourni par Minecraft. Aucune classe LWJGL ou DLL réembarquée. Un contrôle à froid appelle une fonction native et vérifie que la bibliothèque du jeu et sa version correspondent, sans ouvrir de dialogue.
- Les paquets gardent leurs codecs bornés et l'autorité du serveur. Les bibliothèques/configurations et protections de sauvegarde sont conservées.

## Validation

| Vérification | Résultat |
| --- | ---: |
| Tests unitaires | 51 / 51 |
| Serveur : mondes, butin, persistance, corruption, formats futurs, codecs et limites | 92 / 92 |
| Deux clients : permissions, catalogue, audio, jukebox, édition, partage et récupération | 48 / 48 |
| Custom Loot Tables : ajout, remplacement, vide | 15 / 15 |
| Peinture à froid et liaison du sélecteur natif | 12 + 12 |
| Aperçus avant connexion | 2 / 2 |
| JAR propre sur serveur installé normalement : démarrage, sauvegarde et arrêt | PASS |

**232 contrôles ciblés** passent, plus le serveur installé normalement. Compagnons testés : Custom Recipe 1.5.4+1.21.11 et Custom Loot Tables 1.2.6+1.21.11, JAR locaux inchangés. Les captures vérifient les textes de boutons et le confinement de la croix. [Rapport](PORTING-AUDIT.json), [capture](../docs/images/port-painter.png).

JAR `custommusicdisc-1.1.2+1.21.11-neoforge.jar`, **511177 octets**, SHA-256 `b4a807035b0ae2143937535aa37b6e708fe5bc11e1f016f717c0389c98961e37`. Le bundle de test ajoute seulement les helpers, en conservant les **162 classes** du JAR propre octet pour octet. Chaque lancement fige son artifact et son SHA ; les anciennes preuves des paquets intermédiaires ne sont pas réutilisées.

```powershell
./gradlew.bat build compileDeepAuditJava --console=plain
python validation/Prepare-NeoAudit.py
python validation/Prepare-NeoAudit.py --companions
python validation/Run-DeepServerAudit.py core restart corrupt future legacy codec storage-bounds external-recovery null-placement null-table network
python validation/Run-DeepServerAudit.py --variant companions clt-append clt-replace clt-empty
python validation/Run-PaintRegression.py --phase patched
python validation/Run-PaintRegression.py --phase companions
python validation/Run-NeoProductionSmoke.py
python validation/Verify-Port.py
```

Préparer les classpaths avant les clients. Les profils de QA restent isolés sur localhost. Pillow sert aux captures et FFmpeg local produit les échantillons ; FFmpeg reste facultatif pour les joueurs. Les chemins JDK/compagnons correspondent à ce poste. Portée Windows/localhost, pas tous les systèmes, menus, modpacks ou MP3. Le reçu séparé `PORTING-PUBLICATION.json` sera créé après vérification des téléchargements des deux plateformes.
