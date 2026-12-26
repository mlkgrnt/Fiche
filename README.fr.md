# Fiche

[![License: GPL-3.0](https://img.shields.io/badge/License-GPL--3.0-blue.svg)](LICENSE)
[![](https://img.shields.io/badge/powered_by-dsh-4D6BFE?style=flat-square&logo=deepseek&logoColor=white)](https://github.com/deepseek-ai/deepseek-harness)
[![CI](https://github.com/mlkgrnt/Fiche/actions/workflows/ci.yml/badge.svg)](https://github.com/mlkgrnt/Fiche/actions/workflows/ci.yml)

[简体中文](README.md) | [English](README.en.md) | [Español](README.es.md) | [**Français**](README.fr.md)

<img src="docs/icon.svg" width="96" align="right" alt="Icône de Fiche" />

Rassemblez vos paquets de cartes Anki (`.apkg`) dans une fiche épurée.

Fiche est une application Android native autonome de flashcards (Kotlin + Jetpack Compose + Material3) : **import local des `.apkg`, remise en page selon le rôle des champs, planification des révisions avec FSRS-6**, et prise en charge **des réponses aux QCM, d'une migration compatible Anki avec progression d'étude, de sauvegardes restaurables et de statistiques / d'une bibliothèque de cartes par package**. Son nom vient du français *fiche*. Par défaut, elle fonctionne hors ligne et n'enregistre aucun identifiant AnkiWeb / AnkiHub ; elle n'ouvre le réseau ou le navigateur que lorsque l'utilisateur appuie volontairement sur les boutons de mise à jour / téléchargement, Star ou lien externe.

Version actuelle : **v1.1.0** (Android 13+, GPL-3.0)

<p>
  <img src="docs/screenshots/home.png" width="200" alt="Accueil : package → volume → paquet (trois entrées en bas)" />
  <img src="docs/screenshots/stats.png" width="200" alt="Statistiques : nouvelles apprises aujourd'hui / révisions et prévisions de révision" />
  <img src="docs/screenshots/stats-history.png" width="200" alt="Statistiques : courbe d'étude des 30 derniers jours" />
  <img src="docs/screenshots/settings-star.png" width="200" alt="Paramètres : À propos et mises à jour (dont l'étoile pour Fiche) au-dessus des actions dangereuses" />
  <img src="docs/screenshots/note-detail.png" width="200" alt="Bibliothèque de cartes : détail de carte en lecture seule" />
  <img src="docs/screenshots/custom-fields.png" width="200" alt="Paramètres du package : groupes champs intégrés et champs personnalisés" />
  <img src="docs/screenshots/card-custom-fields.png" width="200" alt="Carte d'étude" />
  <img src="docs/screenshots/font.png" width="200" alt="Interrupteurs interface / cartes pour la police personnalisée" />
</p>

## Ce que c'est, ce que ce n'est pas

L'interface de cartes d'AnkiDroid s'appuie sur WebView pour afficher les modèles HTML/CSS/JS de l'utilisateur. Fiche n'est pas un moteur de modèles : **à l'import, chaque note est décomposée en rôles de champs, puis remise en page avec des composants natifs Compose**. Le résultat est donc plus épuré et plus maîtrisable, mais implique aussi **des pertes**.

- **C'est** : un outil de lecture hors ligne / révision par flashcards pour les `.apkg` ; après l'import, les champs intégrés sont reconnus automatiquement et les champs d'origine non reconnus deviennent chacun un champ personnalisé (mapping un à un) ; polices et thèmes personnalisables, statistiques d'étude locales ; vérification des mises à jour et téléchargement de l'APK intégrés.
- **Ce n'est pas** : un remplaçant complet d'Anki ni un client de synchronisation automatique ; Fiche n'affiche ni les modèles, ni le CSS, ni le JS d'Anki ; elle n'intègre pas de synchronisation de compte AnkiWeb / AnkiHub, et ne fait ni IA, ni abonnement, ni publicité.

## Fonctionnalités

- **Statistiques et bibliothèque de cartes par package** (v1.1.0) : en présence de plusieurs packages, une barre de filtre « tous les packages + chaque package » apparaît en haut des statistiques et de la bibliothèque ; les données du jour, les prévisions de révision et la courbe d'étude des statistiques, ainsi que la liste des paquets, les notes dépliables et les résultats de recherche de la bibliothèque ne portent que sur le package sélectionné ; le choix est enregistré localement et conservé après redémarrage ; si le package est supprimé, le filtre revient automatiquement à « tous les packages ».
- **Migration compatible Anki avec progression** (v1.1.0) :
  - **Export** : Paramètres → Sauvegarde → « Exporter un package compatible Anki .apkg », ou paramètres du package → Sauvegarde → « Exporter le .apkg de ce package (avec progression d'étude) ». Écrit le conteneur officiel Anki ancien format (meta=2, `collection.anki21`, schema 11) avec les `models/decks/cards/revlog` standard ; il contient la date d'échéance, l'intervalle, l'ease, les reps/lapses, l'état de suspension et l'historique de révision, et inscrit dans `cards.data` l'état mémoriel FSRS d'Anki (`s`/`d`) ; les médias sont emportés.
  - **Vérification avec Anki officiel** : lorsqu'on importe ce package avec le backend Python officiel `anki` en activant `with_scheduling=True`, les type / queue / due / ivl / factor / reps / lapses des cartes de révision ainsi que le revlog sont conservés. Script de reproduction : `tools/validate_export_with_anki.py`.
  - **Import** : lit `crt` et les colonnes de planification d'Anki : les cartes de révision retrouvent leur échéance via « jour de création + jours de due » d'Anki, les cartes en apprentissage / réapprentissage retrouvent leur échéance, et le revlog Anki est analysé pour reconstituer l'historique statistique ; si `cards.data` contient un état FSRS `s`/`d`, il est repris tel quel ; les nouvelles cartes sont importées comme non apprises.
  - **Réimport exact des exports Fiche** : le `.apkg` exporté par Fiche contient en plus `fiche_progress.json` (qu'Anki ignore), ce qui permet à Fiche de restaurer à l'identique l'état FSRS exact, `suspended`, le journal de révision, le mapping de champs ajusté, la configuration du package et l'alias lors d'un nouvel import ; lors du réimport de cartes existantes, la progression locale reste prioritaire, et les journaux sont dédoublonnés par carte / horodatage / notation.
  - L'aperçu d'import et l'écran de fin indiquent « contient la progression d'étude Fiche et le mapping des champs », le nombre de cartes dont la progression a été importée et le nombre d'entrées du journal de révision.
- **Sauvegarde et restauration** (v1.1.0) : Paramètres → Sauvegarde permet d'exporter un `.zip` restaurable (`fiche.db` + `media/` + manifeste `fiche-backup.json`) ; « Restaurer depuis une sauvegarde .zip » vérifie d'abord le fichier, l'intégrité de la base et la version de sauvegarde, puis affiche le nombre de packages / cartes / entrées de révision ; après confirmation de l'utilisateur, la base et les médias sont remplacés intégralement, une copie de rollback est conservée automatiquement avant le remplacement, et en cas d'échec à n'importe quelle étape, tout est annulé et les données d'origine sont rouvertes. Les sauvegardes de schéma ancien (v5 par exemple) sont migrées automatiquement en v6 après restauration.
- **Voie de migration AnkiWeb / AnkiHub** (v1.1.0) : la synchronisation AnkiWeb et l'abonnement AnkiHub utilisent chacun leur protocole non public ; Fiche **n'enregistre ni identifiants ni mots de passe, et ne se fait pas passer pour un client de synchronisation**. Les paramètres proposent une carte « AnkiWeb / AnkiHub » : elle permet d'importer un `.apkg` compatible issu d'AnkiWeb / AnkiHub pour restaurer la progression, et présente le processus de passerelle en un clic : exporter un `.apkg` avec progression → importer dans Anki / AnkiDroid (cocher « inclure les informations de planification ») → synchroniser vers AnkiWeb, ainsi que les liens vers les sites officiels. Détails dans [docs/ankiweb-ankihub.md](docs/ankiweb-ankihub.md).
- **QCM** (v1.1.0) : nouvelle mise en page `QCM`, avec reconnaissance automatique des structures de paquets courantes : un unique champ `Options` (séparé par retours à la ligne / `<br>`, la bonne réponse étant marquée par `*` / `✓` / `[x]`, etc.), `Options` + `Correct Answer` / `Answers` (lettre, texte complet de l'option, masque binaire `0/1`), ou des champs d'options distincts `A..J` / `Option 1..N` + un champ de réponse. Sur la page d'étude, on sélectionne d'abord (choix multiple pris en charge) → « Valider la réponse » donne immédiatement le résultat et affiche la bonne option et l'explication → puis on note avec les quatre boutons FSRS-6 ; le détail dans la bibliothèque de cartes affiche la bonne option. En cas d'échec de reconnaissance, retour automatique à la mise en page ordinaire. Échantillons et analyse : [docs/mcq-analysis.md](docs/mcq-analysis.md).
- **README multilingue, badges et CI/CD** (v1.1.0) : le README commence par un badge de licence GPL-3.0, le badge officiel `powered by dsh` et un badge d'état CI ; il propose trois traductions complètes : [English](README.en.md) / [Español](README.es.md) / [Français](README.fr.md) ; GitHub Actions exécute automatiquement tous les tests unitaires, construit l'APK debug, et signe et publie un APK Release avec des Secrets lors d'un push de tag `v*`.
- **Import `.apkg`** : prend en charge les exports officiels modernes (`collection.anki21b`, schema 18), les exports officiels anciens (`collection.anki21`) et les exports tiers (genanki, etc., `collection.anki2`). L'aperçu d'import indique le format du package, les paquets, les types de notes et le résultat de la reconnaissance automatique des champs (les champs non reconnus sont créés automatiquement en champs personnalisés) ; pour un même package dont les champs d'origine n'ont pas changé, le réimport **réutilise le mapping de champs enregistré**. Déduplication par `guid` : le réimport met à jour le texte seulement et **conserve la progression de révision existante** ; l'extraction des médias est protégée contre la traversée de répertoire.
- **Package → volume → paquet** (v0.7.0)
  - Dans le chemin du paquet, le premier sous-dossier sous le nom du package est le **volume** (par exemple `西语速通 ELE A1A2::A1`, `::A2`) ; l'accueil les affiche sur trois niveaux, packages et volumes se replient indépendamment, et l'état de repli est mémorisé pour rester identique à la prochaine ouverture.
  - Un package qui ne contient que des paquets directs n'affiche pas de niveau superflu ; dans un volume, les paquets sont indentés pour montrer le chemin interne, tout en conservant leur nom feuille.
  - **Renommer un package** : ligne du package sur l'accueil → Paramètres → « Renommer ». Seul le nom affiché dans Fiche change ; le chemin des paquets n'est pas modifié, et la progression, la configuration du package et la déduplication à l'import ne sont pas affectées ; les paramètres du package indiquent le « nom d'origine » ; laisser vide ou appuyer sur « Rétablir le nom d'origine » restaure le nom ; réimporter le même `.apkg` le rattache toujours à ce package.
  - **Localisation automatique de l'échéance la plus récente** : au démarrage à froid, parmi les cartes à échéance **déjà révisées**, l'application trouve celle dont l'échéance est la plus récente, déplie automatiquement son package et son volume et fait défiler jusqu'au paquet correspondant, avec un badge « échéance la plus récente » sur la carte du paquet ; un paquet jamais étudié (entièrement composé de nouvelles cartes) ne reçoit pas ce marqueur. En revenant à l'accueil depuis la page d'étude, les paramètres du package ou la bibliothèque de cartes, la position de défilement précédente est conservée.
- **Modèle de champs et mapping un à un** (v0.8.0)
  - 13 catégories intégrées : 6 rôles fixes (`entrée / définition / traduction / exemple / prononciation / image`) + 7 catégories supplémentaires (`nature grammaticale / synonymes / antonymes / collocations / formes / étymologie / remarques`) ; la catégorie « supplémentaire » de v0.6 a été supprimée.
  - **Reconnaissance automatique à l'import, mapping un à un** : chaque champ d'origine correspond exactement à une cible — une catégorie intégrée, un champ personnalisé, ou « non utilisé ». Ni une catégorie intégrée ni un champ personnalisé ne peut être partagé par deux champs d'origine.
  - À l'import, les catégories intégrées sont reconnues automatiquement par un score d'alias : les champs reconnus sont conservés ; **tous les champs d'origine non reconnus sont automatiquement créés en champs personnalisés du même nom** (par exemple « traduction d'exemple », « forme de base », « formes irrégulières », « source » deviennent chacun un paragraphe distinct) ; si aucun mot n'est reconnu, le premier champ non utilisé est défini comme entrée.
  - **Réglage direct dans les paramètres du package** : sous « Champs de la face et de la réponse », deux blocs « Affichage sur la face » et « Affichage dans la réponse », chacun subdivisé en « champs intégrés » et « champs personnalisés » ; **un appui court** sur un champ bascule son affichage sur cette face, **un appui long** ouvre l'édition du mapping du champ : le changer en une autre catégorie intégrée, en champ personnalisé (avec nom d'affichage modifiable), ou supprimer le mapping. Une catégorie intégrée déjà occupée est échangée (si le champ concerné est lui-même intégré) ou l'autre champ passe en « non utilisé ».
  - « ＋ Nouveau champ personnalisé » permet de choisir n'importe quel champ d'origine pour le créer comme champ personnalisé ; les champs d'origine dont le mapping a été supprimé sont rangés dans la section « champs supprimés », où un appui court permet de les restaurer. Supprimer un mapping ne supprime pas les données des champs d'origine importées.
  - Plusieurs types de notes peuvent être basculés en haut des paramètres du package ; après application du mapping, le texte de ce type de note est réécrit à partir de `notes.raw_fields`, **les cartes et la progression de révision restent inchangées**.
- **Mises en page** : `Carte de vocabulaire` / `Carte question-réponse` / `Carte à trous` / `QCM` / `Carte de champs` (liste de tous les champs en secours).
- **Paramètres du package** (bouton « Paramètres » à droite de la ligne du package sur l'accueil) : ordre d'étude (séquentiel / aléatoire), sens d'étude (voir le mot → penser au sens / voir le sens → penser au mot), champs de la face et de la réponse (interrupteurs d'affichage personnalisés, changement de mise en page, appui long pour modifier le mapping, ajout de champs personnalisés), sauvegarde (export du `.apkg` d'un package avec progression), actions dangereuses → supprimer le package.
- **Révision** : planification FSRS-6 (alignée sur py-fsrs, avec un test unitaire de séquence de référence) ; notation sur quatre boutons (À revoir / Difficile / Bon / Facile) avec aperçu de l'intervalle ; intervalles de notation personnalisés (minutes / heures / jours) ; glisser un paquet vers la gauche : « ↻ Réinitialiser / ✓ Maîtrisée ».
- **Statistiques** (v0.10.0, onglet « Statistiques » en bas) :
  - **Aujourd'hui** : nouvelles apprises aujourd'hui (cartes dont la première révision a eu lieu aujourd'hui), révisions du jour (cartes déjà étudiées auparavant et révisées à nouveau aujourd'hui), jours d'étude consécutifs ; en dessous : notations du jour, cartes à réviser maintenant, nouvelles cartes à apprendre, total appris / total des notations.
  - **Prévisions de révision** : à partir de la prochaine échéance des cartes étudiées, nombre de cartes à réviser chaque jour sur les 7 / 14 / 30 prochains jours à compter d'aujourd'hui (histogramme, les cartes en retard sont comptées aujourd'hui) ; les nouvelles cartes à apprendre (jamais révisées) sont comptées à part, ne sont pas mélangées aux prévisions et n'entrent dans la planification qu'une fois l'étude commencée.
  - **Courbe d'étude** : graphique en double ligne quotidien « nouvelles / révisions » sur les 7 / 14 / 30 derniers jours (dessiné sur Canvas, aux couleurs du thème clair / sombre) ; une même carte un même jour n'est comptée qu'une fois, les notations sont comptées séparément.
  - Le tout est calculé localement par la fonction pure `StudyStatsCalculator` à partir de `revlogs` et de `cards.due / last_review`, sans écriture supplémentaire en base ni réseau.
- **Interface multilingue** (v1.0.0) : cinq jeux de textes d'interface intégrés : 简体中文 / English / Français / Русский / Español ; « Paramètres → Langue » permet de changer de langue ou de « suivre le système » (correspondance avec la langue du système, langue inconnue → repli sur l'anglais) ; les titres des champs intégrés sur les cartes, les boutons de notation et l'aperçu des intervalles, ainsi que les erreurs de vérification des mises à jour et de téléchargement suivent aussi la langue ; les textes de l'interface utilisent uniformément le terme « paquet ».
- **Couleurs de thème distinctes pour clair / sombre** (v1.0.0) : « Paramètres → Apparence » permet de choisir séparément une couleur de thème pour le mode clair et pour le mode sombre (indigo / sarcelle / émeraude / ambre / rose / violet / bleu ciel), et `ThemePalette` dérive toute la palette Material 3 (primary / container / surface / outline, etc.) à partir de la couleur graine ; en mode « suivre le système », la couleur correspondant au mode clair ou sombre est utilisée automatiquement.
- **Suppression d'un package** (v0.8.0) : paramètres du package → actions dangereuses → « Supprimer ce package » ; après double confirmation, supprime définitivement tous les volumes, paquets, notes, cartes et historiques de révision sous ce package, ainsi que son renommage, son mapping de champs, ses réglages d'affichage et son état de repli ; les autres packages et les réglages globaux ne sont pas affectés, les fichiers médias ne sont pas nettoyés automatiquement.
- **Bibliothèque de cartes (lecture seule, v0.9.0)** : recherche (entrée / définition / traduction / exemples / champs supplémentaires / étiquettes) ; navigation repliable par package → paquet pour les paquets et les notes ; un appui sur une note ouvre un **« Détail de carte » en lecture seule** : affiche la face et la réponse de chaque carte selon les paramètres du package courant, ainsi que l'état d'étude. Pas d'édition de note, de suppression de note ni de réinitialisation de la progression d'une carte — pour modifier le contenu, retournez dans Anki ou un autre outil, puis réimportez (la progression déjà apprise est conservée).
- **Bouton d'import automatiquement masqué** (v0.9.0) : le bouton « Importer un .apkg » en bas à droite de l'accueil se replie automatiquement quand la liste défile vers le bas, et réapparaît en défilant vers le haut ou en revenant en haut ; l'état vide ne garde que le bouton centré « Choisir un fichier .apkg ».
- **Apparence** : suivre le système / clair / sombre ; **police personnalisée** (`.ttf` / `.otf`) applicable **séparément à l'interface de l'application ou au contenu des cartes** (deux interrupteurs indépendants, activés par défaut ; désactivés tous les deux, la police est conservée mais l'affichage suit le système) ; si la police est corrompue ou illisible, retour automatique à la police système par défaut avec un message.
- **Données locales** : exporter / restaurer une sauvegarde `.zip`, effacer toutes les données (en conservant le thème, la police, les intervalles de notation et les paramètres des packages).
- **Téléchargement et mises à jour** : Paramètres → À propos et mises à jour (au-dessus des « actions dangereuses ») → « Téléchargement et mises à jour ». Vérification manuelle de la dernière version sur GitHub Releases, téléchargement de l'APK dans l'application, guide d'installation ; avec adresse du dépôt et lien vers la page des releases. **En cas d'échec ou de limitation de débit de GitHub, bascule automatique vers des miroirs de secours** (`gh-proxy.org` / `gh-proxy.com` / `ghfile.geekertao.top`) : la vérification des mises à jour comme le téléchargement de l'APK utilisent ce repli automatique, et l'interface indique « informations de mise à jour obtenues via un miroir de secours » / « · miroir de secours ». La même carte comporte un bouton « Mettre une étoile à Fiche » (ouvre le dépôt GitHub dans le navigateur système), avec le texte « 点点Star谢谢喵 ».

## Limites

Cette section précise ce que Fiche **ne fait pas** ou **ne garantit pas**, afin d'éviter les malentendus.

### Import et rendu

| Élément | Description |
| --- | --- |
| Modèles / CSS / JS | **Complètement ignorés**. Les modèles de notes Anki (Front/Back Template) et les feuilles de style sont ignorés à l'import ; les cartes sont remises en page par Fiche selon le mapping des champs et la mise en page, ce n'est pas une reproduction au pixel près des cartes Anki. |
| Logique des modèles | N'exécute ni les modèles conditionnels d'Anki (`{{#Field}}`), ni les filtres (hormis `{{cloze:...}}`), ni les scripts personnalisés. |
| Plusieurs modèles pour un type de note | Fusionnés en une seule mise en page ; `ord` ne sert qu'à choisir le numéro de trou pour la carte à trous. |
| Types de notes | Seuls les types de notes utilisés par les **notes importées** sont conservés ; les paquets / types de notes / modèles non importés n'apparaissent pas dans Fiche. |
| HTML dégradé | Seul un sous-ensemble sémantique est conservé : paragraphes, titres, gras / italique, listes, citations, code, images, retours à la ligne ; `[sound:]` est extrait vers une zone audio ; LaTeX s'affiche en texte à chasse fixe ; les balises inconnues, scripts et styles en ligne sont abandonnés. |
| Médias | Images et audio extraits et affichés ; les autres types de médias sont enregistrés mais pas affichés. |
| Masquage d'image (Image Occlusion) | Pas de prise en charge dédiée ; traité comme un champ / une image ordinaire. |
| QCM | Réponse native et notation immédiate pour les conventions de champs courantes ; n'exécute pas le JS du modèle, ne mélange pas les options, présente les options en texte brut et n'implémente pas de score partiel ; en cas de convention privée non reconnue, retour automatique à la mise en page ordinaire (voir [docs/mcq-analysis.md](docs/mcq-analysis.md)). |
| `.colpkg` (sauvegarde de collection Anki) | **Non garanti** ; utilisez les fichiers `.apkg` exportés. |
| Packages très volumineux | L'analyse s'effectue dans la mémoire du téléphone ; pas d'optimisation en flux pour les packages de plusieurs centaines de Mo. |

### Planification et révision

| Élément | Description |
| --- | --- |
| Algorithme de planification | Après l'import, toutes les cartes sont planifiées par le **FSRS-6** intégré à Fiche. Les échéances de révision d'Anki (`crt` + jours de `due`), les échéances d'apprentissage, `reps/lapses` et l'état de suspension sont restaurés ; si `cards.data` contient un état FSRS `s`/`d`, il est repris tel quel, sinon la stabilité / la difficulté est approchée à partir de `ivl` et de l'ease. Après l'import, Fiche continue avec son propre FSRS-6 ; les échéances ne sont **pas garanties identiques** à celles d'Anki. |
| Écriture de retour | Prend en charge l'export d'un **`.apkg` compatible Anki** (colonnes de planification, état mémoriel FSRS `cards.data`, revlog et médias), importable dans Anki / AnkiDroid et synchronisable vers AnkiWeb ; pas de synchronisation automatique AnkiWeb, pas de connexion AnkiHub, et pas d'écriture directe dans une collection Anki existante sur l'appareil. |
| Options des paquets | Ne lit pas les options de paquet d'Anki (limite quotidienne de nouvelles cartes, limite de révisions, étapes d'apprentissage, bonus de facilité, etc.) ; Fiche utilise ses propres paramètres FSRS-6 par défaut et des intervalles de notation fixes en option. |
| Paquets filtrés / dynamiques | Importés comme des paquets ordinaires ; les critères de filtrage ne sont pas recalculés. |
| Édition des notes | La bibliothèque est en lecture seule : on peut chercher et parcourir les cartes, mais pas modifier le texte ou les étiquettes d'une note ni réinitialiser la progression d'une carte dans l'application ; pour modifier, revenez dans Anki ou un autre outil puis réimportez (la progression déjà apprise est conservée). |
| Gestion des types de notes / paquets | Pas de création de paquet, de déplacement de cartes ni de fusion de paquets dans l'application ; la structure des paquets provient du `.apkg` importé. |
| Restauration de sauvegarde | Export et restauration `.zip` (base + médias + manifeste) ; la restauration remplace intégralement tous les packages, progressions, médias et réglages locaux, avec double confirmation et rollback en cas d'échec. La sauvegarde **n'inclut pas les fichiers de police personnalisés** ni les APK téléchargés ; pas de sauvegarde cloud automatique. |
| AnkiWeb / AnkiHub | Pas de connexion de compte, de synchronisation automatique ni d'abonnement à des paquets partagés (aucun des deux n'offre d'interface publique stable pour une sauvegarde tierce) ; propose l'import/export bidirectionnel de `.apkg` avec progression + un processus de passerelle via Anki / AnkiDroid officiel, voir [docs/ankiweb-ankihub.md](docs/ankiweb-ankihub.md). |

Mode de calcul des statistiques (v1.1.0) :

- « Nouvelles apprises aujourd'hui » = nombre de cartes dont la première révision a eu lieu aujourd'hui (plusieurs notations le même jour ne comptent qu'une fois) ; « Révisions du jour » = nombre de cartes notées au moins une fois aujourd'hui et dont la première révision est antérieure à aujourd'hui ; « Notations du jour » = nombre de lignes de `revlogs` aujourd'hui. La courbe historique agrège jour par jour selon le même mode de calcul.
- Les prévisions ne comptent que les cartes déjà révisées (`last_review` non vide) et non suspendues, en les comptant selon le jour calendaire local où tombe `due` ; toutes celles dont l'échéance est antérieure à aujourd'hui sont ramenées à aujourd'hui ; celles hors fenêtre ne sont pas affichées. Les nouvelles cartes jamais révisées n'entrent pas dans les prévisions : seul le nombre de « nouvelles cartes à apprendre » est affiché.
- « Série » = nombre de jours consécutifs avec au moins une révision en remontant depuis aujourd'hui (ou depuis hier si rien n'a été révisé aujourd'hui) ; ne pas avoir encore révisé aujourd'hui ne casse pas la série immédiatement.
- Après sélection d'un package, toutes les statistiques ci-dessus n'agrègent que les cartes et journaux des paquets de ce package (`nom du package` et `nom du package::…`) ; avec « tous les packages », elles sont globales.

### Mapping des champs et champs personnalisés

- La supposition par alias n'est qu'une commodité : les alias anglophones ne sont autorisés à la correspondance par sous-chaîne qu'à partir d'une longueur ≥ 4, les alias chinois à partir de ≥ 3 ; en cas de doute, un appui long sur le champ dans les paramètres du package permet de corriger le mapping manuellement (l'aperçu d'import n'affiche que le résultat automatique et ne permet plus l'édition sur place).
- **Strictement un à un** : chaque champ d'origine ne correspond qu'à une cible (catégorie intégrée, champ personnalisé ou non utilisé) ; chaque catégorie intégrée et chaque champ personnalisé n'est utilisé que par un seul champ d'origine au plus. En changeant un champ pour une catégorie intégrée déjà occupée : si le champ était lui-même intégré, les deux sont échangés ; sinon, le champ occupé passe en « non utilisé ».
- Le texte d'un champ personnalisé est stocké dans `notes.extras` avec une clé de catégorie `key` (id du champ personnalisé) ; les catégories supplémentaires intégrées portent aussi une `key` (nom du rôle). Après suppression du mapping, le champ n'apparaît plus sur les cartes, mais la valeur d'origine reste dans `notes.raw_fields` ; restaurer le mapping ou le changer vers une autre cible régénère automatiquement le texte.
- Modifier le mapping réécrit immédiatement les champs et `extras` de toutes les notes de ce type de note (à partir des `raw_fields` enregistrés), **les lignes de cartes et la progression de révision restent inchangées**.
- **Migration de schéma v5 → v6** : ajoute `choice_spec` à `note_types` et `choice` à `notes` ; lors de la mise à niveau d'une base ancienne, les colonnes sont d'abord ajoutées (contrôle idempotent), puis la migration de mapping v4→v5 est exécutée ; les cartes et la progression existantes restent inchangées.
- **Migration de schéma v4 → v5** (exécutée automatiquement à la première ouverture après mise à niveau depuis une ancienne version) : les anciens champs « supplémentaires » (`EXTRA`) et les champs personnalisés ni désactivés ni supprimés deviennent tous des champs personnalisés indépendants ; les catégories intégrées désactivées, les champs personnalisés supprimés et les `EXTRA` désactivés passent en « non utilisé » ; les champs en double mappés vers une même catégorie intégrée (sauf le premier) deviennent des champs personnalisés ; les clés face/réponse de `package_config` sont réécrites avec les nouveaux ids de champs personnalisés, et les `extras` des anciennes notes sont réécrits selon le nouveau mapping. Les noms d'affichage des champs personnalisés v4 (par exemple `Conjugacion`) sont conservés.
- **La suppression d'un package** supprime tous les paquets, cartes, historiques de révision, notes orphelines, `note_types`, configurations de package et alias de renommage de ce package, et nettoie l'état de repli de l'accueil ; les fichiers médias extraits et les réglages globaux (thème, police, intervalles de notation) sont conservés.

### Polices et apparence

- Taille maximale du fichier de police : 32 Mo ; seuls les conteneurs `.ttf` / `.ttc` / `.otf` sont pris en charge ; les polices variables et couleur ne sont pas spécialement testées.
- Si la police ne peut pas être analysée, **retour automatique à la police système par défaut** avec un message, sans plantage de l'application.
- La portée de la police personnalisée est répartie en deux interrupteurs indépendants : **interface de l'application** (titres, boutons, listes, etc.) et **contenu des cartes** (texte face et dos des cartes d'étude). La page Paramètres affiche la police actuelle et « appliquée à : interface et cartes / interface uniquement / cartes uniquement / non appliquée ».
- Certains textes (Emoji, glyphes d'icônes, ou glyphes CJK absents de la police personnalisée, etc.) sont tout de même affichés par la police de secours du système.

### Réseau, confidentialité et mises à jour

- **Entièrement hors ligne par défaut** : en dehors de la page « Téléchargement et mises à jour », l'application n'effectue aucune requête réseau (le Manifest déclare la permission `INTERNET`, utilisée uniquement pour la vérification des mises à jour et le téléchargement de l'APK).
- La vérification des mises à jour accède par défaut à `api.github.com/repos/mlkgrnt/Fiche/releases/latest` ; le téléchargement accède par défaut à l'URL de la pièce jointe de la Release ; les boutons « Mettre une étoile à Fiche » dans les paramètres et dépôt / page des releases dans la page de mise à jour ne font qu'ouvrir le navigateur système, l'application ne requête pas elle-même ces adresses.
- **Miroirs de secours** : si l'accès direct à GitHub échoue (HTTP non 2xx, limitation 403, délai de connexion dépassé, échec DNS, contenu illisible), l'application passe dans l'ordre par les trois proxys inverses tiers `https://gh-proxy.org/`, `https://gh-proxy.com/`, `https://ghfile.geekertao.top/` (l'URL GitHub d'origine est concaténée telle quelle après le préfixe du miroir), et renvoie le premier succès. La vérification des mises à jour et le téléchargement de l'APK ont chacun leur propre repli ; si tout échoue, le message « GitHub et les miroirs de secours sont indisponibles » s'affiche. Les miroirs sont exploités par des tiers ; Fiche n'envoie que des requêtes publiques vers les Releases, sans identifiants, informations d'appareil ni données utilisateur, mais la requête transite elle-même par le serveur miroir. Un dépôt sans aucune Release publiée (HTTP 404) constitue une conclusion certaine et ne déclenche pas de repli vers un miroir.
- **Pas de vérification automatique des mises à jour**, ni de téléchargement en arrière-plan ; pas de statistiques d'usage en ligne, de traçage, de compte ni de publicité (la page « Statistiques » ne lit que les historiques de révision locaux, sans réseau ni envoi).
- La mise à jour ne reconnaît que **la première pièce jointe `.apk`** de la Release, sans mise à jour incrémentale ; l'installation nécessite d'autoriser Fiche à « installer des applications inconnues ».
- La version officielle est signée avec une clé de publication fixe ; **la signature de la version debug diffère de celle de la version officielle : les deux ne peuvent pas s'installer par-dessus l'autre**. Désinstaller l'application supprime aussi toutes les données locales (paquets, progression, polices).
- La comparaison de versions ne compare que les segments numériques séparés par des points et ignore les suffixes de pré-version tels que `-rc` / `-beta` (`v0.6.0` et `0.6.0-rc.1` sont considérés comme la même version).

### Packages, volumes et renommage

- **Le volume** n'est qu'un regroupement d'affichage des chemins de paquets propre à Fiche : le premier segment après le nom du package est le volume (`package::volume::…paquet`). Fiche ne renomme, ne déplace ni ne fusionne les paquets importés et ne change aucune structure dans Anki ; un package qui ne contient que des paquets directs, sans sous-dossier, ne crée pas de volume artificiel.
- **Le renommage** n'enregistre qu'un alias d'affichage (table `meta`, `package_alias:<nom d'origine du package>`) ; `decks.name` et le chemin complet des paquets restent tels quels ; l'export de sauvegarde, la progression, la configuration du package, le mapping des champs et la déduplication au réimport se basent donc sur le nom d'origine. L'alias peut être modifié à tout moment pour revenir au nom d'origine ou être effacé.
- L'« échéance la plus récente » du démarrage à froid ne compte que les cartes à échéance **déjà révisées** (`last_review` non vide) et non suspendues ; elle trie par `due` décroissant et prend le paquet de la première carte ; les nouvelles cartes et les cartes tout juste réinitialisées ne comptent pas (leur `due` n'est que l'heure d'import / de réinitialisation), donc un paquet jamais étudié n'affiche pas « échéance la plus récente » ; s'il n'y a aucune carte éligible, la liste reste en haut sans défiler. L'état de repli et les alias ne sont enregistrés que localement.
- Le maintien de la position de défilement au retour de la page d'étude dépend du fait que l'instance de la liste d'accueil reste vivante pendant ce cycle de vie du processus ; si l'application est récupérée par le système puis relancée, elle revient à la logique de démarrage à froid (localisation du paquet à l'échéance la plus récente).
- **La suppression d'un package est irréversible** : la boîte de confirmation indique le nombre de paquets et de cartes du package ; après suppression, le nom d'origine est libéré et réimporter le même `.apkg` crée des paquets entièrement nouveaux avec une progression de nouvelles cartes. La suppression ne nettoie pas les fichiers médias déjà extraits et n'affecte pas les autres packages.

### Plateformes

- Android 13 (API 33) et supérieur uniquement ; pas de version iOS, bureau ou web.
- L'interface de l'application intègre cinq langues : 简体中文 / English / Français / Русский / Español (par défaut suit le système, changement possible à tout moment) ; la langue du contenu d'étude dépend des paquets importés.

## Téléchargement et installation

1. Rendez-vous sur [Releases](https://github.com/mlkgrnt/Fiche/releases) et téléchargez le dernier `fiche-x.y.z.apk`.
2. Sur le téléphone, autorisez le navigateur / gestionnaire de fichiers à « installer des applications inconnues », puis appuyez sur l'APK pour installer.
3. À la première ouverture, appuyez sur « Choisir un fichier .apkg » sur l'accueil ; si des paquets existent déjà, appuyez sur « Importer un .apkg » en bas à droite (le bouton se replie automatiquement quand la liste défile vers le bas et réapparaît en défilant vers le haut ou en revenant en haut), puis choisissez le package dans le sélecteur de fichiers du système.

Mise à niveau : si une ancienne version est installée, ouvrez « Paramètres → À propos et mises à jour → Téléchargement et mises à jour » dans cette ancienne version, ou installez directement le nouvel APK par-dessus ; **les paquets et la progression de révision sont conservés**.

## Prise en charge des `.apkg`

| Forme | Critère de reconnaissance | Prise en charge |
| --- | --- | --- |
| Export officiel moderne (meta=3) | `collection.anki21b` (zstd) + tables schema 18 | types de notes / modèles / CSS, paquets, notes, cartes, manifeste des médias (protobuf) + correspondance des entrées compressées par SHA-1 |
| Export officiel ancien (meta=2) | `collection.anki21` (ou `anki2`) + JSON `col.models/decks` | idem, médias avec correspondance JSON |
| Export tiers (genanki, etc.) | `collection.anki2`, sans `meta` | idem |

Points d'implémentation :

- Décodeur wire protobuf minimal écrit à la main (`ProtoReader`), sans code généré `.proto` sous AGPL.
- Décompression zstd via `com.qyntrax:unzstd` (pur Java, `VarHandle`, nécessite API 33+ → d'où minSdk 33).
- SQLite via `sqlite-jdbc` uniquement pendant les tests ; dans l'application, SQLite du framework (`AndroidSqlDriver`).
- Les tables schema 18 portent le collationnement personnalisé d'Anki `COLLATE unicase` : avant l'analyse, `sqlite_master` est réécrit sur une copie temporaire pour retirer ce collationnement.
- Le séparateur hiérarchique `\x1f` dans les noms de paquets est normalisé en `::`.

## Modèle de champs

| Catégorie | Constante | Stockage | Description |
| --- | --- | --- | --- |
| Entrée | `WORD` | colonne fixe | Le mot cible affiché sur la face (en grand titre pour la carte de vocabulaire) |
| Définition | `DEFINITION` | colonne fixe | Explique le mot dans la langue cible |
| Traduction | `TRANSLATION` | colonne fixe | Traduction dans la langue maternelle |
| Exemples | `EXAMPLE` | colonne fixe | Phrases d'exemple / usages |
| Prononciation | `PRONUNCIATION` | colonne fixe | Transcription phonétique ou prononciation (l'audio est conservé s'il y a une balise audio) |
| Image | `IMAGE` | colonne fixe | Champ image (nom de fichier / URL / `<img>`) |
| Nature grammaticale | `PART_OF_SPEECH` | supplémentaire | `n. / v. / adj.`, affichée sur la face en ligne atténuée |
| Synonymes | `SYNONYM` | supplémentaire | Synonymes / quasi-synonymes |
| Antonymes | `ANTONYM` | supplémentaire | Antonymes |
| Collocations | `COLLOCATION` | supplémentaire | Collocations / expressions / locutions |
| Formes du mot | `FORM` | supplémentaire | Formes fléchies / conjugaison / pluriel / temps (alias incluant `conjugation`, `变位形式`, etc.) |
| Étymologie | `ETYMOLOGY` | supplémentaire | Racines et affixes / étymologie |
| Remarques | `NOTE` | supplémentaire | Remarques / astuces mnémotechniques / notes |
| (Personnalisé) | `CustomField(id, label)` | supplémentaire (avec `key`) | Créé automatiquement à l'import pour les champs d'origine non reconnus, ou ajouté manuellement par l'utilisateur ; nom par défaut = nom du champ d'origine, modifiable ; chaque champ personnalisé forme son propre paragraphe et s'active / se désactive individuellement |

Remarques complémentaires :

- La cible d'un champ d'origine, `FieldTarget`, a trois formes : `BuiltIn(role)` (catégorie intégrée), `Custom(id)` (champ personnalisé), `Unused` (non mappé / supprimé). Il n'y a pas de notion de « désactivé » : supprimer le mapping donne `Unused`, restaurable à tout moment ou modifiable vers une autre catégorie intégrée / un autre champ personnalisé.
- Mise en page par défaut (sans champs d'affichage personnalisés activés) : carte de vocabulaire « voir le mot → penser au sens », face = entrée + prononciation + nature grammaticale, réponse = définition / traduction / exemples / collocations / synonymes / antonymes / formes / étymologie / remarques + tous les champs personnalisés, l'image toujours en dernier ; les autres mises en page utilisent des positions fixes par rôle ou listent les champs dans l'ordre.
- La table `note_types.roles` stocke le mapping sous forme de tableau de tokens : nom du rôle pour une catégorie intégrée, `custom:<id>` pour un champ personnalisé, chaîne vide `""` pour non utilisé ; `note_types.custom_fields` stocke les définitions `[{"id","label"}]` ; la colonne `note_types.disabled` est conservée mais toujours à `{}` (compatibilité avec les anciennes bases uniquement).
- L'id d'un champ personnalisé est généré à partir du nom du champ d'origine (`cf_` + nom nettoyé, avec `_2`, `_3`… en cas de conflit) ; un renommage ultérieur ne change pas l'id, donc les `key` des `extras` des notes et les cases d'affichage de la configuration du package restent valides.
- Le moteur de rendu (`CardRenderer`) n'a plus de section « supplémentaire » distincte : chaque section de champ personnalisé prend le nom d'affichage du champ comme sous-titre ; les catégories supplémentaires intégrées sont disposées dans l'ordre des rôles.

## Structure du projet

```
app/     Android 应用（Compose + Material3）
  data/    FicheDb / FicheMigration（v4→v5 迁移）/ AndroidSqlDriver / FicheStore / Domain / PackageImporter / StudyStats（统计纯计算）
           AnkiTransfer（Anki 调度映射、Fiche 扩展编解码、PackageExporter）/ BackupArchive / BackupManager
  ui/      FicheApp（导航 + 主题）/ FicheController（状态机）/ 各 Screen（含 StatsScreen）/ Blocks / FieldMappingDialogs
  ui/theme/Theme（MaterialTheme + 卡片排版 LocalCardTypography）、CustomFont（字体加载、回退与 FontScope）
  update/  Updater（GitHub Releases 检查、解析、APK 下载与备用镜像回退）
  src/test/ UpdaterTest、HomeGroupingTest、FieldMappingStoreTest、StudyStatsTest、StringsTest、
            ThemePaletteTest、AnkiTransferTest（进度映射 / 扩展编解码）、BackupArchiveTest（备份校验 / 路径穿越）
apkg/    纯 JVM 的 .apkg 解析 + 导出模块（ProtoReader、zstd 媒体、Anki 旧版 schema 11 导出，无 Android 依赖）
srs/     纯 JVM 的 FSRS-6 调度器（与 py-fsrs 对齐，黄金序列单测）
render/  纯 JVM 的降级 HTML 解析 + 字段映射猜测 / 一对一映射模型 + 五种版式（含选择题 ChoiceParser，jsoup）
docs/    图标源文件、界面截图、AnkiWeb / AnkiHub 边界说明（ankiweb-ankihub.md）、选择题样本分析（mcq-analysis.md）
samples/ 生成的测试卡组脚本与社区真实样本（samples/community/mcq 为 CC-BY-4.0 选择题样本，附 ATTRIBUTION.md）
tools/   validate_export_with_anki.py（用官方 Anki 后端验证导出包）
.github/workflows/ CI（单测 + Debug APK）与 Release APK（v* 标签签名发布）
research/ 早期开源方案与竞品调研（不参与构建）
gradle/libs.versions.toml 版本清单
```

## Données et stockage

- SQLite locale (`FicheDb`, schema **v6**) : `decks` / `notes` (avec `raw_fields`, `choice`) / `note_types` (avec `roles`, `custom_fields`, `disabled`, `choice_spec`) / `cards` / `revlogs` / `meta`.
- `meta` stocke : le thème, le nom de la police personnalisée et sa portée (`font_use_ui` / `font_use_cards`, `"0"` = désactivé, activé par défaut), les intervalles de notation, la configuration des packages (`package_config:<nom du package>`), l'état de repli de l'accueil (`home_expanded` packages, `home_expanded_volumes` volumes), les alias d'affichage des packages (`package_alias:<nom du package>`), le package sélectionné pour les statistiques / la bibliothèque (`stats_package` / `browse_package`, chaîne vide = tous), etc.
- Le `.apkg` exporté par Fiche ajoute aux entrées zip standard `fiche_progress.json`, qui enregistre l'état FSRS exact, le journal de révision, le mapping des champs (y compris la structure des QCM), la configuration du package et les alias ; Anki ignore cette entrée. La sauvegarde `.zip` contient `fiche.db`, `media/<nom de fichier>` et le manifeste `fiche-backup.json`.
- Lors de la mise à niveau de v4 à v5, la migration est automatique via `FicheMigration.v4ToV5` : les `EXTRA` / anciens mappings personnalisés / catégories désactivées de `note_types` sont convertis en mapping un à un « intégré + personnalisé + non utilisé » et réécrits dans `roles`, `custom_fields`, `disabled="{}"` ; le texte des notes et les clés `extras` sont réécrits à partir de `raw_fields` ; les anciennes clés de `package_config` sont réécrites en conséquence. Les données existantes et la progression de révision sont conservées.
- Lors de la mise à niveau de v3 à v4, `ALTER TABLE note_types` ajoute automatiquement les colonnes `custom_fields` et `disabled`.
- La page « Statistiques » ne crée aucune table : elle agrège directement `revlogs` (groupés par jour calendaire dans le fuseau local : nouvelles / révisions / notations) et `cards.due / last_review` (prochaine échéance des cartes apprises non suspendues, nombre de nouvelles cartes à apprendre).
- Stockage dans le répertoire privé de l'application, sans demander de permission de stockage ; l'export de sauvegarde écrit à l'emplacement choisi par l'utilisateur via le sélecteur de fichiers du système.

## Compilation et tests

Environnement : JDK 17, Android SDK (`local.properties` pointe vers le chemin du SDK), Gradle 8.13 (wrapper).

```bash
./gradlew :apkg:test :srs:test :render:test :app:testDebugUnitTest   # 单测 87 个
./gradlew :app:assembleDebug                                        # app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:assembleRelease                                      # 需要 keystore.properties，见下
```

Répartition des tests unitaires (87 au total, tous réussis) :

| Module | Nombre | Couverture |
| --- | --- | --- |
| `:apkg` | 7 | analyse des `.apkg` modernes / anciens / tiers, médias zstd et manifeste protobuf, `ProtoReader`, aller-retour d'export compatible Anki (planification / revlog / médias) |
| `:srs` | 6 | alignement de FSRS-6 sur la séquence de référence py-fsrs, notation à quatre boutons, transitions d'état |
| `:render` | 26 | HTML dégradé, reconnaissance automatique des champs et mapping un à un, modification du mapping par appui long / échange / non utilisé / restauration, face personnalisée, sens inverse, texte à trous, et `ChoiceTest` (5 : étoile / texte de réponse / lettre de réponse / masque binaire à choix multiples, repli en cas d'invalidité) |
| `:app` | 48 | 39 existants : `UpdaterTest` (12 : comparaison de versions, User-Agent, constantes du dépôt, concaténation des adresses de miroirs, repli / succès direct / 404 sans repli / échec total pour la vérification et le téléchargement) ; `HomeGroupingTest` (5 : découpage des chemins, regroupement en volumes, coexistence de paquets directs et de volumes, package à paquet unique, tri) ; `FieldMappingStoreTest` (7 : encodage/décodage du mapping et réparation des cibles orphelines, compatibilité extras et ancien `EXTRA`, migration v4→v5 du mapping / désactivation / rôles en double, migration de `package_config`) ; `StudyStatsTest` (6 : distinction nouvelles / révisions / notations du jour, buckets de prévision et regroupement des retards, troncature de plage, jours consécutifs, remplissage par zéros de la fenêtre historique, comptage des révisions multiples le même jour) ; `StringsTest` (6 : enregistrement et intégrité des cinq langues, formats d'intervalle par langue, correspondance et repli « suivre le système », uniformité du libellé « paquet ») ; `ThemePaletteTest` (3 : relations de teinte clair/sombre, unicité des couleurs de thème, contraste on-color) ; nouveaux `AnkiTransferTest` (6 : mapping de l'échéance / de l'état d'apprentissage / du revlog Anki, conventions d'export de planification, encodage/décodage de l'extension, encodage/décodage du stockage de la structure des QCM) et `BackupArchiveTest` (3 : validation du manifeste et de la base, rejet des sauvegardes corrompues / de version plus récente / au schema incomplet, protection contre la traversée de chemin des médias) |

Signature de publication : créez `keystore.properties` à la racine du dépôt (déjà dans `.gitignore`, **ne pas le committer**) :

```properties
storeFile=E:/path/to/fiche-release.keystore
storePassword=******
keyAlias=fiche
keyPassword=******
```

Si ce fichier existe, `assembleRelease` l'utilise automatiquement pour signer ; sinon, un APK non signé est produit.

Remarque locale (chemins contenant des caractères chinois) :

```bash
cd /x/better-anki && GRADLE_USER_HOME='E:\fiche-tools\gradle-home' ./gradlew :app:assembleDebug
```

`gradle.properties` définit déjà `android.overridePathCheck=true` ; `GRADLE_USER_HOME` ne doit pas pointer vers un répertoire contenant des caractères chinois.

Remarque sur le verrouillage des versions : les dernières AndroidX telles que Compose BOM `2026.12.00` exigent AGP 9.1+, l'application utilise actuellement AGP 8.13.2 + Gradle 8.13, les versions sont donc fixées à Compose BOM `2025.06.01`, core-ktx `1.16.0`, activity-compose `1.10.1`, lifecycle `2.9.1` ; kotlinx-serialization-json fixé à `1.9.0` ; compileSdk 37 / targetSdk 36 / minSdk 33.

## CI/CD

- **CI（[.github/workflows/ci.yml](.github/workflows/ci.yml)）** : sur push vers `main`, pull request et déclenchement manuel, exécute `:apkg:test`, `:srs:test`, `:render:test`, `:app:testDebugUnitTest` sur Ubuntu + JDK 17 + Android SDK, puis `:app:assembleDebug` et téléverse `fiche-debug-apk` avec les rapports de tests.
- **CD（[.github/workflows/release.yml](.github/workflows/release.yml)）** : sur push d'un tag `v*` (par exemple `v1.1.0`), exécute d'abord tous les tests unitaires, puis décode la clé de signature, génère `keystore.properties`, construit `:app:assembleRelease` signé, publie `fiche-1.1.0.apk` comme pièce jointe de Release et génère les Release Notes.
- Configurez les 4 Secrets suivants dans **Settings → Secrets and variables → Actions** du dépôt GitHub (ne committez pas le fichier de clé dans le dépôt) :

  | Secret | Contenu |
  | --- | --- |
  | `ANDROID_KEYSTORE_BASE64` | base64 du fichier keystore de publication (`base64 -w0 fiche-release.keystore`) |
  | `KEYSTORE_PASSWORD` | mot de passe du keystore |
  | `KEY_ALIAS` | alias de la clé (par exemple `fiche`) |
  | `KEY_PASSWORD` | mot de passe de la clé |

- Si l'un des Secrets de signature manque, la tâche Release échoue explicitement et n'envoie aucun package non signé. Avant une publication, il est recommandé d'exécuter localement `./gradlew :apkg:test :srs:test :render:test :app:testDebugUnitTest :app:assembleDebug`.

## Historique des versions

- **v1.1.0** — statistiques / bibliothèque de cartes avec bascule multi-packages (tous + un package, choix persistant) ; export `.apkg` avec progression d'étude compatible Anki (colonnes de planification standard, état FSRS `cards.data`, revlog, médias, vérifié avec le backend Anki officiel) et restauration de la progression à l'import Anki (échéance / état d'apprentissage / journal / état FSRS) ; les exports Fiche incluent `fiche_progress.json` pour un réimport exact (état, journaux, mapping, configuration, alias) ; restauration des sauvegardes `.zip` avec vérification, double confirmation et rollback en cas d'échec ; nouvelle mise en page QCM native et parseur (étoile / texte de réponse / lettre / masque binaire, choix multiple pris en charge) ; ajout dans les paramètres de la voie de migration AnkiWeb / AnkiHub et de ses limites ; README avec badges GPL-3.0, powered by dsh, CI et traductions anglaise / espagnole / française ; CI GitHub Actions et CD Release sur tag ; schema v6 ; 87 tests unitaires.
- **v1.0.0** — textes de l'interface unifiés sur « paquet » ; interface multilingue (简体中文 / English / Français / Русский / Español, changement dans les paramètres ou suivi du système, textes manquants → repli sur l'anglais) ; couleurs de thème indépendantes pour les modes clair et sombre (7 préréglages, palette Material 3 complète dérivée de la couleur graine, bascule automatique selon le mode en « suivre le système ») ; ajout de `StringsTest`, `ThemePaletteTest` (72 tests unitaires au total).
- **v0.10.0** — ajout de l'onglet « Statistiques » en bas : nouvelles apprises / révisions du jour / jours consécutifs, histogramme de prévision des révisions à 7 / 14 / 30 jours (selon l'échéance FSRS-6 des cartes apprises, retards ramenés à aujourd'hui, nouvelles cartes à apprendre comptées à part), courbes quotidiennes des nouvelles et des révisions sur 7 / 14 / 30 jours (adaptées aux thèmes sombre / clair), le tout calculé par `StudyStatsCalculator` à partir des `revlogs` locaux et des échéances des cartes ; la page Paramètres déplace « À propos et mises à jour » au-dessus des « actions dangereuses » et ajoute le bouton « Mettre une étoile à Fiche » (ouverture du dépôt GitHub dans le navigateur système), avec le texte « 点点Star谢谢喵 ».
- **v0.9.0** — la bibliothèque de cartes est réduite à une **recherche et une consultation en lecture seule** : suppression de l'édition, de la suppression et de la réinitialisation de la progression des cartes individuelles (suppression de `EditNoteScreen` et des méthodes correspondantes de la couche de données), l'appui sur une note ouvre désormais un « Détail de carte » en lecture seule, qui affiche la face et la réponse de chaque carte selon les paramètres du package courant avec l'état d'étude ; le bouton flottant « Importer un .apkg » de l'accueil se masque automatiquement au défilement de la liste (se replie en défilant vers le bas, réapparaît en défilant vers le haut ou en revenant en haut), l'état vide ne garde que « Choisir un fichier .apkg » ; correction du problème où « échéance la plus récente » comptait aussi des paquets jamais étudiés (désormais seules les cartes à échéance ayant un historique de révision sont comptées).
- **v0.8.0** — refonte du modèle de champs : suppression de la catégorie intégrée « supplémentaire », remplacée par un **mapping strictement un à un** (reconnaissance automatique des catégories intégrées à l'import, tous les champs non reconnus créés automatiquement en champs personnalisés du même nom) ; l'édition du « mapping des champs » est retirée de la page d'import et de la très longue boîte de dialogue, et déplacée dans « Champs de la face et de la réponse » des paramètres du package, en groupes champs intégrés / champs personnalisés, avec **appui court pour basculer l'affichage, appui long pour éditer ou supprimer le mapping d'un champ**, ajout de champs personnalisés et restauration depuis « champs supprimés » ; le réimport d'un même package réutilise le mapping enregistré ; ajout de la **suppression d'un package individuel** (double confirmation, nettoyage des paquets / notes / cartes / historiques de révision / mappings et réglages) ; **la police personnalisée peut s'appliquer séparément à l'interface ou au contenu des cartes** ; schema v5 (migration automatique v4→v5, conservation des noms d'affichage et de la progression) ; correction du retour -1 lorsque la recherche du rôle d'un champ échouait.
- **v0.7.0** — hiérarchie à trois niveaux package → volume → paquet (volume = premier sous-dossier sous le package, repliable indépendamment avec mémorisation de l'état) ; renommage des packages (alias d'affichage uniquement, sans changer le chemin ni la progression) ; conservation de la position de défilement au retour de la page d'étude vers l'accueil ; au démarrage à froid, dépliage automatique et positionnement sur le paquet contenant la carte à l'échéance la plus récente, avec marqueur « échéance la plus récente » sur le paquet ; vérification des mises à jour et téléchargement de l'APK avec miroirs de secours (gh-proxy, etc.).
- **v0.6.0** — refonte du modèle de champs : 14 catégories intégrées désactivables mais non supprimables + champs personnalisés (nommage, renommage, suppression, création, paragraphe indépendant, activation séparée face/réponse) ; les champs espagnols tels que « 变位形式 » (formes conjuguées) sont reconnus automatiquement comme formes du mot ; refonte de l'éditeur de mapping (menu déroulant + interrupteurs des catégories intégrées + gestion des champs personnalisés) ; schema v4 ; police personnalisée (interface + cartes, repli en cas d'anomalie) ; nouvelle icône et icône de lanceur ; page « Téléchargement et mises à jour » (vérification des mises à jour, téléchargement de l'APK dans l'application, guide d'installation, accès au dépôt GitHub).
- **v0.5.0** — glisser un paquet vers la gauche : « ↻ Réinitialiser / ✓ Maîtrisée » ; style unifié des quatre boutons et libellé « minutes » ; intervalles de notation personnalisés ; le mapping des champs passe à un menu déroulant et à 14 rôles de champs ; schema v3.
- **v0.4.0** — repli des packages et navigation en bas ; paramètres du package (ordre / sens d'étude / champs de face et de réponse personnalisables / recalcul du texte après ajustement du mapping) ; la bibliothèque de cartes passe à un repli package → paquet ; suppression des slogans peu informatifs.
- **v0.3.0 / M3** — recherche dans la bibliothèque de cartes, édition / réinitialisation / suppression de notes, thème, export de sauvegarde, effacement des données.
- **v0.2.0 / M2** — intégration de `:srs` / `:render` à l'application, extraction des médias, quatre mises en page, conservation de la planification au réimport.
- **v0.1.0 / M1** — analyse des `.apkg`, FSRS-6, rendu dégradé, couche de données SQLite, assistant d'import, page d'étude.

Feuille de route (options ultérieures) : suppression individuelle d'un paquet ; suspension / archivage de cartes ; davantage d'échantillons réels de régression `.apkg` ; envisager la synchronisation automatique AnkiWeb / AnkiHub seulement après la mise à disposition officielle d'une interface publique stable.

## Licence

[GPL-3.0](LICENSE). Fiche est un projet indépendant, sans lien d'affiliation avec Anki, AnkiDroid, AnkiWeb ou AnkiHub ; Anki est une marque de Damien Elmes. Le README est disponible en [English](README.en.md) / [Español](README.es.md) / [Français](README.fr.md).
