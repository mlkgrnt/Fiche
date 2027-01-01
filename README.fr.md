# Fiche

[![License: GPL-3.0](https://img.shields.io/badge/License-GPL--3.0-blue.svg)](LICENSE)
[![Icon license: CC BY-SA 4.0](https://img.shields.io/badge/icon_license-CC_BY--SA_4.0-orange.svg)](docs/icon/LICENSE)
[![](https://img.shields.io/badge/powered_by-dsh-4D6BFE?style=flat-square&logo=deepseek&logoColor=white)](https://github.com/deepseek-ai/deepseek-harness)
[![CI](https://github.com/mlkgrnt/Fiche/actions/workflows/ci.yml/badge.svg)](https://github.com/mlkgrnt/Fiche/actions/workflows/ci.yml)

[简体中文](README.md) | [English](README.en.md) | [Español](README.es.md) | [**Français**](README.fr.md)

<img src="docs/icon/icon.svg" width="96" align="right" alt="Icône de Fiche" />

Fiche est une application Android native autonome de flashcards (Kotlin + Jetpack Compose + Material3) qui rassemble les paquets de cartes Anki (`.apkg`) dans une interface native épurée : **import local, remise en page selon le rôle des champs, planification des révisions avec FSRS-6**, et prise en charge **des réponses aux QCM, de la migration `.apkg` avec progression d'étude, ainsi que des statistiques et de la bibliothèque de cartes par package**.

- Version actuelle : **v1.1.1** (Android 13+ / API 33+ ; code GPL-3.0, icône CC BY-SA 4.0)
- Hors ligne par défaut : pas de compte, pas de publicité, aucun rendu des modèles / CSS / JS d'Anki, données stockées uniquement sur l'appareil
- Le nom vient du français *fiche* (fiche bristol)

## Fonctionnalités

### Étude et révision

- **Planification FSRS-6** : alignée sur py-fsrs (avec test unitaire sur la séquence de référence) ; notation à quatre boutons (À revoir / Difficile / Correct / Facile) avec aperçu des intervalles ; intervalles de notation personnalisés activables (minutes / heures / jours) ; balayage vers la gauche d'un paquet pour « ↻ Réinitialiser / ✓ Appris ».
- **Cinq mises en page natives** : `Carte de vocabulaire`, `Carte questions-réponses`, `Texte à trous`, `QCM`, `Carte de champs` (liste de secours de tous les champs).
- **QCM** : reconnaissance automatique des structures courantes et réponse via les interactions natives Compose — sélection (choix multiple pris en charge) → « Valider la réponse » pour un résultat immédiat → affichage de l'explication → puis notation avec les quatre boutons FSRS ; le détail dans la bibliothèque de cartes affiche aussi la bonne option. En cas d'échec de reconnaissance, retour automatique à la mise en page ordinaire. Voir [l'analyse des échantillons de QCM](docs/mcq-analysis.md).
- **Statistiques** : nouvelles apprises aujourd'hui / révisions du jour / série de jours consécutifs, nombre de notations du jour, cartes à réviser et nouvelles cartes à apprendre en attente, total appris / total des notations ; histogramme des prévisions de révision à 7 / 14 / 30 jours et courbes d'apprentissage quotidiennes nouvelles / révisions. Tout est agrégé localement à partir des `revlogs` et de `cards.due / last_review`, sans table supplémentaire ni réseau.
- **Sélection par package** : lorsqu'il existe plusieurs packages, les pages Statistiques et Bibliothèque de cartes affichent en haut une barre de filtre « tous les packages + chaque package » ; statistiques, recherche dans la bibliothèque et navigation des paquets ne concernent que le package sélectionné ; le choix est enregistré localement et conservé après redémarrage.

### Packages et contenu

- **Package → volume → paquet** : dans le chemin d'un paquet, le premier sous-dossier sous le nom du package est le volume (par exemple `西语速通 ELE A1A2::A1`, `::A2`) ; sur l'accueil, packages et volumes peuvent être repliés indépendamment et leur état est mémorisé ; lorsqu'il n'y a que des paquets directs, aucun niveau superflu n'est affiché. Au démarrage à froid, les paquets déjà étudiés dont l'échéance est la plus récente sont automatiquement dépliés et marqués d'un badge.
- **Renommer un package** : seul un alias d'affichage est enregistré ; le chemin des paquets, la progression, la configuration du package et la déduplication à l'import ne changent pas ; le nom d'origine peut être rétabli à tout moment.
- **Modèle de champs et mapping un à un** : 13 catégories intégrées — 6 rôles fixes (entrée / définition / traduction / exemple / prononciation / image) et 7 catégories supplémentaires (nature grammaticale / synonymes / antonymes / collocations / formes / étymologie / remarques). À l'import, la correspondance est automatique par score d'alias ; chaque champ d'origine non reconnu devient un champ personnalisé indépendant du même nom, et chaque champ ne correspond qu'à une seule cible. Dans Paramètres du package → « Champs de la face et de la réponse », un appui court bascule l'affichage, un appui long permet de modifier le mapping / changer le champ personnalisé / supprimer le mapping, ou de restaurer un champ supprimé ; appliquer le mapping réécrit le corps du texte à partir des champs d'origine, sans changer les cartes ni la progression de révision.
- **Paramètres du package** : ordre d'apprentissage (dans l'ordre / aléatoire), sens d'apprentissage (mot → sens / sens → mot), champs de la face et de la réponse, export `.apkg` du seul package, suppression du package (après double confirmation, nettoie tous les volumes, paquets, cartes, historiques de révision, mappings, réglages et états de repli de ce package ; les médias sont conservés).
- **Bibliothèque de cartes (lecture seule)** : recherche par entrée / définition / traduction / exemple / champs supplémentaires / tags ; navigation repliable par package et paquet ; un appui sur une note affiche le détail de la carte (face, dos et état d'apprentissage rendus selon les paramètres actuels du package). Pour modifier le contenu, éditez-le dans Anki ou un autre outil puis réimportez ; la progression d'étude est conservée.
- **Assistant d'import** : prend en charge les exports officiels modernes (`collection.anki21b`, schema 18), les anciens exports officiels (`collection.anki21`) et les exports tiers (genanki, etc., `collection.anki2`). L'aperçu d'import indique le format du package, les paquets, les types de notes et le résultat de la correspondance des champs ; lors du réimport d'un même package dont les champs n'ont pas changé, le mapping enregistré est réutilisé.

### Apparence et langue

- **Thème** : suivre le système / clair / sombre ; le thème clair et le thème sombre peuvent chacun choisir leur couleur d'accent (indigo / sarcelle / émeraude / ambre / rose / violet / bleu ciel), et toute la palette Material 3 est dérivée de la couleur source.
- **Police personnalisée** : prend en charge `.ttf` / `.ttc` / `.otf` (32 Mo maximum), avec deux interrupteurs indépendants pour l'interface de l'application et le contenu des cartes ; en cas de fichier corrompu ou illisible, retour automatique à la police système avec un message.
- **Langue de l'interface** : 简体中文 / English / Français / Русский / Español, suivant le système ou choisie manuellement.

### Sauvegarde et migration (`.apkg` uniquement)

Fiche utilise le **`.apkg` compatible Anki** comme unique format de sauvegarde et de migration ; la sauvegarde `.zip` séparée n'est plus utilisée :

- **Export** : Paramètres → Sauvegarde et migration → « Exporter le .apkg (avec progression d'étude) » ouvre un sélecteur de package permettant d'exporter **tous les packages** ou **un package donné** ; Paramètres du package → Sauvegarde propose aussi l'export du seul package. Le paquet exporté écrit le conteneur Anki officiel ancien format (meta=2, `collection.anki21`, schema 11) avec `models / decks / notes / cards / revlog` et les fichiers médias, y compris l'état de planification, l'ease, reps/lapses, l'état de suspension et le journal de révision, et inscrit dans `cards.data` l'état mémoriel FSRS d'Anki (`s`/`d`).
- **Réimport exact dans Fiche** : le `.apkg` exporté par Fiche contient en plus `fiche_progress.json` (qu'Anki ignore) ; réimporté dans Fiche, il restaure l'état FSRS exact, `suspended`, le journal de révision, le mapping des champs (y compris la structure des QCM), la configuration du package et les alias ; après changement d'appareil ou réinstallation, un simple import suffit à tout restaurer.
- **Import de paquets Anki externes** : lit `crt` et les colonnes de planification — les cartes de révision retrouvent leur échéance via « jour de création + jours de due », les cartes en apprentissage / réapprentissage retrouvent leur échéance, et le revlog est analysé pour reconstituer l'historique des statistiques ; si `cards.data` contient des `s`/`d` FSRS, ils sont utilisés directement ; les nouvelles cartes restent non apprises.
- **Fusion des progressions** : lors d'un réimport de cartes existantes, la progression locale est prioritaire et seul le contenu est mis à jour ; les journaux de révision sont dédoublonnés par (carte, horodatage, notation).
- **Interopérabilité bidirectionnelle avec Anki** : le `.apkg` exporté s'importe directement dans Anki Desktop / AnkiDroid (cocher « Inclure les informations de planification » à l'import) ; le script de vérification avec le backend Python officiel `anki` se trouve dans [tools/validate_export_with_anki.py](tools/validate_export_with_anki.py).
- **Points d'entrée d'import** : « Importer un .apkg » en bas à droite de l'accueil, et Paramètres → Sauvegarde et migration → « Importer un .apkg ».
- **Limites** : pas de synchronisation intégrée AnkiWeb / AnkiHub ; `.colpkg` non garanti ; une sauvegarde WebDAV pourrait être ajoutée à l'avenir.

## Démarrage rapide

1. Téléchargez la dernière version `fiche-x.y.z.apk` depuis [Releases](https://github.com/mlkgrnt/Fiche/releases).
2. Sur le téléphone, autorisez le navigateur / gestionnaire de fichiers à « installer des applications inconnues », puis appuyez sur l'APK pour l'installer.
3. À la première ouverture, appuyez sur « Choisir un fichier .apkg » ; si des paquets existent déjà, appuyez sur « Importer un .apkg » en bas à droite.
4. Pour mettre à niveau, installez directement le nouvel APK, ou passez par l'application : Paramètres → À propos et mises à jour → Téléchargement et mises à jour ; **les paquets et la progression de révision sont conservés**.

> La version officielle est signée avec une clé de publication fixe ; la version debug ayant une signature différente, les deux ne peuvent pas s'installer l'une par-dessus l'autre. Désinstaller l'application supprime toutes les données locales : exportez d'abord un `.apkg`.

## Captures d'écran

<p>
  <img src="docs/screenshots/home.png" width="200" alt="Accueil : package → volume → paquet" />
  <img src="docs/screenshots/stats.png" width="200" alt="Statistiques : nouvelles apprises / révisions du jour et prévisions de révision" />
  <img src="docs/screenshots/stats-history.png" width="200" alt="Statistiques : courbe d'étude des 30 derniers jours" />
  <img src="docs/screenshots/card-custom-fields.png" width="200" alt="Carte d'étude" />
  <img src="docs/screenshots/note-detail.png" width="200" alt="Bibliothèque de cartes : détail de carte en lecture seule" />
  <img src="docs/screenshots/settings-star.png" width="200" alt="Paramètres : À propos et mises à jour" />
</p>

## Prise en charge des `.apkg`

| Forme | Critère de reconnaissance | Prise en charge |
| --- | --- | --- |
| Export officiel moderne (meta=3) | `collection.anki21b` (zstd) + tables schema 18 | types de notes / modèles / CSS, paquets, notes, cartes, manifeste des médias (protobuf) + correspondance des entrées compressées par SHA-1 |
| Export officiel ancien (meta=2) | `collection.anki21` (ou `anki2`) + JSON `col.models/decks` | idem, médias avec correspondance JSON |
| Export tiers (genanki, etc.) | `collection.anki2`, sans `meta` | idem |

Points d'implémentation :

- Décodeur wire protobuf minimal écrit à la main (`ProtoReader`), sans code généré `.proto` sous AGPL.
- Décompression zstd via `com.qyntrax:unzstd` (pur Java, `VarHandle`, nécessite API 33+ → d'où minSdk 33).
- Le collationnement personnalisé d'Anki `COLLATE unicase` du schema 18 est réécrit sur une copie temporaire ; le séparateur `\x1f` des noms de paquets est normalisé en `::`.
- L'analyse, l'export et la vérification des sauvegardes s'effectuent localement ; l'écriture SQLite de l'export se fait dans une transaction unique.

## Limites

### Rendu et modèles

- Fiche n'exécute ni le HTML/CSS/JS des modèles Anki, ni les modèles conditionnels (`{{#Field}}`), ni les filtres (sauf `{{cloze:...}}`), ni les scripts personnalisés ; les cartes sont composées nativement par Fiche selon le mapping des champs et la mise en page, et ne sont pas une reproduction au pixel près des cartes Anki.
- Les multiples modèles d'un type de note sont fusionnés en une seule mise en page ; `ord` ne sert qu'à choisir le numéro de trou pour le texte à trous.
- Le HTML n'en conserve qu'un sous-ensemble sémantique : paragraphes, titres, gras / italique, listes, citations, code, images, sauts de ligne ; `[sound:]` est extrait vers une zone audio ; LaTeX s'affiche en texte à chasse fixe ; styles et scripts sont abandonnés.
- Le masquage d'image (Image Occlusion) n'est pas pris en charge spécifiquement ; `.colpkg` (sauvegarde de collection Anki) n'est pas garanti ; les paquets très volumineux sont analysés en mémoire, sans optimisation en flux pour les paquets de plusieurs centaines de Mo.
- Les QCM n'exécutent pas le JS des modèles, ne mélangent pas les options et les affichent en texte brut ; le score partiel n'est pas implémenté ; en cas d'échec de reconnaissance, retour à la mise en page ordinaire. Voir [docs/mcq-analysis.md](docs/mcq-analysis.md) pour les échantillons et la description des structures.

### Planification et interopérabilité

- Après l'import, la planification est assurée par le **FSRS-6** intégré à Fiche. Les dates d'échéance de révision, les échéances d'apprentissage, `reps/lapses`, l'état de suspension, les `s`/`d` FSRS de `cards.data` et le revlog d'Anki sont restaurés ; en l'absence d'état FSRS, la stabilité / difficulté est approchée à partir de `ivl` et de l'ease. Les échéances ultérieures ne sont pas garanties identiques à celles d'Anki.
- Seul l'export `.apkg` compatible Anki et l'import dans Anki / AnkiDroid sont pris en charge ; Fiche n'écrit pas directement dans une collection Anki locale existante et n'implémente pas la synchronisation de compte AnkiWeb / AnkiHub.
- Les options de paquet d'Anki (limite quotidienne de nouvelles cartes / révisions, étapes d'apprentissage, bonus de facilité, etc.) ne sont pas lues ; les paquets filtrés / dynamiques sont importés comme des paquets ordinaires, sans recalcul des critères de filtre.
- La création ou la fusion de paquets dans l'application n'est pas prise en charge ; la structure des paquets provient des `.apkg` importés. La bibliothèque de cartes est en lecture seule : impossible de modifier une note ou de réinitialiser la progression d'une carte.

### Données et confidentialité

- Entièrement hors ligne par défaut : aucune requête réseau en dehors de la vérification manuelle des mises à jour / du téléchargement de l'APK ; les liens externes des paramètres (GitHub / Star, etc.) sont seulement confiés au navigateur système. Ni compte, ni traçage, ni envoi de statistiques, ni publicité.
- La vérification des mises à jour accède à `api.github.com/repos/mlkgrnt/Fiche/releases/latest`, le téléchargement aux pièces jointes de la Release ; si GitHub direct échoue, les miroirs `gh-proxy.org`, `gh-proxy.com`, `ghfile.geekertao.top` sont essayés dans cet ordre et l'interface indique la source. Les miroirs ne reçoivent que des requêtes publiques vers les Releases, sans compte ni donnée utilisateur.
- Pas de vérification automatique des mises à jour, pas de téléchargement en arrière-plan ; seule la première pièce jointe `.apk` de la Release est reconnue, et l'installation exige d'autoriser « installer des applications inconnues ».
- « Effacer toutes les données » supprime paquets, notes, cartes, historiques de révision et médias ; thème, police, intervalles de notation et paramètres des packages sont conservés.
- Taille maximale du fichier de police : 32 Mo ; en cas d'échec d'analyse, retour à la police système ; emoji, icônes ou glyphes absents de la police sont affichés par la police de secours du système.

## Données et stockage

- SQLite locale (`FicheDb`, schema **v6**) : `decks` / `notes` (avec `raw_fields`, `choice`) / `note_types` (avec `roles`, `custom_fields`, `disabled`, `choice_spec`) / `cards` / `revlogs` / `meta`.
- `meta` stocke : le thème, le nom de la police personnalisée et sa portée (`font_use_ui` / `font_use_cards`), les intervalles de notation, la configuration des packages (`package_config:<nom du package>`), l'état de repli de l'accueil (`home_expanded` / `home_expanded_volumes`), les alias de package (`package_alias:<nom du package>`), le package sélectionné pour les statistiques / la bibliothèque (`stats_package` / `browse_package`, chaîne vide = tous).
- La mise à niveau de la base est automatique : v4 → v5 migre les anciens mappings vers un modèle strictement un à un ; v5 → v6 ajoute `note_types.choice_spec` et `notes.choice` (ajout de colonnes avec contrôle d'idempotence, effectué avant la migration des mappings) ; les cartes et la progression existantes sont conservées.
- Le `.apkg` exporté contient en plus `fiche_progress.json` (état FSRS exact, journaux, mappings, structure des QCM, configuration du package, alias), utilisé pour le réimport exact dans Fiche ; Anki ignore cette entrée.
- Stockage dans le répertoire privé de l'application, sans demander de permission de stockage ; l'import et l'export lisent et écrivent à l'emplacement choisi par l'utilisateur via le sélecteur de fichiers du système.

## Structure du projet

```
app/     Android 应用（Compose + Material3）
  data/    FicheDb / FicheMigration / AndroidSqlDriver / FicheStore / Domain / PackageImporter / StudyStats
           AnkiTransfer（Anki 调度映射、Fiche 扩展编解码、PackageExporter）
  ui/      FicheApp / FicheController / 各 Screen / Blocks / FieldMappingDialogs / Accents
  ui/theme/Theme、ThemePalette、CustomFont
  update/  Updater（GitHub Releases 检查、APK 下载与备用镜像）
  i18n/    五语言界面文案
apkg/    纯 JVM 的 .apkg 解析与导出模块（ProtoReader、zstd 媒体、Anki 旧版 schema 11 导出）
srs/     纯 JVM 的 FSRS-6 调度器（与 py-fsrs 对齐）
render/  纯 JVM 的降级 HTML 解析、字段映射与一对一模型、五种版式（含选择题 ChoiceParser）
docs/    截图、选择题分析（mcq-analysis.md）、各版本 release notes（release-notes/）
samples/ 测试卡组脚本与社区样本（samples/community/mcq 附 ATTRIBUTION.md）
tools/   validate_export_with_anki.py（用官方 Anki 后端验证导出包）
.github/workflows/  CI 与 Release APK 工作流
```

## Compilation et tests

Environnement : JDK 17, Android SDK (`local.properties` pointe vers le SDK, avec `platforms;android-37.0` et `build-tools;37.0.0`), wrapper Gradle 8.13.

```bash
./gradlew :apkg:test :srs:test :render:test :app:testDebugUnitTest   # 单测 84 个
./gradlew :app:assembleDebug                                        # app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:assembleRelease                                      # 需要 keystore.properties，见下
```

Répartition des tests unitaires (84 au total, tous réussis) :

| Module | Nombre | Couverture |
| --- | --- | --- |
| `:apkg` | 7 | analyse des `.apkg` modernes / anciens / tiers, médias zstd et manifeste protobuf, `ProtoReader`, aller-retour d'export compatible Anki (planification / revlog / médias) |
| `:srs` | 6 | alignement de FSRS-6 sur la séquence de référence py-fsrs, notation à quatre boutons, transitions d'état |
| `:render` | 26 | HTML dégradé, correspondance automatique des champs et mapping un à un, face personnalisée / sens inverse / texte à trous ; `ChoiceTest` (5 : étoile, texte de réponse, lettre de réponse, masque binaire à choix multiples, repli en cas d'invalidité) |
| `:app` | 45 | `UpdaterTest` (12), `HomeGroupingTest` (5), `FieldMappingStoreTest` (7), `StudyStatsTest` (6), `StringsTest` (6), `ThemePaletteTest` (3), `AnkiTransferTest` (6 : mapping des états / journaux Anki, conventions de planification à l'export, codec des extensions et stockage de la structure des QCM) |

Signature de publication : créez `keystore.properties` à la racine du dépôt (déjà dans `.gitignore`, **ne pas le committer**) :

```properties
storeFile=E:/path/to/fiche-release.keystore
storePassword=******
keyAlias=fiche
keyPassword=******
```

Si ce fichier existe, `assembleRelease` l'utilise automatiquement pour signer (un chemin `storeFile` relatif est résolu depuis la racine du dépôt) ; sinon, un APK non signé est produit.

Remarque locale (chemins contenant des caractères chinois) :

```bash
cd /x/better-anki && GRADLE_USER_HOME='E:\fiche-tools\gradle-home' ./gradlew :app:assembleDebug
```

`gradle.properties` définit déjà `android.overridePathCheck=true` ; `GRADLE_USER_HOME` ne doit pas pointer vers un répertoire contenant des caractères chinois. Les versions sont fixées à AGP 8.13.2 / Kotlin 2.2.21 / Gradle 8.13, Compose BOM 2025.06.01, core-ktx 1.16.0, activity-compose 1.10.1, lifecycle 2.9.1, kotlinx-serialization-json 1.9.0 ; compileSdk 37 / targetSdk 36 / minSdk 33.

## CI/CD

- **CI** ([.github/workflows/ci.yml](.github/workflows/ci.yml)) : sur push vers `main`, pull request et déclenchement manuel, utilise le SDK Android fourni par le runner et installe `platform-tools`, `platforms;android-37.0`, `build-tools;37.0.0` ; exécute tous les tests unitaires JVM, puis construit et téléverse `fiche-debug-apk` ainsi que les rapports de tests.
- **Release** ([.github/workflows/release.yml](.github/workflows/release.yml)) : sur push d'un tag `v*` ou déclenchement manuel, exécute d'abord tous les tests unitaires, puis construit l'APK Release signé avec le keystore des Secrets et le publie sous le nom `fiche-X.Y.Z.apk`.
- **Convention de release** : le titre est toujours `Fiche vX.Y.Z` ; la description courte est lue depuis `docs/release-notes/vX.Y.Z.md` (une description minimale par défaut est générée si le fichier n'existe pas), sans liste automatique des commits. Exemple : [notes de version v1.1.1](docs/release-notes/v1.1.1.md).
- Configurez les Secrets suivants dans **Settings → Secrets and variables → Actions** du dépôt GitHub :

  | Secret | Contenu |
  | --- | --- |
  | `ANDROID_KEYSTORE_BASE64` | base64 du fichier keystore de publication (`base64 -w0 fiche-release.keystore`) |
  | `KEYSTORE_PASSWORD` | mot de passe du keystore |
  | `KEY_ALIAS` | alias de la clé (par exemple `fiche`) |
  | `KEY_PASSWORD` | mot de passe de la clé |

## Historique des versions

- **v1.1.1** — Sauvegarde et migration simplifiées : suppression de la section de paramètres AnkiWeb / AnkiHub et de toute la sauvegarde `.zip` (import et export), unification sur `.apkg` ; l'export `.apkg` depuis les paramètres permet de choisir tous les packages ou un seul ; normalisation de la structure et du contenu du README ; titre de Release unifié en `Fiche vX.Y.Z` avec de courtes notes de version ; 84 tests unitaires.
- **v1.1.0** — Statistiques / bibliothèque de cartes par package ; import-export `.apkg` compatible Anki avec progression et réimport exact dans Fiche ; mise en page et réponses natives des QCM ; README multilingue, badges et GitHub Actions CI/CD ; schema v6.
- **v1.0.0** — Interface en cinq langues (chinois / anglais / français / russe / espagnol) ; libellé « paquet » unifié dans l'interface ; couleurs de thème indépendantes pour les modes clair et sombre ; ajout de `StringsTest` et `ThemePaletteTest`.
- **v0.10.0** — Page « Statistiques » en bas : nouvelles apprises / révisions du jour, série, histogramme des prévisions de révision, courbes d'étude sur 7 / 14 / 30 jours ; ajout de « Mettre une étoile à Fiche » dans les paramètres.
- **v0.9.0** — Bibliothèque de cartes orientée recherche et navigation en lecture seule, ajout du « Détail de carte » ; le bouton d'import de l'accueil se masque automatiquement au défilement ; « échéance la plus récente » ne compte que les cartes déjà étudiées.
- **v0.8.0** — Modèle de champs en mapping strictement un à un ; les champs non reconnus deviennent des champs personnalisés ; les paramètres du package permettent l'appui long pour modifier un mapping, ajouter / restaurer des champs et supprimer un seul package ; interrupteurs interface / cartes pour la police personnalisée ; schema v5.
- **v0.7.0** — Structure à trois niveaux package → volume → paquet ; renommage des packages ; localisation de l'échéance la plus récente au démarrage à froid ; miroirs de secours pour les mises à jour.
- **v0.6.0** — Champs personnalisés et polices ; page de vérification des mises à jour et de téléchargement de l'APK ; schema v4.
- **v0.5.0** — Balayage vers la gauche d'un paquet pour réinitialiser / marquer appris ; intervalles de notation personnalisés ; schema v3.
- **v0.4.0** — Repli des packages et navigation inférieure ; refonte des paramètres du package et de la bibliothèque de cartes.
- **v0.3.0 / M3** — Recherche dans la bibliothèque de cartes, thème, export de sauvegarde et effacement des données.
- **v0.2.0 / M2** — Intégration de `:srs` / `:render`, extraction des médias et quatre mises en page.
- **v0.1.0 / M1** — Analyse `.apkg`, FSRS-6, rendu dégradé, couche de données SQLite, assistant d'import et écran d'étude.

## Feuille de route

- Envisager l'ajout d'une sauvegarde / restauration WebDAV
- Supprimer un paquet individuellement ; suspendre / archiver des cartes
- Davantage d'échantillons de régression avec de vrais `.apkg` et des paquets de QCM

## Licence

- **Code et application** : [GPL-3.0](LICENSE).
- **Icône de Fiche** (`docs/icon/icon.svg` et ses dérivés vectoriels Android ; voir [docs/icon/README.md](docs/icon/README.md)) : [CC BY-SA 4.0](docs/icon/LICENSE), attribuée à **mlkgrnt (Fiche)**. CC BY-SA 4.0 est compatible à sens unique avec GPLv3 : l'icône peut donc être distribuée avec l'application GPL-3.0 ; en cas de réutilisation ou d'adaptation séparée de l'icône, respectez les exigences d'attribution et de partage à l'identique. La licence ne confère aucun droit de marque et n'implique aucun soutien.

Fiche est un projet indépendant, sans affiliation avec Anki, AnkiDroid, AnkiWeb ou AnkiHub ; Anki est une marque de Damien Elmes. Autres versions linguistiques : [English](README.en.md) / [Español](README.es.md) / [Français](README.fr.md).
