# Application musulmane — architecture et plan

Nom provisoire : **Salat** (à remplacer). Package : `com.tsouli.salat`.
App séparée d'Atlas, sans root ni LSPosed : on peut l'installer et la mettre à jour sans
redémarrer le téléphone et sans risque de perdre les alarmes.

---

## 1. Pourquoi une app séparée

| Aujourd'hui dans Atlas | Dans la nouvelle app |
|---|---|
| Horaires téléchargés chaque semaine depuis Aladhan | Horaires **calculés sur le téléphone**, sans internet, pour n'importe quelle date |
| Une installation d'Atlas peut redémarrer le téléphone (module LSPosed) | App normale : installation sans risque |
| Réglages dispersés, code décompilé difficile à faire évoluer | Code neuf, propre, testable |
| Prière mélangée avec la batterie, la montre, etc. | App dédiée, avec ton propre design |

Atlas garde seulement le **compte à rebours dans la barre batterie** : il le lit dans la nouvelle
app (voir §6). Une fois la nouvelle app validée, la partie prière d'Atlas est désactivée.

---

## 2. Choix techniques

| Sujet | Choix | Pourquoi |
|---|---|---|
| Langage | Kotlin | Comme Atlas |
| Interface | **Jetpack Compose + Material 3** | Le plus simple pour reproduire fidèlement ton design (couleurs, formes, polices) |
| Architecture | MVVM + flux unidirectionnel (UI → ViewModel → Repository) | Standard Android, facile à tester |
| Injection | Hilt | Standard, peu de code |
| Base de données | Room (SQLite) | Marque-pages, suivi des prières, compteurs, plan de khatm |
| Réglages | DataStore | Remplace SharedPreferences, sûr en concurrence |
| Coran | Base SQLite **pré-remplie** dans l'APK (lecture seule) + index FTS pour la recherche | Hors ligne, recherche instantanée |
| Calcul des horaires | Bibliothèque **adhan-kotlin** (Batoul Apps, licence MIT) + réglages marocains | Calcul astronomique local, précis, testé |
| Alarmes | `AlarmManager.setAlarmClock()` + reprogrammation au démarrage, au changement d'heure et de fuseau | Seule méthode qui sonne à l'heure même en économie d'énergie |
| Adhan | Service au premier plan (lecture média) + notification plein écran | Fonctionne écran verrouillé |
| Audio Coran | Media3 / ExoPlayer + MediaSession | Lecture en arrière-plan, contrôles sur l'écran verrouillé, cache |
| Widgets | Jetpack Glance | Widgets en Compose |
| Tâches de fond | WorkManager | Téléchargements audio, sauvegarde |
| Localisation | `LocationManager` (sans Google Play Services) + Geocoder | Moins de dépendances |
| Langues de l'interface | Français, arabe (droite-à-gauche), anglais | Le texte du Coran reste uniquement en arabe |
| Version Android | minSdk 26, targetSdk 35 | Comme Atlas, téléphone sous Android 17 |
| Build | Gradle (Kotlin DSL), R8 en release, signé avec ta clé | Comme Atlas |

---

## 3. Organisation du code

Un module application organisé par fonctionnalité, plus un petit module de calcul en Kotlin pur
(testable sans téléphone).

```
muslim-app/
├─ app/                          ← application Android
│  └─ src/main/java/com/tsouli/salat/
│     ├─ MainActivity.kt          (activité unique, navigation Compose)
│     ├─ core/
│     │  ├─ designsystem/         (couleurs, typo, formes, composants : TON design)
│     │  ├─ database/             (Room : entités, DAO)
│     │  ├─ datastore/            (réglages)
│     │  ├─ location/             (GPS, villes, géocodage)
│     │  ├─ notifications/        (canaux, notifications)
│     │  └─ audio/                (lecteur adhan + lecteur Coran)
│     ├─ feature/
│     │  ├─ home/                 (accueil)
│     │  ├─ prayer/               (horaires, alarmes, silence, suivi)
│     │  ├─ quran/                (lecture, index, recherche, audio, khatm, hifz)
│     │  ├─ adhkar/               (adhkar et douas)
│     │  ├─ tasbih/
│     │  ├─ qibla/
│     │  ├─ calendar/             (hégirien, événements, jeûnes)
│     │  ├─ ramadan/
│     │  ├─ tools/                (zakat, mosquées, 99 noms)
│     │  ├─ settings/
│     │  └─ onboarding/
│     ├─ scheduling/              (AlarmManager, BootReceiver, reprogrammation)
│     ├─ widget/                  (Glance)
│     └─ integration/             (ContentProvider pour Atlas, import Atlas)
├─ prayer-engine/                 ← Kotlin pur : horaires, Qibla, hégirien, ajustements
└─ data-tools/                    ← scripts (sur PC) qui construisent la base du Coran
```

**Flux d'une donnée (exemple : écran Horaires)**
`PrayerScreen` → `PrayerViewModel` → `PrayerRepository` → `prayer-engine` (calcul) + DataStore (lieu, ajustements) → état affiché.

---

## 4. Données

### 4.1 Coran (lecture seule, dans l'APK)
- **Texte** : Mushaf Hafs ʿan ʿĀṣim, écriture uthmani (source : Tanzil.net, redistribution
  autorisée sans modification avec mention de la source).
- **Police** : *KFGQPC Uthmanic Script Hafs* (Complexe du Roi Fahd), environ 1 Mo.
- **Mode Mushaf (604 pages)** : mise en page par page avec les polices par page du Complexe
  du Roi Fahd (QPC V1/V2), en téléchargement facultatif (environ 60 Mo), pour que l'APK reste léger.
- **Métadonnées** : 114 sourates (nom arabe, mecquoise/médinoise, nombre de versets), 30 juz,
  60 hizb, quarts de hizb (thumun pour la lecture marocaine), pages, prosternations (sajda).
- **Recherche** : colonne « texte sans voyelles » + index FTS. On tape « الرحمن » et on trouve
  tous les versets, avec ou sans tashkil.
- **Tafsir en arabe** (facultatif, plus tard) : *Al-Tafsir al-Muyassar*.

Tables : `surah`, `ayah (surah, number, page, juz, hizb, text, text_plain)`, `page_lines` (mode
Mushaf), `ayah_fts`.

> À vérifier avant de publier ailleurs que sur ton téléphone : licences des polices QPC, de
> l'audio et des textes d'adhkar. Pour un usage personnel, aucun problème.

### 4.2 Audio du Coran
- En **streaming** ou **téléchargé par sourate**, depuis everyayah.com (un fichier par verset,
  ce qui permet la répétition verset par verset).
- Récitateurs proposés, à confirmer : Al-Husary, Al-Minshawi, Abdul Basit, Mishary Alafasy,
  Saad Al-Ghamdi, et un récitateur marocain en lecture **Warsh** (ex. Omar Al-Qazabri) si une
  source fiable existe.
- Remarque : le texte est en Hafs. Le Maroc lit en Warsh. Le texte Warsh (police KFGQPC Warsh)
  pourra être une option plus tard.

### 4.3 Base de l'utilisateur (Room)
| Table | Contenu |
|---|---|
| `bookmark` | Marque-pages (sourate, verset, couleur, date) |
| `reading_position` | Dernière position de lecture |
| `reading_log` | Pages lues par jour (pour les statistiques) |
| `khatm_plan` | Objectif (date de fin), progression, rappels |
| `hifz_item` | Versets en mémorisation, niveau, prochaine révision |
| `prayer_log` | Pour chaque jour et prière : faite à l'heure / en retard / manquée / en groupe |
| `qada_counter` | Prières à rattraper par prière |
| `dhikr_progress` | Compteurs d'adhkar du jour |
| `tasbih_session` | Historique du tasbih |
| `fast_log` | Jeûnes (Ramadan, surérogatoires, rattrapages) |

### 4.4 Réglages (DataStore)
Lieu, ajustements, adhan par prière, volumes, silence, rappels, langue, thème, taille du texte
du Coran, récitateur, ajustement hégirien, etc.

---

## 5. Horaires de prière : le détail

- **Méthode marocaine** : Fajr à 19°, Isha à 17°, Asr selon l'école malikite (ombre ×1).
- **Ajustements en minutes par prière**, réglés en usine pour coller aux horaires officiels
  du ministère des Habous (calibrés sur quelques villes), et modifiables par toi.
- **Lieu** : GPS (vérifié à l'ouverture de l'app, nouveau calcul au-delà de 8 km) ou ville
  choisie dans une liste. Plusieurs lieux enregistrés : maison, travail, famille.
- **Hors du Maroc** : méthode automatique selon le pays (Ligue islamique mondiale, Umm al-Qura,
  etc.), modifiable.
- **Toujours hors ligne** : aucune synchronisation. Les horaires de n'importe quelle date se
  calculent instantanément.
- **Programmation** : seules les 24 prochaines heures sont programmées dans AlarmManager.
  Reprogrammation après chaque alarme, au redémarrage, au changement d'heure, de fuseau ou de lieu.

---

## 6. Intégration avec Atlas

- La nouvelle app expose un **ContentProvider en lecture seule**
  (`content://com.tsouli.salat.prayer/next`) : prochaine prière, heure, silence en cours, Ramadan.
  L'accès est limité aux apps signées avec ta clé.
- Atlas lit ce provider pour son compte à rebours dans la barre batterie. Si l'app n'est pas
  installée, Atlas garde son fonctionnement actuel.
- **Import au premier lancement** : la nouvelle app importe les réglages prière d'Atlas (lieu,
  silence, adhan).
- Ensuite, on désactive dans Atlas les alarmes de prière, le silence et le Ramadan, pour ne
  pas avoir deux adhans.

---

## 7. Toutes les fonctionnalités

### A. Prières
1. Horaires du jour, compte à rebours, barre de progression entre deux prières.
2. Horaires de la semaine et du mois (tableau), export ou partage en image.
3. Lieu : GPS, liste des villes, plusieurs lieux enregistrés.
4. Ajustement ± minutes par prière.
5. Adhan par prière : activé / notification seule / silencieux. Choix du son (intégrés + fichier
   du téléphone), Fajr séparé, volume, montée progressive, arrêt avec le bouton power.
6. Rappel avant la prière (5 à 30 min), réglable par prière.
7. Rappel après l'adhan si la prière n'est pas cochée (optionnel).
8. Silence automatique (vibreur) avec durées réglables, Joumouâ à part.
9. Joumouâ : rappel du vendredi (sourate Al-Kahf, salawat sur le Prophète ﷺ).
10. Suivi des prières : cocher « faite », « en groupe », « en retard », « manquée ».
11. Rattrapage (qada) : compteur par prière.
12. Statistiques : régularité par semaine et par mois, série de jours sans prière manquée.
13. Mode voyage : au-delà de 80 km de la maison, indication de la prière raccourcie et du
    regroupement (qasr, jamʿ).
14. Notification permanente optionnelle avec la prochaine prière.
15. Horaires annexes : Imsak, Chourouq (lever du soleil), Duha, milieu de la nuit, dernier
    tiers de la nuit.

### B. Coran (arabe uniquement)
1. Index : sourates, juz, hizb, quarts, pages ; recherche par nom de sourate.
2. Lecture en **mode Mushaf** (pages comme le livre, balayage à droite-à-gauche).
3. Lecture en **mode texte** (verset par verset, taille du texte réglable).
4. Reprise automatique à la dernière position.
5. Marque-pages multiples avec couleurs.
6. Recherche dans le texte arabe (avec ou sans voyelles).
7. Aller à : sourate + verset, page, juz.
8. Audio : choix du récitateur, lecture continue, suivi du verset lu (surligné), streaming
   ou téléchargement.
9. Répétition pour la mémorisation : un verset ou une plage, N fois, pause entre les répétitions.
10. Mode **hifz** : masquer le texte, révéler mot par mot ou verset par verset, révisions
    planifiées.
11. Plan de **khatm** : date de fin → pages par jour, rappel quotidien, progression.
12. Statistiques de lecture : pages par jour, série de jours.
13. Thèmes de lecture : clair, sépia, nuit. L'écran reste allumé pendant la lecture.
14. Marques de prosternation (sajda) et notification de sajda pendant l'écoute.
15. Tafsir Muyassar en arabe (plus tard, facultatif).

### C. Adhkar et douas (arabe, avec indication du nombre de répétitions)
1. Adhkar du matin et du soir, avec rappels après Fajr et Asr.
2. Adhkar après la prière.
3. Avant de dormir et au réveil.
4. Douas par catégorie : voyage, repas, maison, mosquée, pluie, malade, etc.
5. Compteur intégré à chaque dhikr (on touche la carte pour compter).
6. Favoris et progression du jour.

### D. Tasbih
1. Compteur plein écran (toucher n'importe où), vibration à chaque tour.
2. Séquences : 33 SubhanAllah / 33 Alhamdulillah / 34 Allahu Akbar, ou objectif libre.
3. Historique, total du jour.
4. Tuile dans les réglages rapides et widget.

### E. Qibla
1. Boussole avec la direction de la Kaaba, vibration quand on est aligné.
2. Distance jusqu'à La Mecque, aide à la calibration.
3. Direction affichée sur une carte (facultatif).

### F. Calendrier hégirien
1. Calendrier du mois : grégorien et hégirien côte à côte.
2. Ajustement ±1 ou 2 jours (le Maroc a souvent un jour de décalage).
3. Événements : Ramadan, Aïd al-Fitr, Aïd al-Adha, Arafat, Achoura, Mawlid, nouvel an
   hégirien, Laylat al-Qadr, Isra wal-Miraj.
4. Jeûnes surérogatoires : lundi et jeudi, jours blancs (13-14-15), 6 jours de Chawwal, Arafat,
   Achoura, avec rappels la veille.
5. Fêtes nationales marocaines.
6. Convertisseur de dates.

### G. Ramadan
1. Compte à rebours Suhour (jusqu'à l'Imsak) et Iftar (jusqu'au Maghreb).
2. Rappels Suhour et Iftar.
3. Suivi du jeûne jour par jour, rattrapages.
4. Tarawih (suivi), 10 dernières nuits, nuits impaires.
5. Douas du jeûne et de la rupture.
6. Rappel de la Zakat al-Fitr.
7. Plan de khatm spécial Ramadan.

### H. Outils
1. Mosquées proches : carte OpenStreetMap, distance, itinéraire.
2. Calculateur de Zakat : or, argent, épargne, nisab au cours du jour.
3. Les 99 noms d'Allah (arabe), avec mémorisation.
4. Calculateur d'héritage (plus tard, complexe).

### I. Widgets et raccourcis
1. Widget prochaine prière (petit et moyen).
2. Widget horaires du jour.
3. Widget verset du jour.
4. Widget tasbih.
5. Tuile dans les réglages rapides (prochaine prière / tasbih).
6. Raccourcis sur l'icône (appui long) : Coran (reprendre), Qibla, Tasbih.

### J. Réglages et système
1. Langue de l'interface (FR / AR / EN), thème, taille du texte.
2. Sauvegarde et restauration (fichier ou Google Drive) : marque-pages, suivi, réglages.
3. Import des réglages d'Atlas.
4. Vérification de l'état : alarmes exactes autorisées, optimisation batterie désactivée,
   notifications autorisées. Un écran explique ce qui manque.

---

## 8. Plan par étapes

| Étape | Contenu | Résultat |
|---|---|---|
| **0. Base** | Projet Gradle, `prayer-engine`, navigation, thème vide (en attendant ton design), Room, DataStore, Hilt | L'app s'ouvre |
| **1. Prières** | A1–A9, A14–A15, Qibla (E), widget prochaine prière, provider pour Atlas, import Atlas, écran d'état | **Remplace la partie prière d'Atlas** |
| **2. Coran lecture** | Base du Coran, index, mode texte, mode Mushaf, reprise, marque-pages, recherche, aller à | Lire le Coran |
| **3. Coran audio** | Récitateurs, streaming + téléchargement, suivi du verset, répétition | Écouter et mémoriser |
| **4. Adhkar + Tasbih** | C et D, rappels matin/soir, tuile | Routine quotidienne |
| **5. Calendrier + Ramadan** | F et G | Événements et jeûnes |
| **6. Suivi** | A10–A13, B10–B12 (hifz, khatm, stats) | Progression personnelle |
| **7. Outils** | H, widgets restants, sauvegarde | App complète |

Chaque étape : développement → installation sur le téléphone → tests → commit. Une
fonctionnalité à la fois, comme pour Atlas.

**Ce qu'il me faut de ta part**
- Le nom de l'app et son icône.
- Ton design (au moins l'écran d'accueil et l'écran Horaires avant l'étape 1 ; le reste peut
  suivre). Dès que tu me donnes les couleurs et les polices, je prépare le design system.
- Le choix des récitateurs (étape 3).

---

## 9. Risques et points d'attention

| Point | Solution |
|---|---|
| Écart avec les horaires officiels des Habous | Ajustements par prière, comparaison avec le calendrier officiel sur plusieurs villes |
| Android tue les alarmes (économie d'énergie Samsung) | `setAlarmClock`, exclusion de l'optimisation batterie, écran d'état |
| Deux adhans (Atlas + nouvelle app) pendant la transition | Désactiver la partie prière d'Atlas dès que l'étape 1 est validée |
| Taille de l'APK | Mushaf et audio en téléchargement facultatif. APK visé : moins de 15 Mo |
| Date hégirienne marocaine | Ajustement manuel ±1 ou 2 jours, rappel au début de chaque mois |
