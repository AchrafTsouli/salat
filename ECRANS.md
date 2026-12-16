# Liste des écrans à designer

Pour chaque écran : à quoi il sert, ce qu'il contient et les états à prévoir.
Les écrans marqués **(MVP)** sont nécessaires pour l'étape 1. Il faut prévoir chaque écran
en **arabe (droite-à-gauche)** et en français.

## Navigation

Barre du bas avec 5 onglets : **Accueil · Prières · Coran · Adhkar · Plus**.
Les autres écrans s'ouvrent depuis ces onglets.

---

## 0. Démarrage

| # | Écran | Contenu | États |
|---|---|---|---|
| 0.1 | **Écran de lancement** (MVP) | Logo | — |
| 0.2 | **Bienvenue** (MVP) | 3 ou 4 pages de présentation : horaires, Coran, adhkar | — |
| 0.3 | **Choix du lieu** (MVP) | Bouton « Utiliser ma position », recherche de ville, liste | Recherche GPS en cours, autorisation refusée, aucun résultat |
| 0.4 | **Autorisations** (MVP) | Notifications, alarmes exactes, batterie : explication de chaque autorisation + bouton | Accordée / à accorder |
| 0.5 | **Import depuis Atlas** (MVP) | « Réglages trouvés dans Atlas : importer ? » | Rien à importer |

## 1. Accueil

| # | Écran | Contenu | États |
|---|---|---|---|
| 1.1 | **Accueil** (MVP) | Prochaine prière + compte à rebours, lieu, dates grégorienne et hégirienne. Raccourcis : reprendre le Coran, adhkar du moment (matin/soir), tasbih, Qibla. Verset du jour. Suivi des prières du jour (5 cases) | Pendant le silence prière, Ramadan (Suhour/Iftar à la place), jour d'événement (Aïd…), vendredi |

## 2. Prières

| # | Écran | Contenu | États |
|---|---|---|---|
| 2.1 | **Horaires du jour** (MVP) | 5 prières + Chourouq, heure, état de l'adhan (son / notification / muet) pour chacune, prière en cours mise en avant, case « faite » | Prière passée / en cours / à venir, hors ligne sans lieu |
| 2.2 | **Horaires du mois** (MVP) | Tableau jour par jour, changement de mois, aujourd'hui mis en avant, partage | — |
| 2.3 | **Détail d'une prière** (MVP) | Réglages pour cette prière : adhan (son / notification / muet), son, rappel avant, ajustement ± min | — |
| 2.4 | **Adhan en cours** (MVP) | Plein écran au moment de l'adhan, même verrouillé : nom de la prière, heure, bouton Arrêter, douaa après l'adhan | Écran verrouillé, Fajr (fond spécifique) |
| 2.5 | **Choix du son de l'adhan** (MVP) | Liste des adhans intégrés + « fichier du téléphone », bouton écouter, volume | En lecture |
| 2.6 | **Suivi des prières** | Calendrier ou semaine avec l'état de chaque prière (faite, en groupe, en retard, manquée) | Jour vide, semaine parfaite |
| 2.7 | **Statistiques des prières** | Graphiques par semaine et par mois, série | Pas encore de données |
| 2.8 | **Rattrapage (qada)** | Compteur par prière, + / − | Rien à rattraper |
| 2.9 | **Mode voyage** | Indication qasr/jamʿ, distance de la maison | — |

## 3. Coran

| # | Écran | Contenu | États |
|---|---|---|---|
| 3.1 | **Index** | Onglets Sourates / Juz / Hizb. Ligne d'une sourate : numéro, nom arabe, mecquoise/médinoise, nombre de versets. Carte « Reprendre la lecture » en haut | — |
| 3.2 | **Lecture mode Mushaf** | Page entière comme le livre : en-tête de sourate, basmala, numéros de verset. Haut : sourate, juz, hizb, page. Barre d'outils qui apparaît en touchant | Page de gauche / droite, début de sourate, sajda, thème clair / sépia / nuit |
| 3.3 | **Lecture mode texte** | Verset par verset, numéro, actions par verset | Verset en cours d'écoute surligné |
| 3.4 | **Menu d'un verset** | Appui long : marque-page, copier, partager (image du verset), écouter à partir d'ici, répéter, tafsir (plus tard) | — |
| 3.5 | **Lecteur audio** | Mini-lecteur en bas de la lecture + lecteur complet : récitateur, verset en cours, lecture/pause, précédent/suivant, vitesse, répétition | Chargement, hors ligne, téléchargé |
| 3.6 | **Choix du récitateur** | Liste avec photo/nom, style (Hafs/Warsh), écouter un extrait, télécharger | Téléchargement en cours, téléchargé |
| 3.7 | **Téléchargements audio** | Sourates téléchargées par récitateur, espace utilisé, supprimer | Vide |
| 3.8 | **Recherche** | Champ de recherche arabe, résultats (verset avec le mot surligné, sourate:verset) | Aucun résultat, chargement |
| 3.9 | **Aller à** | Sourate + verset, page, juz | — |
| 3.10 | **Marque-pages** | Liste avec couleurs, date, aperçu du verset | Vide |
| 3.11 | **Plan de khatm** | Créer : date de fin → pages par jour. Progression, lecture du jour, rappel | Pas de plan, en retard, terminé |
| 3.12 | **Mémorisation (hifz)** | Versets en cours, révision du jour, mode masqué (révéler mot par mot) | Rien à réviser |
| 3.13 | **Répétition** | Choix du verset de début et de fin, nombre de répétitions, pause | — |
| 3.14 | **Réglages de lecture** | Mode Mushaf / texte, taille du texte, thème, écran allumé | — |

## 4. Adhkar et douas

| # | Écran | Contenu | États |
|---|---|---|---|
| 4.1 | **Catégories** | Matin, soir, après la prière, sommeil, réveil, puis les catégories de douas. Progression du jour pour matin et soir | Matin terminé |
| 4.2 | **Lecture d'adhkar** | Une carte par dhikr : texte arabe, nombre de répétitions, compteur (toucher la carte), source | Dhikr terminé (carte validée), tout terminé |
| 4.3 | **Favoris** | Adhkar et douas favoris | Vide |

## 5. Tasbih

| # | Écran | Contenu | États |
|---|---|---|---|
| 5.1 | **Tasbih** | Grand compteur, dhikr en cours, objectif, réinitialiser, changer de séquence | Objectif atteint |
| 5.2 | **Séquences et historique** | Choix 33/33/34 ou personnalisé, totaux par jour | — |

## 6. Qibla

| # | Écran | Contenu | États |
|---|---|---|---|
| 6.1 | **Boussole Qibla** (MVP) | Boussole, flèche vers la Kaaba, angle, distance, « tourne de X° » | Aligné (vert + vibration), calibration nécessaire, pas de capteur |
| 6.2 | **Calibration** | Animation du mouvement en 8 | — |

## 7. Calendrier

| # | Écran | Contenu | États |
|---|---|---|---|
| 7.1 | **Calendrier du mois** | Grille avec jour grégorien + jour hégirien, points pour les événements et les jeûnes | Aujourd'hui, événement, jour de jeûne conseillé |
| 7.2 | **Détail d'un jour** | Date dans les deux calendriers, événement, horaires de ce jour, jeûne conseillé | — |
| 7.3 | **Événements à venir** | Liste avec compte à rebours (« Aïd al-Adha dans 23 jours ») | — |
| 7.4 | **Convertisseur de dates** | Grégorien ↔ hégirien | — |

## 8. Ramadan

| # | Écran | Contenu | États |
|---|---|---|---|
| 8.1 | **Tableau Ramadan** | Jour X/30, compte à rebours Suhour/Iftar, horaires du jour, suivi du jeûne, tarawih, progression du khatm | Avant le Ramadan (compte à rebours), 10 dernières nuits, nuit impaire |
| 8.2 | **Suivi des jeûnes** | 30 cases, rattrapages | — |

## 9. Plus (outils)

| # | Écran | Contenu | États |
|---|---|---|---|
| 9.1 | **Menu Plus** (MVP) | Liste : Qibla, calendrier, Ramadan, mosquées, zakat, 99 noms, réglages, sauvegarde | — |
| 9.2 | **Mosquées proches** | Carte + liste (nom, distance), itinéraire | Pas d'internet, pas de GPS |
| 9.3 | **Calculateur de Zakat** | Champs : or, argent, épargne… ; nisab ; résultat | Sous le nisab |
| 9.4 | **99 noms d'Allah** | Grille des noms en arabe, détail d'un nom | — |

## 10. Réglages

| # | Écran | Contenu | États |
|---|---|---|---|
| 10.1 | **Réglages** (MVP) | Sections : Lieu, Horaires, Adhan, Silence, Rappels, Coran, Apparence, Langue, Sauvegarde, À propos | — |
| 10.2 | **Lieu et méthode** (MVP) | Mode GPS / ville, lieux enregistrés, méthode de calcul, école de l'Asr, ajustements par prière | — |
| 10.3 | **Silence pendant la prière** (MVP) | Activé, durée, durée du vendredi | — |
| 10.4 | **Rappels** | Avant la prière, adhkar matin/soir, Al-Kahf le vendredi, jeûnes, khatm | — |
| 10.5 | **Apparence** | Thème (clair / sombre / auto), couleur, taille du texte | — |
| 10.6 | **Sauvegarde et restauration** | Exporter, importer, Google Drive, dernière sauvegarde | — |
| 10.7 | **État du système** (MVP) | Coches vert/rouge : notifications, alarmes exactes, batterie, localisation, avec bouton pour corriger | Tout est OK |
| 10.8 | **À propos** | Version, sources (Tanzil, polices du Complexe du Roi Fahd, récitateurs), licences | — |

## 11. Hors de l'app

| # | Élément | Contenu |
|---|---|---|
| 11.1 | **Widget prochaine prière** (MVP) | Petit (2×1) et moyen (4×2) |
| 11.2 | **Widget horaires du jour** | 4×2 |
| 11.3 | **Widget verset du jour** | 4×2 |
| 11.4 | **Widget tasbih** | 2×2 |
| 11.5 | **Notifications** (MVP) | Adhan, rappel avant la prière, silence en cours (« Remettre le son »), adhkar, khatm, jeûne |
| 11.6 | **Tuile des réglages rapides** | Prochaine prière / tasbih |
| 11.7 | **Icône de l'app** | Plus l'icône monochrome (Android 13+) |

---

## Éléments communs (design system)

À designer une fois, puis réutilisés partout :
- Couleurs (clair et sombre), typographie latine, **police arabe de l'interface** et **police
  du Coran** (KFGQPC Hafs, imposée pour le texte coranique).
- Carte, ligne de liste, bouton (principal, secondaire, danger), interrupteur, curseur, onglets.
- Barre du haut, barre du bas, mini-lecteur audio.
- Pastille de prière (passée / en cours / à venir), compteur circulaire (tasbih, adhkar),
  badge d'événement.
- États vides, chargement, erreur (hors ligne, autorisation refusée).
- Ornements : cadre d'en-tête de sourate, basmala, numéro de verset ۝.

**Total : environ 55 écrans et éléments, dont 19 pour le MVP (étape 1).**
