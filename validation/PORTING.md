# Port NeoForge 26.3 — 2 décembre 2026

Branche `neoforge/26.3`, depuis la référence principale Fabric 26.3 `d3262da` (Custom Music Disc 1.1.2). Les anciens rapports AUDIT, RELEASE et PUBLICATION hérités concernent Fabric 26.3 et restent historiques.

## Portée

Version `1.1.2+26.3-neoforge`, Java 25, NeoForge 26.3.0.98 minimum, NeoGradle 7.1.39 et Gradle 9.2.1, comme les compagnons NeoForge 26.3. Référence : https://docs.neoforged.net/toolchain/docs/plugins/ng/.

Les API communes et les menus sont repris de la version principale 26.3. Intégration native NeoForge : registres différés avec identifiants d'objets explicites, événements de cycle de vie, canaux réseau bornés optionnels, configuration dans l'écran Mods et événement ItemTintSources pour la peinture. Les actions graphiques des paquets restent isolées côté client. L'injection du butin précède l'overlay de Custom Loot Tables par la priorité HIGH, tout en conservant les nouveaux fournisseurs numériques et composants 26.3.

Les références actuelles Custom Recipe et Custom Loot Tables NeoForge 26.3 ont été consultées pour l'outillage, la présentation, les raccourcis, le réseau, les mondes, les confirmations et le butin. Aucun Fabric API ni Mod Menu requis par cette version.

## Validation

Le rapport `PORTING-AUDIT.json`, une fois généré, concerne le paquet final de cette branche. Les scripts préparent un bundle isolé en conservant chaque classe de production octet pour octet ; seuls des auxiliaires, des ressources de test et la déclaration du mod de test sont ajoutés. Le classpath et l'environnement de lancement excluent les sorties du projet principal : les classes de production proviennent du JAR, pas de Gradle. Seule la variable de lancement MCP_MAPPINGS est exportée si nécessaire, jamais l'environnement Windows complet.

Commandes, avec JAVA_HOME pointant sur JDK 25 :

```powershell
python validation/Prepare-NeoAudit.py
python validation/Run-DeepServerAudit.py core restart corrupt future legacy codec storage-bounds external-recovery null-placement null-table network
python validation/Run-PaintRegression.py --phase patched
python validation/Prepare-NeoAudit.py --companions
python validation/Run-DeepServerAudit.py --variant companions clt-append clt-replace clt-empty
python validation/Run-PaintRegression.py --phase companions
python validation/Run-NeoProductionSmoke.py
python validation/Verify-Port.py
```

Le plan comprend 51 tests unitaires, 155 contrôles serveur/réseau/compagnons, 24 contrôles de peinture à froid et 2 aperçus avant connexion, soit 232 contrôles. Les résultats acquis sont ceux du rapport généré sur le paquet final.

La portée est Windows/localhost avec deux clients natifs, complétée par un serveur NeoForge installé normalement exécutant le JAR propre. Ce n'est pas une certification de tous les systèmes, menus, modpacks ou MP3. Les résultats actuels et identifiants de publication sont enregistrés séparément ; aucune ancienne preuve n'est considérée comme un résultat de ce port.

## Points révélés par les essais du 2 décembre

L'ancienne surcharge NeoForge à trois paramètres de `playBidirectional` ne fournit plus de traitement client en 26.3 : les deux directions sont déclarées explicitement. Les composants de peinture sont enregistrés via `RegisterColorHandlersEvent.ItemTintSources`. Le son placeholder reste silencieux mais utilise un volume positif valide.

Les sélecteurs d'archives embarquent TinyFD 3.4.3 et ses bibliothèques natives pour les six plateformes précédemment distribuées avec Fabric. Le cœur LWJGL de Minecraft n'est pas réembarqué. Les notices BSD et Zlib sont dans le JAR et le dépôt. Chaque lancement à froid vérifie que la classe TinyFD provient du même JAR que le mod et appelle une fonction native sans ouvrir de boîte de dialogue.

Le contrôle natif du sélecteur attend la réception réelle du disque vierge dans l'inventaire client avant le clic : les commandes de test locales pouvaient arriver avant le paquet d'inventaire. Ce correctif concerne le banc d'essai. Le sélecteur conserve le callback NeoForge utilisé par le port 1.21.1. Les deux fenêtres SDL du test réseau sont placées côte à côte dans les seuls profils de test.

Lors du démarrage sur Windows, les journaux du chargeur peuvent inclure des sondes Netty kqueue/epoll non disponibles sur cette plateforme et des exceptions de l'appender DebugFile. Les résultats d'initialisation, connexion et sauvegarde sont contrôlés séparément ; aucune absence totale d'avertissements du chargeur n'est revendiquée.

## Résultats acquis le 2 décembre 2026

Les 232 contrôles ciblés passent sur le JAR final, SHA-256 `7d5e649a2d9bcd22d9a002f23a4af72203d4b1bb118b58f0e809bae0937c836f` : 51 unitaires, 155 serveur/réseau/compagnons, 24 peinture à froid et 2 aperçus avant connexion. Le serveur installé normalement passe aussi, hors de ce total. Les deux captures contrôlent les libellés et la croix ; le contrôle suit la composante rouge de la croix dans son bouton pour ne pas confondre les couleurs du panorama 26.3 avec une icône débordante.
