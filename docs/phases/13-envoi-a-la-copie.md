# Phase 13 — Envoi dès la copie (Android)

**Statut :** fonctionne sur le Samsung (2026-12-01) ; reste l'essai sur le Huawei et l'APK téléchargée

## Objectif
Le texte copié sur Android arrive sur l'ordinateur sans geste en plus : on touche « Copier », c'est
parti. C'est le point faible de toute la concurrence (KDE Connect, CrossPaste, Pushbullet : un geste,
un PC ou le root). Sans root.

## Pourquoi c'est possible
POC du 2026-12-01 (`docs/research/poc-envoi-a-la-copie.md`, PR #30 brouillon) : sur le S24 Ultra
(Android 17), un service d'accessibilité repère le message « Copié » du système, puis une fenêtre de
1 px qui prend le focus lit le presse-papiers. 5 copies sur 5 envoyées en environ 0,2 s, même depuis un
jeu, sans effet visible.

Pistes écartées (voir le POC) : READ_LOGS par ADB et Shizuku (PC ou app en plus, fragiles), clavier
Rohy (remplace le clavier Samsung). Le menu de sélection « Envoyer à l'ordinateur » existe déjà.

## Maquette
Canvas « Rohy Android — refonte » (https://claude.ai/artifact/EytQs4bmUWfonPhdtqfp16), rangée
« Envoyer dès la copie (phase 13) » : ligne de l'accueil (éteint, actif, coupé par Android), écran
d'activation, aide « Paramètre restreint », et la note des règles.

## Décisions du propriétaire
- Piste A, service d'accessibilité (2026-12-01).
- Mots de passe et codes : **envoi automatique → jamais un contenu marqué sensible** ; geste volontaire
  (tuile, poignée, partage, menu de sélection) → envoyé, l'utilisateur l'a demandé.
- Conception ci-dessous validée telle quelle.

## Périmètre
- **Accueil :** nouvelle ligne en tête d'« Envoyer plus vite », « Envoyer dès la copie », avec un
  interrupteur, **éteint par défaut**. Poignée, tuile, menu de sélection et partage restent.
- **Écran d'activation**, sur le modèle de celui de la poignée : démo, trois garanties (rien n'est lu
  sans copie ; les mots de passe ne partent pas ; on éteint quand on veut), bouton « Ouvrir les
  réglages d'accessibilité », aide pour « paramètre restreint » (Android 13+, APK hors Play Store) avec
  un bouton vers les infos de l'app. L'interrupteur reflète l'état réel du service.
- **Repérage :** message « Copié » (aperçu du presse-papiers d'Android 13+, toasts Samsung et autres
  langues) ; appui sur un bouton ou une entrée de menu « Copier » (seule voie sur Android 10-12).
  Sur Pixel (Android 14), l'aperçu n'a ni le mot « Copié » ni « ClipboardOverlay » dans son nom :
  Rohy reconnaît alors une nouvelle fenêtre de System UI dont le seul texte est l'aperçu
  (`CopySignals.systemOverlay`). L'aperçu n'est jamais gardé ni noté.
- **Lecture :** fenêtre d'accessibilité de 1 px qui prend le focus ; repli : activité invisible (comme
  la tuile).
- **Règles d'envoi :** jamais un texte sensible ; jamais un texte qui vient d'arriver de l'ordinateur
  (anti-écho) ; pas deux fois de suite le même texte ; rien si aucun ordinateur n'est connecté (pas de
  file d'attente : une copie ancienne ne doit pas partir plus tard) ; rien si l'interrupteur est éteint.
- **Retour :** pas de notification à chaque envoi ; le bandeau de l'accueil affiche « Dernier envoi » et
  le Journal note chaque envoi automatique, sans le texte.
- **Textes à corriger :** l'écran de la poignée (« Rohy ne lit le presse-papiers que quand tu touches
  Envoyer ») et la note de la maquette (« Android 10+ interdit de savoir quand tu copies »).

## Hors périmètre
- Google Play : distribution par le site et GitHub seulement. Les services d'accessibilité qui ne
  servent pas au handicap demandent une déclaration Play et peuvent être refusés ; à revoir si l'app
  y va.
- Images et fichiers copiés : texte seulement, comme le reste de Rohy.

## Laissé au développeur
- Liste exacte des mots « Copier » / « Copié » reconnus (tests unitaires). Pas d'identifiants de vues : le service ne lit pas le contenu des fenêtres (`canRetrieveWindowContent="false"`).
- Délais (lecture 150 ms après le signal, abandon du focus après 400 ms, fenêtre anti-écho).
- Découpage du code entre le service, les règles pures testables et l'écran.

## À vérifier sur les téléphones
- Samsung S24 Ultra : envoi dans les apps courantes, mot de passe copié depuis un gestionnaire (ne part
  pas), texte reçu du Mac (ne repart pas), batterie sur une journée.
- Huawei P30 Pro (Android 10) : repérage par le bouton « Copier » seulement.
- APK téléchargée depuis le site : parcours « paramètre restreint » de bout en bout.

## Résultats (2026-12-01, Samsung S24 Ultra, Android 17, build de test « Rohy test »)
- Copies dans plusieurs apps : repérées par le message « Copié » du système et envoyées (journal :
  « Envoi automatique (79 / 102 / 2 148 caractères) »), environ 0,2 s, sans effet visible.
- Mot de passe copié depuis un gestionnaire : pas envoyé. Texte reçu du Mac : pas renvoyé. Interrupteur
  éteint : rien ne part. Écrans conformes à la maquette, en clair et en sombre (propriétaire).
- « Ouvrir les réglages d'accessibilité » : Android refuse aux apps la page d'un seul service et ouvre la
  liste Accessibilité ; One UI range Rohy dans « Applications installées ». La phrase sous le bouton
  l'indique maintenant (app et maquette).
- Relecture de la branche : seul le texte part (jamais une image ni un fichier), une erreur du service
  ne peut plus arrêter la synchronisation, les notifications des autres apps ne déclenchent rien, un
  seul « dernier texte synchronisé » sert d'anti-écho et d'anti-doublon dans les deux sens, rien n'est
  lu hors connexion.
- Builds de test : paquet `app.rohy.debug`, nom « Rohy test », installés à côté de la vraie app.

## Pixel 4a 5G, Android 14 (2026-12-03)
- Rohy 0.3.0 : aucune copie repérée. La vignette du presse-papiers arrive comme une fenêtre
  `android.widget.FrameLayout` de `com.android.systemui`, avec un seul texte (l'aperçu de la copie),
  sans « Copié ». Le bouton « Copier » de la barre flottante de Chrome n'envoie aucun clic.
- Correctif : `CopySignals.systemOverlay` (Android 13+, System UI, `FrameLayout`, un seul texte, pas un
  changement de contenu). Volet des notifications (plusieurs textes) et écran de verrouillage
  (changement de contenu) exclus. Essai sur le Pixel (build de test) : 2 copies sur 2 repérées et
  envoyées.
- Limite : chaque fabricant affiche autre chose. Piste suivante : autorisation `READ_CLIPBOARD` donnée
  une fois par ADB (sans root), puis un test « Copie ce texte » à l'activation.
- Rohy 0.3.1 (version publiée, APK du site) essayé par le propriétaire sur le Pixel : marche très bien.

## Autres signes essayés (2026-12-03), aucun retenu
- Nom de la fenêtre : `dumpsys window` (ADB) appelle la vignette du Pixel `ClipboardOverlay`, mais
  l'accessibilité la donne sans titre et sans nom interne (`viewIdResourceName`) : rien de fiable à lire
  depuis Rohy.
- Samsung S24 Ultra (Android 17, One UI 9) : pas de vignette `ClipboardOverlay`, seulement sa bulle
  `Toast` « Copié », déjà reconnue ; le menu de sélection est un `PopupWindow`.
- Avec le droit de lire le contenu des fenêtres (`canRetrieveWindowContent`), Chrome signale l'appui sur
  « Copier » (3 sur 3 dans le build de test). Pas retenu pour l'instant : avertissement plus fort à
  l'activation, examen Google Play, Chrome peut-être plus lent.
- Barre de sélection (Copier, Coller…) + relecture du presse-papiers quand elle se ferme : écartée par le
  propriétaire, un jeu ou une app qui dessine son propre bouton copier n'en a pas.
- Autorisation `READ_CLIPBOARD` par ADB : écartée, trop technique pour les utilisateurs.
- Pour les boutons copier maison, restent la tuile, la poignée et le partage.

