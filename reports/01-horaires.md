# Horaires et Qibla
Les données de référence du ministère sont les [tables d’octobre](https://www.habous.gov.ma/data/horaires-2026-10.js), [novembre](https://www.habous.gov.ma/data/horaires-2026-11.js) et [décembre](https://www.habous.gov.ma/data/horaires-2026-12.js) 2026. Le [script officiel](https://www.habous.gov.ma/assets/js/prieres.js) indique GMT depuis le 20 septembre 2026. Contrôler le fuseau si la réglementation change.

Le script `python data-tools/habous.py` reconstruit les 644 lignes du fichier de référence hors APK. La commande `gradlew :prayer-engine:test` compare les 3 864 valeurs et vérifie la Qibla de Casablanca, la conversion hégirienne, l’Imsak et les limites des adhkar. Les écarts après calibrage vont de −1 à +1 minute sur cet échantillon. Le test porte sur les mêmes données que le réglage et ne valide pas les autres saisons.

| Ville | Fajr | Lever | Dohr | Asr | Maghrib | Icha |
|---|---:|---:|---:|---:|---:|---:|
| Rabat | 0 | −3 | +5 | +1 | +4 | 0 |
| Casablanca, Fès, Tanger, Agadir | 0 | −4 | +5 | +1 | +5 | 0 |
| Marrakech, Oujda | 0 | −5 | +5 | +1 | +6 | 0 |

La bibliothèque Batoul Apps adhan2 0.0.5 est sous licence MIT. La version 0.0.7 requiert une version de Kotlin plus récente que celle du projet.

Tests sur S25 réussis pour le lancement, [l’accueil](private/horaires-home.png), [le jour](private/horaires-day.png), [le détail de l’Asr](private/horaires-detail.png), la semaine et le mois. Les six heures du 16 décembre à Casablanca concordent. Le partage externe reste non déclenché. Les réglages d’alerte sont mémorisés, leur programmation ne fait pas partie de ce lot.

Boussole Android testée en [français](private/qibla-fr.png) et [arabe](private/qibla-ar.png) pour Casablanca. Direction de 93,7° et distance de 4 824 km. [Animation de calibration](private/calibration.png) ouverte. La vibration à l’alignement nécessite une rotation physique du téléphone et reste à vérifier.

Premier démarrage testé sur le S25, [bienvenue](private/welcome.png), [choix du lieu](private/place.png) et [autorisations](private/permissions.png). Casablanca est la ville de démonstration. Aucun accès à la localisation n’a été demandé. L’import Atlas est encore à faire. La vue d’import affiche provisoirement un état vide.

[Permissions après validation utilisateur](private/permissions-ok.png). [Réglages](private/settings.png) et [silence 20/40 minutes](private/silence.png). [Alarme manuelle](private/alarm-test.png) reçue après six secondes, puis [retour à l’accueil](private/alarm-after.png). Test avec son système et gain 10 %, arrêt après 4,5 secondes. Aucun service audio Salat actif ensuite. Adhans réguliers, silence automatique et rappels laissés désactivés. Son au haut-parleur, écran verrouillé, changement de fuseau et redémarrage non vérifiés.

Le [diagnostic interne](private/provider.png) lit 12 h 31 dans content://com.tsouli.salat.prayer/next. Le fournisseur vérifie la signature du demandeur. Android référence NextReceiver. Le placement réel sur le lanceur reste à vérifier. Le widget utilise la couleur du ciel, sans le dessin de la mosquée. Aucune lecture du stockage privé Atlas ni modification d’Atlas. Il reste à obtenir un export ou une interface de lecture pour l’import, et des fichiers d’adhan avec leur provenance pour les sons intégrés. Les sons système et le choix de fichier local sont disponibles. Les options de rappel en conditions réelles et de silence n’ont pas été activées.
