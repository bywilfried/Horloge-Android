# Suivi des commits upstream — Horloge Android

Dernière mise à jour : **28 décembre 2026**.

Source : [BlackyHawky/Clock, branche main](https://github.com/BlackyHawky/Clock/tree/main).
Branche de travail du fork : [dev/next-version](https://github.com/bywilfried/Horloge-Android/tree/dev/next-version).

## Points de référence

- Ancêtre commun avant cet audit : `25649c47b8476ccb2743b9abf58cb036a13d9fdb`.
- État du fork avant portages, identique à main : `a17bbb07034c345827ba41164ee4316df18dc7c1` (1.2.1).
- État du fork après portages et correctif de compilation : `0bcbd45264a699b9baf46f8fa1fe21928eefb57b`.
- Checkpoint upstream audité : `49889d4610b47a52900ae73a3d9ccb55bfc507d7` (9 commits depuis l'ancêtre commun).
- Build de validation : [DEV #55](https://github.com/bywilfried/Horloge-Android/actions/runs/52313468311), réussi (compilation, signature et génération de l'APK). Aucun test sur appareil dans cet audit.

La fusion historique de type `ours` enregistre le checkpoint upstream dans l'ascendance du fork **sans importer son arbre de fichiers**. Les modifications applicatives sont déjà présentes via les portages identifiés ci-dessous. Le compteur « behind » ne signifie pas que tous les changements ont été implémentés : les écarts intentionnels et les reports restent suivis ici. La branche main du fork n'a pas été modifiée lors de la création de ce checkpoint ; son intégration est prévue avec la version 1.3.0.

## Statuts et méthode

- **Intégré** : objectif upstream repris, référence du portage et validation consignées.
- **Adapté** : objectif repris avec des écarts intentionnels pour préserver le fork ; les résidus sont documentés.
- **Déjà présent** : équivalent vérifié, pas de duplication.
- **À intégrer / à adapter** : décision positive encore non exécutée.
- **Reporté** : non repris pour l'instant, motif et conditions de réexamen explicites.
- **Écarté / rejeté** : non-portage délibéré ; à réexaminer seulement si le besoin produit change.
- **Remplacé / annulé** : patch intermédiaire obsolète, avec référence de succession.

Pour chaque audit ultérieur, analyser seulement les nouveaux commits depuis le dernier checkpoint et réexaminer les reports lorsque leurs conditions sont remplies. Conserver les lignes historiques, les références upstream et fork, les motifs et le niveau de validation. Toute nouvelle fusion historique doit être précédée de décisions explicites sur toutes les références concernées et vérifier que l'arbre applicatif ne change pas. Ne jamais utiliser un compteur GitHub à zéro comme preuve de parité fonctionnelle.

## Bilan — 9 références du 28 décembre 2026

- Intégré : 5
- Adapté : 3
- Reporté : 1
- Déjà présent, à intégrer, à adapter, écarté ou remplacé au niveau du commit entier : 0

**8 changements couverts par le fork ; 1 report volontaire.** Les exclusions partielles (SDK et AndroidX Core notamment) sont suivies dans la ligne correspondante.

| Commit upstream | Objet | Statut | Décision / référence fork |
|---|---|---|---|
| [07a4738](https://github.com/BlackyHawky/Clock/commit/07a473824f0f2a0bdf64d7c38890d8190b882395) | Optimisation des panneaux d'édition et du cache des sonneries | Adapté | [2371ce0](https://github.com/bywilfried/Horloge-Android/commit/2371ce0297a1019992eb310d412cb659ae671191), puis [0bcbd45](https://github.com/bywilfried/Horloge-Android/commit/0bcbd45264a699b9baf46f8fa1fe21928eefb57b). Préserve la sélection Spotify/WebRadio, les diagnostics et le secours audio, l'aperçu des sources et la restauration personnalisée. Correction graphique upstream a2b8b80 reprise également. |
| [aa2f433](https://github.com/BlackyHawky/Clock/commit/aa2f433ad78a35a4f9ed96f20db0b0b09445da6c) | Affichage du symbole de synchronisation entre catégories d'alarmes | Intégré | [fdf094f](https://github.com/bywilfried/Horloge-Android/commit/fdf094f164e2abfdbb225c45962e309ed4fbaa46). Recherche globale des intitulés synchronisés ; affichage de la prochaine occurrence du fork préservé. |
| [d2c437b](https://github.com/BlackyHawky/Clock/commit/d2c437b6690a45e9c003eacc1c4c9aa66ea43f90) | Agrandissement du bouton de suppression des minuteurs | Intégré | [b0a0735](https://github.com/bywilfried/Horloge-Android/commit/b0a0735481041e998735a179eb761efacbde9864). Zone de 32 dp et visibilité corrigée ; grille compacte du fork conservée. |
| [a6da074](https://github.com/BlackyHawky/Clock/commit/a6da074b4f2d526e63ec53e84b444f345e3911f1) | Uniformisation AM/PM dans les notifications d'alarmes | Intégré | [04823a3](https://github.com/bywilfried/Horloge-Android/commit/04823a3c91afb757ea0df9203c8608161b0d3c5a). Le format 24 h reste inchangé. |
| [4b1bf14](https://github.com/BlackyHawky/Clock/commit/4b1bf14ab1fbe1640c208f9c3a2c5011aceb0dde) | Remplacement des sonneries intégrées et migration | Reporté | Gain principalement sonore ; le patch remplace aussi le secours audio, intervient sur la restauration et utilise un ancien identifiant numérique de ressource propre à l'upstream. Conserver les sonneries actuelles et ne pas copier la migration telle quelle. Réexaminer si le changement sonore est souhaité : vérifier les URI de ressources DEV/release, les copies Direct Boot, les sonneries par minuteur, les sauvegardes et les fallbacks Spotify/WebRadio ; tester appel en cours, redémarrage avant déverrouillage, erreur de lecture et mise à jour depuis la release 1.2.1. Les améliorations de diagnostic peuvent être étudiées séparément. |
| [09a032a](https://github.com/BlackyHawky/Clock/commit/09a032ae9b2c31a5118416360346a05e987864e0) | Accès à l'écran externe Motorola pliable | Intégré | [c7cc83a](https://github.com/bywilfried/Horloge-Android/commit/c7cc83a6b33bdee78404300a322d6042fcc0b862) ; traduction française ajoutée dans [370f09e](https://github.com/bywilfried/Horloge-Android/commit/370f09e4879838b665a243502c3afa7c5fac769c). Carte conditionnelle Android 12+ et disponibilité du réglage Motorola ; autorisation Spotify préservée. Rendu sur un Motorola compatible à vérifier ; autres locales peuvent utiliser le texte anglais de repli. |
| [9bc50af](https://github.com/BlackyHawky/Clock/commit/9bc50af7302d81c51bc0bd65f376cbd89690f5bb) | Abandon Android 6 et mise à jour des dépendances | Adapté | [370f09e](https://github.com/bywilfried/Horloge-Android/commit/370f09e4879838b665a243502c3afa7c5fac769c). minSdk 23 → 24, suppression du code Android 6, Media3 exoplayer/common/HLS 1.11.1 → 1.11.2. **Report partiel** : AndroidX Core 1.20.0 et SDK 37 non repris ; Core 1.17.0, compileSdk/targetSdk 36 conservés pour respecter la configuration du fork. Réexaminer sur un lot SDK dédié après vérification des contraintes des dépendances, notifications, permissions et alarmes sur API 30/31/33/34/36 et SDK plus récent. La variante de notification compatible SDK 36 et la dépendance HLS sont conservées. |
| [a2b8b80](https://github.com/BlackyHawky/Clock/commit/a2b8b806ae287bfd94e0b29b5e18070ab933760d) | Couleur de fond des minuteurs expirés | Intégré | [0b46807](https://github.com/bywilfried/Horloge-Android/commit/0b4680730e2c6044baf3636a386e2e93b973a174). Correctif associé à 07a4738, résolution des couleurs après application du thème. |
| [49889d4](https://github.com/BlackyHawky/Clock/commit/49889d4610b47a52900ae73a3d9ccb55bfc507d7) | Langue des messages temporaires (toasts) | Adapté | [098553e](https://github.com/bywilfried/Horloge-Android/commit/098553ed0a9366ec5091ed1a0ee29bfa2e5b4ea8). Préserve le feedback de restauration avec rollback, adapte les appels du fork et localise le texte de report d'alarme. |

### Écarts et validation

Les incréments upstream de version/build sont écartés : le versionnement, les identifiants application, les variantes DEV/release et la signature suivent le fork. La version reste 1.2.1 (versionCode 2046). Aucun remplacement de sonnerie intégré, aucun passage automatique au SDK 37.

Le [premier build DEV #54](https://github.com/bywilfried/Horloge-Android/actions/runs/52313011307) a échoué sur des signatures graphiques modifiées et deux références à RingtoneManager dans l'aperçu audio du fork. Le correctif [0bcbd45](https://github.com/bywilfried/Horloge-Android/commit/0bcbd45264a699b9baf46f8fa1fe21928eefb57b) adapte ces appels ; le build #55 est réussi. Les tests fonctionnels restent à effectuer : fluidité des panneaux, répétition et synchronisation des alarmes, alarmes locales/Spotify/WebRadio, secours en cas d'échec, après redémarrage, état téléphone verrouillé, import/export et rollback, grille des minuteurs et thèmes, notifications et changement de langue. Priorité au Galaxy S10 (Android 11) et à des modèles Android plus récents, dont un pliable si disponible.

Règle produit durable : Horloge Android est la référence fonctionnelle du fork. Ne pas remplacer ses sources audio, mécanismes de secours et diagnostics, options par alarme, icônes, grille des minuteurs, import/export ou intégration F-Droid sans justifier le bénéfice et préserver les comportements existants.

## Préparation de la version 1.3.0 — 29 décembre 2026

- La version du fork passe à 1.3.0 (versionCode 2047) ; les choix et reports upstream ci-dessus restent inchangés.
- Compléments propres au fork : édition directe des durées, suppression confirmée par glisser-déposer, cartes compactes stables et restauration des notifications/échéances après mise à jour.
- [DEV #61](https://github.com/bywilfried/Horloge-Android/actions/runs/52367933130) et [DEV #62](https://github.com/bywilfried/Horloge-Android/actions/runs/52370263773) réussis. L'utilisateur a confirmé les deux dispositions compactes et la restauration des notifications sur son appareil. Les autres scénarios de validation upstream ne sont pas déclarés testés.
