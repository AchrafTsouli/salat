# Rapport final — Salat (Version 1.0)

L'application **Salat** (`com.tsouli.salat`) est complète (étapes 0 à 8), compilée en **Release R8** et vérifiée sur le Galaxy S25 Ultra (Android 17, `vector-ok.sh` = `SAFE`, zéro crash dans `dumpsys dropbox`). Les alarmes régulières, le silence automatique et tous les rappels sont **laissés désactivés par défaut**. Aucune modification n'a été apportée à Atlas (`com.tsouli.atlas`) ni à `com.samsung.gamedriver.sm8750`.

---

## 1. Taille de l'APK

| Variante | Fichier | Taille |
|---|---|---:|
| **Release (R8 minifié, signé)** | `app/build/outputs/apk/release/app-release.apk` | **7,60 Mo** (7 970 824 octets) |
| Debug | `app/build/outputs/apk/debug/app-debug.apk` | 25,60 Mo (26 843 237 octets) |

L'APK Release R8 respecte largement l'objectif (< 15 Mo) tout en incluant hors ligne les **deux Mushafs complets 604 pages à 15 lignes/page** — **Riwayat Warsh ʿan Nafiʿ** par défaut (KFGQPC Warsh V30 : 6 214 versets, police officielle `KFGQPC Warsh V30.ttf`, recherche FTS) et **Hafs ʿan ʿAsim** (Tanzil + KFGQPC Hafs V30 : 6 236 versets, police officielle `KFGQPC Hafs V30.ttf`) — ainsi que Manrope, Noto Sans Arabic, *Hisn al-Muslim* (202 entrées), les 99 noms d'Allah (Tirmidhi 3507) et l'intégralité d'*Al-Tafsir al-Muyassar* (6 236 versets).

---

## 2. État de tous les écrans (`ECRANS.md`)

> Les captures d'écran sont stockées hors Git dans `reports/private/`. La mise en page arabe RTL (`LocalLayoutDirection.Rtl` + Noto Sans Arabic + isolation bidirectionnelle Unicode `\u2066…\u2069`) est active sur toute l'application et vérifiée sur les captures AR ci-dessous.

### 0. Démarrage
| # | Écran | État | Captures FR / AR & remarques |
|---|---|---|---|
| 0.1 | Écran de lancement | **Fait** | [FR](private/horaires-launch.png) |
| 0.2 | Bienvenue | **Fait** | [FR 1](private/welcome.png) · [FR 2](private/welcome2.png) · [FR 3](private/welcome3.png) |
| 0.3 | Choix du lieu | **Fait** | [FR](private/place.png) (GPS + recherche + villes du Maroc) |
| 0.4 | Autorisations | **Fait** | [FR avant](private/permissions.png) · [FR accordées](private/permissions-ok.png) |
| 0.5 | Import depuis Atlas | **Partiel (volontaire)** | [FR](private/import.png) — affiche proprement « Aucun réglage partagé / Rien à importer » en attendant l'export dédié côté Atlas |

### 1. Accueil
| # | Écran | État | Captures FR / AR & remarques |
|---|---|---|---|
| 1.1 | Accueil | **Fait** | [Pack Pro FR](private/pro-home.png) · [AR](private/home-ar.png) · [AR base](private/base-ar.png) — ciel selon la prière, compte à rebours `tnum`, 5 jalons de prière, 5 cercles tactiles, bannières contextuelles Duha / dernier tiers de la nuit / Vendredi Al-Kahf, accès rapide matin/soir, carte « Verset du jour » bordée d'or |

### 2. Prières
| # | Écran | État | Captures FR / AR & remarques |
|---|---|---|---|
| 2.1 | Horaires du jour | **Fait** | [Pack Pro FR](private/pro-prayers.png) (`SegmentedBar` Jour/Semaine/Mois/Suivi, 5 prières + Chourouq + Imsak/Duha/minuit/dernier tiers, coches circulaires, icônes muet atténuées) |
| 2.2 | Horaires du mois / semaine | **Fait** | [Mois FR](private/horaires-month.png) · [Semaine FR](private/horaires-week.png) + partage image |
| 2.3 | Détail d'une prière | **Fait** | [Pack Pro FR](private/pro-detail.png) (`SegmentedBar` Adhan/Notification/Muet, son, rappel avant/après, stepper précis `− / 0 min / +`) |
| 2.4 | Adhan en cours | **Fait** | [Écran verrouillé FR](private/08-adhan-lockscreen.png) · [Test FR](private/alarm-test.png) — dégradé ciel continu bord à bord sans couture, bouton rouge cramoisi « Arrêter l'adhan », carte givrée pour la douaa après l'adhan (Al-Bukhari 614) |
| 2.5 | Choix du son de l'adhan | **Partiel** | Sonnerie système + fichier audio du téléphone + volume + montée progressive + écoute. Aucun fichier d'adhan embarqué faute d'enregistrement à provenance et droits vérifiés |
| 2.6 | Suivi des prières | **Fait** | [FR](private/06-prayer-tracking.png) (grille 7×5 + pont intelligent `+1 Qada` lorsqu'une prière est marquée manquée) |
| 2.7 | Statistiques des prières | **Fait** | [FR](private/06-prayer-stats.png) (semaine / mois, **Heatmap d'activité 30 jours**, graphique 7 jours, série en cours) |
| 2.8 | Rattrapage (qada) | **Fait** | [FR](private/06-qada.png) (compteurs par prière persistés en Room, état « Tout est à jour ») |
| 2.9 | Mode voyage | **Fait** | [FR](private/06-travel.png) (distance réelle depuis domicile, détection automatique ≥ 80 km, Qasr & Jamʿ) |

### 3. Coran
| # | Écran | État | Captures FR / AR & remarques |
|---|---|---|---|
| 3.1 | Index | **Fait** | [Warsh FR](private/warsh-index.png) · [Hafs FR](private/index.png) (sélecteur Warsh/Hafs, Sourates, Juz, Hizb, Quarts, Pages, reprise depuis Room, raccourcis Khatm & Hifz) |
| 3.2 | Lecture mode Mushaf | **Fait** | [Pack Pro p. 3](private/pro-mushaf-p3.png) · [Page 1](private/warsh-p1.png) · [Page 2](private/warsh-p2.png) · [Page 604](private/warsh-p604.png) — **mode par défaut en Riwayat Warsh ʿan Nafiʿ** (switchable en Hafs), 604 pages exactes à 15 lignes/page (KFGQPC Warsh V30 & Hafs V30), ruban marque-page doré, ombre de reliure alternée, mode immersif plein écran, barre de navigation RTL 1–604, sélecteur papier 1 tap (`Clair / Sépia / Nuit / OLED`) |
| 3.3 | Lecture mode texte | **Fait** | [FR](private/reader.png) (verset par verset, surlignage pendant l'écoute, thèmes clair/sépia/nuit, écran allumé) |
| 3.4 | Menu d'un verset | **Fait** | [FR](private/07-reader-menu.png) · [Tafsir Muyassar](private/07-tafsir.png) (marque-pages 3 couleurs en Room, copier, partager image, écouter, répéter, mémoriser Hifz, Tafsir Muyassar) |
| 3.5 | Lecteur audio | **Fait** | [FR](private/play2.png) · [Lecteur](private/player.png) (Media3/ExoPlayer + MediaSession, vitesse, suivant/précédent, mini-lecteur) |
| 3.6 | Choix du récitateur | **Fait** | [Warsh & Hafs](private/warsh-voices.png) · [Hafs](private/reciters.png) — 3 récitateurs Warsh (Yassin Al-Jazaery, Ibrahim Al-Dosary, Abdul Basit Warsh) + 5 récitateurs Hafs, filtre Tous / Warsh / Hafs, écoute d'extrait et téléchargement par sourate |
| 3.7 | Téléchargements audio | **Fait** | [FR](private/downloads-fixed.png) (sourates téléchargées, espace utilisé, suppression) |
| 3.8 | Recherche | **Fait** | [FR](private/search.png) (FTS arabe avec et sans voyelles, surlignage) |
| 3.9 | Aller à | **Fait** | [FR](private/goto.png) (Sourate+verset, Page, Juz) |
| 3.10 | Marque-pages | **Fait** | Stockés en Room (`bookmark`) avec migration sans perte depuis DataStore |
| 3.11 | Plan de khatm (+ stats lecture) | **Fait** | [FR](private/06-khatm.png) (création de plan, rythme pages/j, retard, rappel, graphique 7 jours et série depuis Room `reading_log`) |
| 3.12 | Mémorisation (hifz) | **Fait** | [FR](private/06-hifz.png) (mode masqué mot par mot, répétition espacée, ajout par plage ou depuis un verset) |
| 3.13 | Répétition | **Fait** | [FR](private/repetition.png) (début/fin, répétitions, pause) |
| 3.14 | Réglages de lecture | **Fait** | [FR](private/read-settings.png) (mode page/texte, taille, thème clair/sépia/nuit, écran allumé) |

### 4. Adhkar et douas & 5. Tasbih
| # | Écran | État | Captures FR / AR & remarques |
|---|---|---|---|
| 4.1 | Catégories | **Fait** | [FR](private/04-adhkar-cats.png) (Matin/Soir avec progression Room, après prière, sommeil, réveil, favoris, douas courantes + recherche sur 111 catégories de *Hisn al-Muslim*) |
| 4.2 | Lecture d'adhkar | **Fait** | [Pack Pro FR](private/pro-adhkar.png) (glissement horizontal `HorizontalPager`, compteur animé avec onde tactile, retour haptique, références formatées en puces `•`, lien source) |
| 4.3 | Favoris | **Fait** | [FR](private/04-adhkar-fav.png) (`SegmentedBar` Tous / Adhkar / Douas, état vide) |
| 5.1 | Tasbih | **Fait** | [Pack Pro FR](private/pro-tasbih.png) (tout l'écran + **boutons Volume physiques** comptent, pastilles d'étapes `سبحان الله · الحمد لله · الله أكبر`, anneau animé, boutons neutres, vibration) |
| 5.2 | Séquences et historique | **Fait** | [FR](private/04-tasbih-hist.png) (33/33/34 ou personnalisé, graphique 7 jours depuis Room `tasbih_session`) |

### 6. Qibla
| # | Écran | État | Captures FR / AR & remarques |
|---|---|---|---|
| 6.1 | Boussole Qibla | **Fait** | [Pack Pro FR](private/pro-qibla.png) · [AR](private/qibla-ar.png) (4 points cardinaux `N/E/S/W` / `ش/ق/ج/غ`, badge Kaaba encadré d'or, halo émeraude à l'alignement `±3°`, calcul dynamique) |
| 6.2 | Calibration | **Fait** | [FR](private/calibration.png) (animation en 8) |

### 7. Calendrier & 8. Ramadan
| # | Écran | État | Captures FR / AR & remarques |
|---|---|---|---|
| 7.1 | Calendrier du mois | **Fait** | [FR](private/05-calendar.png) (grégorien + hégirien côte à côte, ajustement `−2` à `+2` j, points jeûnes & événements) |
| 7.2 | Détail d'un jour | **Fait** | [FR](private/05-day-detail.png) (dates, événements, jeûne conseillé + case jeûne, horaires du jour) |
| 7.3 | Événements à venir | **Fait** | [FR](private/05-events.png) (Islamiques, Fêtes nationales marocaines, prochains jeûnes surérogatoires) |
| 7.4 | Convertisseur de dates | **Fait** | [Pack Pro FR](private/pro-converter.png) (bidirectionnel grégorien ↔ hégirien, `DatePickerDialog` M3 + steppers compacts Jour/Mois/Année sans coupure de texte) |
| 8.1 | Tableau Ramadan | **Fait** | [FR](private/05-ramadan.png) (avant Ramadan + pendant Ramadan : Suhour = Imsak soit Fajr − 10 min, Iftar/Rupture du jeûne, 10 dernières nuits/nuits impaires, Tarawih, Khatm, Zakat al-Fitr, rappels, douas authentiques du jeûne) |
| 8.2 | Suivi des jeûnes | **Fait** | [FR](private/05-fasting.png) (grille 29/30 jours selon la durée lunaire, rattrapages qada, compteur jeûnes surérogatoires) |

### 9. Plus (Outils) & 10. Réglages
| # | Écran | État | Captures FR / AR & remarques |
|---|---|---|---|
| 9.1 | Menu Plus | **Fait** | [FR](private/07-more.png) (grille 2×3 + Tasbih, Réglages, Sauvegarde, À propos) |
| 9.2 | Mosquées proches | **Fait** | [FR](private/07-mosques.png) · [Repli](private/08-mosques.png) (API Overpass OSM avec miroir de secours `overpass.kumi.systems`, position arrondie à 3 décimales, carte relative + itinéraire + gestion hors ligne) |
| 9.3 | Calculateur de Zakat | **Fait** | [Pack Pro FR](private/pro-zakat.png) (carte résultat live en haut, `SegmentedBar` MAD/EUR/USD et Nisab Or 85 g / Argent 595 g, cours manuels + date) |
| 9.4 | 99 noms d'Allah | **Fait** | [Pack Pro FR](private/pro-names99.png) (99 noms exacts de Tirmidhi 3507, mode **Grille** + mode **Flashcards** de mémorisation, recherche, progression) |
| 10.1 | Réglages | **Fait** | [FR](private/08-settings-fr.png) (toutes sections + test alarme 6 s) |
| 10.2 | Lieu et méthode | **Fait** | [FR](private/place.png) (GPS, villes, méthodes Maroc/MWL/Umm al-Qura, école Asr) |
| 10.3 | Silence pendant la prière | **Fait** | [FR](private/silence.png) (libellé/valeur séparés, 20 min / 40 min vendredi, plages 5–60 / 10–90) |
| 10.4 | Rappels | **Fait** | [FR](private/07-reminders.png) (tous les rappels regroupés et désactivés par défaut) |
| 10.5 | Apparence | **Fait** | [FR](private/07-appearance.png) (langue FR/AR/EN, thème **Clair / Sombre / OLED noir pur / Auto**, 5 palettes d'accent WCAG AA, `SegmentedBar` taille 90–120 %) |
| 10.6 | Sauvegarde et restauration | **Fait** | [FR](private/07-backup.png) (export/import JSON complet préférences + 11 tables Room via sélecteur Android / Google Drive) |
| 10.7 | État du système | **Fait** | [FR](private/provider.png) (permissions + diagnostic `content://com.tsouli.salat.prayer/next`) |
| 10.8 | À propos | **Fait** | [FR](private/07-about.png) (version 1.0, toutes sources et licences détaillées) |

### 11. Hors de l'app
| # | Élément | État | Détails |
|---|---|---|---|
| 11.1 | Widget prochaine prière (2×1, 4×2) | **Fait** | `NextReceiver` enregistré, ciel dynamique + illustration mosquée (rendu Bitmap 360×190 dans Glance) |
| 11.2 | Widget horaires du jour (4×2) | **Fait** | `TodayReceiver` enregistré (`dumpsys appwidget`) |
| 11.3 | Widget verset du jour (4×2) | **Fait** | `VerseReceiver` enregistré (`dumpsys appwidget`), verset issu de Tanzil |
| 11.4 | Widget tasbih (2×2) | **Fait** | `TasbihReceiver` enregistré, boutons interactifs `+` et `↺` synchronisés avec Room et DataStore |
| 11.5 | Notifications | **Fait** | Adhan, rappel avant/après, silence (« Remettre le son »), adhkar matin/soir, Al-Kahf, jeûne, Suhour/Iftar, khatm, sajda |
| 11.6 | Tuiles des réglages rapides | **Fait** | `TasbihTile` (incrémente directement depuis le panneau rapide) et `NextPrayerTile` enregistrées |
| 11.7 | Icône adaptative + monochrome & raccourcis | **Fait** | Icône vectorielle adaptative + couche `<monochrome>` Android 13+, 3 raccourcis (`Coran · Reprendre`, `Qibla`, `Tasbih`) vérifiés via `dumpsys shortcut` |

*(Hors périmètre comme demandé : calculateur d'héritage H4 exclu.)*

---

## 3. Tests passés et non passés

### Tests réussis
- **Tests unitaires PC (`:prayer-engine:test`, `:app:testDebugUnitTest`, `data-tools/quran.py`) :**
  - Calibrage Habous sur 7 villes marocaines (3 864 horaires, écart maximal ±1 min).
  - Qibla Casablanca (93,7°, 4 824 km), Imsak (Fajr − 10 min), fenêtre adhkar matin/soir.
  - Calendrier hégirien (aller-retour avec ajustement `−2` à `+2` j), événements islamiques et fêtes marocaines, exclusion des jours interdits au jeûne (Aïd/Tachriq), détection Ramadan & 10 dernières nuits / nuits impaires.
  - Intégrité du Coran Tanzil : 114 sourates, 6 236 versets, 604 pages, 30 juz, 60 hizb, recherche FTS.
  - Intégrité de *Hisn al-Muslim* (202 entrées, références, répétitions, séquence Tasbih extraite de l'entrée 1108).
  - Intégrité des 99 noms d'Allah (1..99 extraits mot pour mot de Tirmidhi 3507) et de *Tafsir al-Muyassar* (6 236 versets).
  - Contraste WCAG AA (≥ 4,5:1) validé mathématiquement sur les 5 palettes d'accent (clair et sombre) et les pastilles orange.
- **Tests sur Galaxy S25 Ultra (Release R8, Vector `SAFE`) :**
  - Parcours complet des écrans des étapes 0 à 8, zéro crash dans `dumpsys dropbox`.
  - Migration Room 1 → 2 → 3 → 4 et migration sans perte DataStore → Room des 3 pages déjà lues.
  - **Adhan plein écran sur écran verrouillé + haut-parleur :** test unique (+6 s) avec écran verrouillé ; réveil plein écran par-dessus le keyguard (`08-adhan-lockscreen.png`), flux `USAGE_ALARM` actif sur haut-parleur (`deviceIds:[3]`, `state:started`, `mutedState:none`, 48 kHz), arrêt automatique après 4,5 s, aucun service résiduel.
  - **Redémarrage et fuseau horaire simulés :** `am broadcast` `BOOT_COMPLETED` et `TIMEZONE_CHANGED` sur `AlarmReceiver` → `result=0` sans redémarrer le téléphone.
  - **Audio Coran local :** les 7 MP3 de la sourate 1 (`files/recitation/0/1`) sont présents et lus par `Recitation` (`USAGE_MEDIA/CONTENT_TYPE_SPEECH`) puis arrêtés proprement.
  - **Provider Atlas (`content://com.tsouli.salat.prayer/next`), 4 widgets Glance, 2 tuiles QS, 3 raccourcis :** tous enregistrés et reconnus par le système.

### Tests non exécutés à distance (à vérifier en main)
- **Mode avion réel pour l'audio téléchargé :** non activé via ADB car le mode avion coupe le Wi-Fi et donc la session de débogage sans fil.
- **Vibration de la Qibla à l'alignement :** nécessite une rotation physique du téléphone vers 93,7°.
- **Placement effectif des 4 widgets sur le lanceur One UI et ajout des 2 tuiles dans le panneau rapide.**
- **Mosquées proches en conditions réseau normales :** l'API Overpass publique était surchargée lors de la capture (état d'erreur + bouton Réessayer vérifié ; un miroir de secours `overpass.kumi.systems` a été ajouté).
- **Captures individuelles en arabe des nouveaux écrans 4 à 9 :** l'écran s'est verrouillé lors du test de l'adhan sur écran verrouillé (nous ne déverrouillons jamais le téléphone) ; le moteur RTL arabe complet est validé sur [base-ar.png](private/base-ar.png), [home-ar.png](private/home-ar.png) et [qibla-ar.png](private/qibla-ar.png).

---

## 4. Sources et licences

| Donnée / Composant | Source | Licence / Note d'usage |
|---|---|---|
| Mushaf & police Warsh 3.0 | [KFGQPC Warsh V30](https://qurancomplex.gov.sa/fonts/warsh) (SHA-256 vérifié) | Complexe du Roi Fahd — 604 pages (15 lignes/page), 6 214 versets, usage non commercial, sans modification (licence incluse `warsh.txt`) |
| Texte du Coran (Hafs Uthmani 1.1) | [Tanzil.net](https://tanzil.net/) | **CC BY 3.0** (texte intact, attribution + lien inclus) |
| Police du Coran | [KFGQPC Uthmanic Script Hafs 3.0](https://qurancomplex.gov.sa/fonts/hafs) | Complexe du Roi Fahd — usage non commercial, sans modification (licence incluse) |
| Tafsir en arabe | *Al-Tafsir al-Muyassar* (Complexe du Roi Fahd via [QuranEnc](https://quranenc.com/en/browse/arabic_moyassar)) | Usage personnel / éducatif (attribution incluse) |
| Adhkar et douas | *Hisn al-Muslim* — Saʿid al-Qahtani ([binwahaf.com](https://binwahaf.com/)) | Droits de redistribution non précisés — acceptable pour usage personnel uniquement |
| 99 noms d'Allah | *Jamiʿ at-Tirmidhi*, hadith 3507 ([Sunnah.com](https://sunnah.com/tirmidhi:3507) / `fawazahmed0/hadith-api`) | Texte canonique du hadith — attribution incluse |
| Audio du Coran | [EveryAyah.com](https://everyayah.com/) (5 récitateurs Hafs) | Droits de redistribution non confirmés — aucun MP3 embarqué dans l'APK, usage personnel |
| Horaires de prière | Batoul Apps `adhan-kotlin` + grilles [habous.gov.ma](https://www.habous.gov.ma/) | **MIT** (adhan-kotlin) ; calibrage Habous hors APK |
| Mosquées proches | [OpenStreetMap](https://www.openstreetmap.org/copyright) (Overpass API) | **ODbL** (position arrondie à 3 décimales) |
| Polices d'interface | Manrope & Noto Sans Arabic | **SIL OFL 1.1** (licences incluses dans `assets/licenses/`) |

---

## 5. Ce que vous devez faire vous-même

1. **Activer les adhans et rappels souhaités** dans **Réglages** (et choisir un fichier audio d'adhan local si vous souhaitez autre chose que la sonnerie système). Tout est volontairement désactivé au départ pour éviter tout doublon avec Atlas.
2. **Comparer les horaires de Salat avec ceux d'Atlas et des Habous (`habous.gov.ma`) pendant quelques jours** (et ajuster au besoin ± minutes par prière ou l'ajustement hégirien ±1/2 jours).
3. **Tester en main** la vibration Qibla, la lecture d'une sourate téléchargée en mode avion, et placer les widgets / tuiles rapides souhaités.
4. **Une fois satisfait après quelques jours de comparaison**, demandez la désactivation de la partie prière d'Atlas (étape séparée qui n'a pas été faite ici).
