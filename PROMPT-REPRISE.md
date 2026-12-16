# Prompt de reprise — Salat, de l'étape 4 à la fin

> Copie tout ce qui suit dans la session du nouvel agent.

---

Tu reprends le développement de **Salat**, une app Android musulmane pour un usage personnel,
dans `D:\Projects\personal\android-mods\muslim-app\`. Un premier agent a fait les étapes 0 à 3 et
s'est arrêté au milieu de l'étape 4. **Finis tout le projet, en une seule fois.**

## À lire avant de commencer
1. `PROMPT-DEV.md` : la mission complète. **Toutes ses règles restent valables** : technique imposée,
   11 corrections du design, contenu religieux, données externes, téléphone, organisation du travail.
   Ce prompt-ci les complète et ne les remplace pas.
2. `PLAN.md`, `ECRANS.md`, `design/Salat.html` : architecture, écrans, maquettes.
3. `reports/00-base.md` à `reports/03-audio.md` : ce qui est fait, testé et pas testé.
4. `git log` et `git status` : l'historique, et le travail resté en cours.

## État au départ
- **Commité (8 commits) :**
  - Étape 0 : base.
  - Étape 1 : prières, Qibla, premier démarrage, alarme de test, provider pour Atlas, widget.
  - Étape 2 : Coran, lecture.
  - Étape 3 : Coran, audio.
- **Non commité (étape 4 commencée) :**
  - `app/src/main/java/com/tsouli/salat/feature/adhkar/` (Dhikr.kt) ;
  - `data-tools/hisn.ps1`, `hisn.py`, `pack_hisn.py` ;
  - des modifications dans MainActivity, PreferencesModel, Alerts, Prayers, Alarms.

  Commence par relire ce travail. Garde ce qui est juste, termine-le, et ne jette rien sans le
  dire dans ton rapport.
- Les fichiers `build.log`, `hisn.log`, `import.log` et `wrapper.log` sont des journaux de travail.
  Ajoute-les au `.gitignore`.

## Ce qu'il reste à faire, dans cet ordre
Même méthode que dans `PROMPT-DEV.md` : chaque étape est développée, installée, testée sur le
téléphone et commitée, avec un court rapport dans `reports/` (`04-…md`, `05-…md`…). Puis tu passes
à la suivante sans attendre.

| Étape | Contenu |
|---|---|
| **4. Adhkar + Tasbih** | Finir le travail en cours. Écrans 4.1–4.3, 5.1, 5.2. C1–C6, D1–D4 (tuile des réglages rapides et widget tasbih compris), rappels matin/soir. Textes de *Hisn al-Muslim* uniquement, copiés tels quels depuis une source reconnue, avec la référence du hadith et le nombre de répétitions |
| **5. Calendrier + Ramadan** | Écrans 7.1–7.4, 8.1, 8.2. F1–F6, G1–G7. Ajustement hégirien ±1 ou 2 jours. Suhour = Imsak |
| **6. Suivi** | Écrans 2.6–2.9, 3.11, 3.12. A10–A13, B10–B12 |
| **7. Outils et finitions** | Écrans 9.2–9.4, 10.4–10.6, 10.8, 11.2–11.4, 11.6, 11.7. H1–H3, I, J (sauvegarde et restauration). Puis B15 (tafsir Muyassar) si tout le reste est fini. Toujours sans le calculateur d'héritage (H4) |
| **8. Reliquats des étapes 0 à 3** | Voir la liste ci-dessous |

### Reliquats à traiter à l'étape 8
1. **Marque-pages, position de lecture, journal de lecture :** ils sont dans DataStore. Passe-les
   dans **Room**, comme prévu par `PLAN.md` §4.3, avec une migration qui ne perd pas les données
   déjà enregistrées.
2. **Mode Mushaf page par page :**
   - Cherche encore les polices par page QPC du Complexe du Roi Fahd (V1 ou V2) et leurs
     correspondances page/ligne, dans des sources officielles ou reconnues (Complexe du Roi Fahd,
     projets open source de quran.com).
   - Vérifie la licence et l'intégrité de ce que tu trouves.
   - Si rien de fiable n'existe, garde la vue par page actuelle et explique-le dans le rapport.
3. **Adhans intégrés :**
   - N'intègre **aucun enregistrement dont la provenance et les droits sont inconnus**. Garde les
     sons système et le choix d'un fichier du téléphone.
   - Si tu trouves des adhans dont la licence est claire, ajoute-les avec leur source dans « À propos ».
4. **Import depuis Atlas :** n'y touche pas. Ne lis pas les données privées d'Atlas. C'est un
   autre agent qui ajoutera un export côté Atlas. Laisse l'écran 0.5 dans son état actuel, propre :
   « Rien à importer ».
5. **Widget :** ajoute le dessin de la mosquée (avec le ciel selon la prière), comme dans les
   maquettes, si Glance le permet sans dégrader les performances.
6. **Accueil :** la carte « Verset du jour » de la maquette 1.1 manque. Ajoute-la, avec un verset
   tiré de la base Tanzil, jamais écrit à la main.
7. **Tests jamais faits, à faire pour de vrai sur le téléphone, puis à noter dans le rapport :**
   - le son de l'adhan au haut-parleur ;
   - l'adhan plein écran sur écran verrouillé ;
   - le changement de fuseau horaire ;
   - le redémarrage, en vérifiant que les alarmes sont reprogrammées : simule avec
     `am broadcast` sur ton propre receiver, **ne redémarre pas le téléphone** ;
   - le mode avion pour l'audio téléchargé ;
   - la vibration de la Qibla.

   Les tests d'adhan se font **uniquement avec une alarme de test unique**, déclenchée à la main
   puis supprimée. Les adhans réguliers, le silence automatique et les rappels restent désactivés.
   C'est l'utilisateur qui les activera.

## Nouvelle règle : vérifier Vector avant chaque installation
Sur ce téléphone, **toute installation ou mise à jour d'app peut faire planter le système** si le
démon de Vector (LSPosed) a redémarré seul. Le téléphone fait alors un redémarrage logiciel et
l'écran clignote. Avant **chaque** `adb install` :

```sh
adb shell "su -c 'sh /data/local/tmp/vector-ok.sh'"
```

- Ce script est déjà sur le téléphone. Il affiche `SAFE` ou `UNSAFE: …`.
- Si le résultat est **UNSAFE**, **n'installe pas**. Préviens l'utilisateur et attends qu'il
  redémarre le téléphone.
- Si le résultat est **SAFE**, l'installation est sûre.
- Une notification « Vector a redémarré seul » sur le téléphone veut dire la même chose : un script
  de surveillance (`/data/adb/service.d/vector-watch.sh`) la poste. **Ne modifie pas ce script.**
- Note : `logcat` ne fonctionne pas sur ce téléphone (l'outil de root l'a remplacé). Pour
  diagnostiquer, utilise `dumpsys dropbox`, `/data/tombstones` (avec su) ou tes propres journaux
  dans l'app.

## Rappels importants (détail dans `PROMPT-DEV.md`)
- **Ne touche jamais à Atlas** (`com.tsouli.atlas`), ni à son code, ni à ses données :
  - pas d'arrêt forcé ;
  - pas de réinstallation ;
  - pas d'actions rapides.
- Ne touche jamais à `com.samsung.gamedriver.sm8750`.
- Ne redémarre pas le téléphone sans demander.
- N'accepte pas les autorisations à la place de l'utilisateur.
- Vérifie l'écran au premier plan avant chaque test d'interface, et ne dérange pas l'utilisateur
  s'il utilise son téléphone.
- Aucun texte religieux de mémoire ou généré : uniquement depuis les sources reconnues, avec tests
  d'intégrité.
- Git local uniquement, jamais de push. Commits terminés par
  `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`. Les captures restent hors de Git,
  dans `reports/private/`.
- Rapports en français. N'y mets jamais le numéro de téléphone ni d'autres données personnelles de
  l'utilisateur.
- Si une étape bloque, note le problème, fais le reste et continue.

## Fin du travail
Écris un rapport final `reports/99-final.md` :
- tous les écrans de `ECRANS.md`, avec leur état (fait / partiel / non fait, et pourquoi) et un lien
  vers les captures FR et AR ;
- les tests passés et ceux qui ne l'ont pas été ;
- les sources et licences ;
- la taille de l'APK ;
- ce que l'utilisateur doit faire lui-même :
  - activer les adhans ;
  - comparer les horaires avec Atlas et les Habous pendant quelques jours ;
  - puis demander qu'on désactive la partie prière d'Atlas.
