# Site vitrine : fonctionnalités, captures, Guide et Confidentialité — conception

**Date :** 2026-12-01 · **Phase :** 12 (site vitrine) · **Statut :** structure validée par le propriétaire

## Pourquoi
Le propriétaire (2026-12-01) : le site est trop minimal. Il n'explique pas ce que l'app sait faire, ne
montre aucune capture et n'a aucune documentation. Un visiteur doit pouvoir comprendre les façons
d'envoyer un texte, se rassurer sur la vie privée et installer Rohy seul, sans tomber dans un piège
(paramètre restreint d'Android, Gatekeeper, SmartScreen).

## Buts
- Montrer l'app réelle : captures du téléphone et du Mac, plus un court clip « copie → arrive ».
- Expliquer chaque façon d'envoyer, en disant franchement ce qui est publié et ce qui arrive bientôt.
- Une page Confidentialité qui dit ce que Rohy lit, ne lit jamais, et pourquoi il demande l'accessibilité.
- Un Guide d'installation et d'association pas à pas, avec FAQ et dépannage.
- Tout en anglais (défaut) et en français (`/fr/`).

## Hors buts
- Pas de blog, pas de documentation développeur (le protocole reste dans `docs/protocol.md`, lien seulement).
- Pas de mode sombre (prévu plus tard dans la phase 12).
- Pas de nouvelles fonctions côté apps.

## Anti-buts (échec même si ça marche)
- Annoncer comme publiée une fonction qui ne l'est pas (envoi dès la copie : dans `main`, pas dans la
  0.2.0 ; codes de vérification : branche `feat/verification-codes`, non fusionnée).
- Une capture qui montre des données personnelles (seulement des textes de démo).
- Promettre une sécurité non prouvée : le protocole n'est pas audité, la page le dit.
- Un en-tête qui ne tient plus sur une ligne sur téléphone.

## Approches envisagées
**Structure.**
- A (choisie par le propriétaire) : accueil enrichi (section fonctionnalités avec captures) + page Guide
  (FAQ en bas) + page Confidentialité. Moins de clics, FAQ à côté des problèmes d'installation.
- B : accueil court + 4 pages (Fonctionnalités, Guide, Confidentialité, FAQ). En-tête trop chargé.

**Captures.**
- 1 (choisie) : vraies captures (adb `screencap` sur le Samsung, `screencapture` sur le Mac), texte de
  démo, dans un cadre CSS simple ; clip MP4 muet en boucle. Exact, mais à refaire quand l'app change.
- 2 : écrans redessinés en HTML d'après les maquettes. Écarté : ce n'est pas l'app réelle.

## Ce qui est décidé
### Navigation
- En-tête (ordinateur) : Fonctionnalités (ancre `#features` de l'accueil), Guide, Nouveautés, Avis,
  puis EN | FR et « Télécharger ». Téléphone : tout dans le menu, comme aujourd'hui.
- Pied de page : Guide, Confidentialité, Nouveautés, Avis.
- Lien vers Confidentialité depuis la carte « Chiffré de bout en bout » de l'accueil.

### Accueil — nouvelle section « Ce que Rohy sait faire » (après le héros)
Chaque fonction : titre, deux lignes, une capture. Badge pour ce qui n'est pas publié.
- Ordinateur → Android : tout texte copié sur l'ordinateur arrive dans le presse-papiers du téléphone.
- Tuile Réglages rapides « Envoyer ».
- Poignée sur le bord de l'écran (glisser pour envoyer, même depuis un jeu).
- Partager → Rohy, et menu de sélection « Envoyer à l'ordinateur ».
- Envoi dès la copie (option, éteinte par défaut) — badge « Prochaine version ».
- Codes de vérification : le code copié arrive sur l'ordinateur, s'efface au bout de 60 s — badge « Bientôt ».
- Clip « copie → arrive » en tête de section (vidéo muette, boucle, `playsinline`, sans lecture auto
  si l'utilisateur demande moins d'animations ; image fixe en repli).

### Page Guide (`/guide/`, `/fr/guide/`)
1. Installer sur Android : télécharger l'APK, autoriser l'installation ; Android 10 ou plus.
2. Installer sur Mac : décompresser, glisser dans Applications, première ouverture par clic droit → Ouvrir.
3. Installer sur Windows : SmartScreen → « Informations complémentaires » → « Exécuter quand même ».
4. Installer sur Linux : extraire, lancer `./rohy` ; sous GNOME, extension AppIndicator.
5. Associer : sur l'ordinateur « Associer un téléphone », scanner le QR code avec l'app.
6. Activer l'envoi dès la copie (badge « Prochaine version ») : Accessibilité → « Applications
   installées » → Rohy ; Android 13+ avec une APK hors Play Store : « Paramètre restreint », passer par
   les infos de l'app → ⋮ → « Autoriser les paramètres restreints ».
7. FAQ et dépannage (accordéons `<details>`) : rien n'arrive (même Wi-Fi, réseau invité/isolation des
   clients), Samsung/Huawei qui coupent l'app en arrière-plan, GNOME Wayland (envoyer depuis le menu de
   l'icône), mise à jour depuis la 0.1.x (désinstaller puis réassocier), pourquoi Android ne peut pas
   tout envoyer seul, plusieurs ordinateurs (pas encore), images et fichiers (pas encore).

### Page Confidentialité (`/privacy/`, `/fr/privacy/`)
- Ce que Rohy lit : le texte que tu copies ou envoies, au moment où tu le fais.
- Ce que Rohy ne lit jamais : le contenu des écrans (`canRetrieveWindowContent="false"`), images,
  fichiers, mots de passe marqués secrets en envoi automatique.
- Où ça passe : réseau local seulement, directement d'un appareil à l'autre, aucun serveur, aucun compte,
  aucune statistique.
- Chiffrement : X25519, HKDF-SHA256, ChaCha20-Poly1305 ; clés créées sur l'appareil, jamais exportées ;
  association par QR code. Limites dites : non audité, pas de confidentialité persistante.
- Pourquoi l'accessibilité : seule façon sans root de savoir qu'un texte vient d'être copié ; option
  éteinte par défaut ; distribution hors Google Play.
- Secrets reçus sur l'ordinateur : Mac hors de l'historique des gestionnaires de presse-papiers,
  notification « Contenu masqué ».
- Le site lui-même : avis (prénom facultatif, Turnstile), pas de traceur publicitaire.
- Lien vers `docs/protocol.md` et le code source sur GitHub (dépôt `kinga-org/Rohy`, public).

### Captures (avec l'accord du propriétaire, texte de démo seulement)
Samsung (adb `screencap` en débogage sans fil, adresse donnée par le propriétaire) : accueil de l'app,
poignée ouverte, tuile dans les réglages rapides, menu de sélection « Envoyer à l'ordinateur ».
Mac (`screencapture`) : menu de la barre des menus, notification « Reçu de … ». « Contenu masqué »
seulement si un build de `feat/verification-codes` est installé, sinon plus tard.
Format : WebP (repli PNG), largeur fixe, rangés dans `site/public/screens/`, texte alternatif FR/EN.

## Contraintes
- Next.js export statique, textes dans `src/content/i18n.ts`, type `Page` étendu (`guide`, `privacy`),
  `sitemap.xml` mis à jour, tests Vitest.
- Maquette d'abord : canvas « Rohy — site vitrine », nouveaux écrans Guide, Confidentialité, section
  fonctionnalités de l'accueil, version téléphone du Guide, menu téléphone mis à jour.
- Couleurs et Inter de la phase 11, composants existants (pilules, cartes arrondies).

## Laissé au développeur
- Découpage des composants (une carte de fonctionnalité, un cadre de capture réutilisable).
- Poids des images et de la vidéo (cible : moins de 1 Mo pour le clip).
- Formulation exacte de la FAQ, relue par le propriétaire sur la maquette.
