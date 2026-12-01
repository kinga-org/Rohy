# Phase 05 — Codes de vérification vers l'ordinateur

**Statut :** étape 1 conçue et validée par le propriétaire (2026-12-01) ; étape 2 (zéro geste) plus tard

## Objectif
Ne plus jamais recopier un code de vérification chiffre par chiffre : le code copié sur le téléphone
arrive tout seul dans le presse-papiers du Mac ou du PC (propriétaire, 2026-12-01 : « ça me gêne quand
je dois taper les chiffres un par un »).

## Étape 1 — Les codes passent par l'envoi dès la copie (décidée)
La phase 13 repère déjà « Copier le code » de Messages, mais Messages marque le code secret et la règle
« un secret ne part jamais seul » le bloque. Le propriétaire a choisi de changer la règle.

### Nouvelle règle (remplace celle de la phase 13 pour les codes)
- Un texte marqué secret **qui ressemble à un code de vérification** part tout seul, marqué secret.
  Code = une fois les espaces et tirets retirés, 4 à 8 chiffres ; le texte d'origine n'a que des
  chiffres, des espaces et des tirets, 12 caractères au plus.
- Tout autre texte marqué secret (mots de passe…) ne part toujours jamais seul. Par un geste volontaire
  (tuile, poignée, partage), il part comme avant.
- Rohy ne peut pas distinguer un code d'un PIN de même forme (Android dit seulement « secret ») : un PIN
  de 4 à 8 chiffres copié depuis un gestionnaire part donc aussi, puis s'efface après 60 s. Choix A du
  propriétaire (2026-12-01) ; le bloquer empêcherait aussi les codes.
- Un code non marqué secret (chiffres copiés à la main) part comme un texte normal (règle inchangée).
- Toujours rien si l'interrupteur est éteint, hors connexion, ou si c'est le dernier texte synchronisé.
- Journal : « Code de vérification envoyé » (jamais le code).

### Côté ordinateur (pour tout texte reçu marqué secret)
- Mac : déjà écrit avec `org.nspasteboard.ConcealedType` (hors de l'historique des gestionnaires de
  presse-papiers) et notification « Contenu masqué ». Nouveau : effacé au bout de 60 s si le
  presse-papiers n'a pas changé entre-temps.
- Windows / Linux : écrit en excluant l'historique (Windows : « ExcludeClipboardContentFromMonitorProcessing »
  et historique Windows ; Linux : indice « mot de passe » pour KDE), via les options d'`arboard` ;
  effacé au bout de 60 s si le presse-papiers contient toujours ce texte.

### Textes à changer (maquette puis app)
- Écran d'activation, 2e garantie : « Les mots de passe ne partent jamais seuls. Un code de vérification
  part, puis s'efface de l'ordinateur au bout d'une minute. »
- `docs/protocol.md`, « Hygiène des secrets » : la règle des codes et l'effacement à 60 s.

### Hors étape 1
- Lire le code dans la notification du SMS sans rien toucher (étape 2).
- Codes avec des lettres (ex. « 4F7K-92QX ») : non reconnus comme codes, donc bloqués s'ils sont
  marqués secrets (la tuile reste possible).

## Étape 2 — Zéro geste (plus tard, POC)
Le service d'accessibilité voit les notifications : un POC dira si Android 15+ y masque le code. Si oui,
on s'en tient à l'étape 1. Les pistes d'origine de cette phase (association `CompanionDeviceManager`,
repli ADB `appops set <pkg> RECEIVE_SENSITIVE_NOTIFICATIONS allow`) restent notées ici, jugées plus
lourdes pour peu de gain. Jamais de permission `RECEIVE_SMS`.

## Dépendances
Phase 13 (envoi dès la copie), phase 02.
