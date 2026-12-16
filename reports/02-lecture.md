# Étape 2
- [Tanzil](https://tanzil.net/download/), édition uthmani 1.1 arabe. [Licence](https://tanzil.net/docs/Text_License) CC BY 3.0 avec conservation du texte, mentions et lien. Le bloc de copyright accompagne la base.
- Police [KFGQPC Hafs 3.0](https://qurancomplex.gov.sa/fonts/hafs), archive vérifiée par SHA-256. Fichier intact, licence incluse. Pas de vente ni de modification.
- `python data-tools/quran.py --build` reconstruit le fichier. Sans argument, le test compare les 6 236 versets, effectifs et divisions. Contrôle SQLite réussi.
- S25 testé sur [l’index](private/index.png), [la lecture](private/reader.png), [les actions](private/verse-menu.png), [les réglages](private/read-settings.png), [l’accès direct](private/goto.png) et [la recherche](private/search.png).
- Vue par page adaptable, sans reproduction des lignes du Mushaf imprimé. Je n’ai pas trouvé le jeu complet de polices par page et les correspondances officielles nécessaires.
- Position, marque-pages et journal sont provisoirement enregistrés dans DataStore. La vérification de recherche FTS a été faite sur PC. Aucun partage externe effectué.
