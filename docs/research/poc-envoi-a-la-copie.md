# POC : envoyer à l'ordinateur dès qu'on touche « Copier » (2026-12-01)

## Question

Peut-on envoyer le texte copié sur Android vers l'ordinateur sans geste en plus (ni tuile, ni poignée),
sans root, alors qu'Android 10+ ne laisse lire le presse-papiers qu'à l'app au premier plan ou au
clavier actif ?

## Pistes étudiées

| Piste | Repérer la copie | Lire | Retenue |
|---|---|---|---|
| A. Service d'accessibilité | message « Copié » ou bouton « Copier » | fenêtre de 1 px qui prend le focus | **Oui, testée** |
| B. READ_LOGS par ADB | journal système | focus | Non : PC une fois, fragile |
| C. Shizuku | journal système | focus ou shell (à vérifier) | Non : app en plus, à relancer |
| D. Clavier Rohy | le clavier voit chaque copie | autorisé | Non : remplace le clavier Samsung |
| E. « Envoyer au Mac » dans le menu de sélection | choix de l'utilisateur | texte fourni | Existe déjà |

## Ce que fait le POC

Branche `poc/copy-accessibility`, build de test seulement (`app.rohy.poc`, « Rohy POC »), installée à
côté de la vraie app ; rien dans les releases.

- `CopyWatchService` (service d'accessibilité) écoute les clics, les changements de fenêtre, les
  toasts et les annonces. `CopySignals` décide si c'est une copie : appui sur « Copier » / « Copy »
  (texte, description ou id de la vue), ou message « Copié » (Android 13+, Samsung, autres langues).
- 150 ms après, il lit le presse-papiers : d'abord directement (refusé par Android), puis depuis une
  fenêtre d'accessibilité de 1 px qui prend le focus, enfin, si elle n'a pas le focus en 400 ms, depuis
  une activité invisible (comme la tuile).
- Un texte marqué sensible n'est jamais envoyé ; le même texte n'est pas renvoyé deux fois de suite.
- Chaque essai va dans le Journal de l'app (« POC copie : … ») et dans logcat (`RohyCopyPoc`), sans le
  texte copié.

## Résultats sur le Samsung S24 Ultra (Android 17, One UI)

Service activé à la main dans Accessibilité ; APK installée par `adb` (débogage sans fil).

- 5 copies sur 5 repérées, lues et envoyées : Réglages, Chrome, WhatsApp, Samsung Notes, Gmail, et un
  jeu (le propriétaire).
- Signal utilisé : toujours le message « Copié » de `com.android.systemui` (aperçu du presse-papiers
  d'Android 13+), qui s'affiche quelle que soit l'app. Le repérage du bouton « Copier » n'a pas servi.
- Lecture directe : refusée à chaque fois (`Denying clipboard access to app.rohy.poc, application is
  not in focus`). Fenêtre de 1 px : lecture réussie à chaque fois, environ 60 ms. L'activité de
  secours n'a jamais servi.
- Délai copie → envoi : environ 0,2 s. Aucun effet visible selon le propriétaire : pas de clavier
  fermé, pas de clignotement.
- Au passage : Chrome, Facebook, Google Play Services et Xender tentent de lire le presse-papiers en
  arrière-plan à chaque copie et sont refusés.

## Reste à vérifier

1. Mot de passe copié depuis un gestionnaire : doit être marqué sensible et ne pas partir.
2. Huawei P30 Pro (Android 10) : pas d'aperçu « Copié » du système ; seul le repérage du bouton
   « Copier » peut servir.
3. APK téléchargée (pas installée par `adb`) : Android 13+ bloque l'activation tant que l'utilisateur
   n'a pas touché « Autoriser les paramètres restreints » dans les infos de l'app. Parcours à guider.
4. Google Play : les services d'accessibilité qui ne servent pas au handicap demandent une
   déclaration et peuvent être refusés. Hors Play Store, pas de contrainte.
5. Batterie sur une journée, et comportement si l'app copie elle-même (texte reçu du Mac).
