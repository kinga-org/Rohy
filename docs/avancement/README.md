# Avancement

Suivi de l'avancement de Rohy. Ce tableau de bord est mis à jour à chaque changement fusionné ;
le détail de chaque session de travail est dans un journal daté (`AAAA-MM-JJ.md`).

## État des phases

| Phase | Statut | Reste à faire |
|---|---|---|
| [01 — Fondation](../phases/01-fondation.md) | Terminée | — |
| [02 — Appairage et chiffrement](../phases/02-appairage-chiffrement.md) | Terminée | — |
| [03 — Texte Mac → Android](../phases/03-mac-vers-android.md) | Terminée | — |
| [04 — Texte Android → Mac](../phases/04-android-vers-mac.md) | Terminée | — |
| [05 — Codes de vérification vers l'ordinateur](../phases/05-prototype-otp-compagnon.md) | Étape 1 faite (Samsung + Mac) | Essai sur un vrai Windows ; étape 2 (lire le code dans la notification, POC) |
| [06 — Fiabilité et accueil Samsung](../phases/06-fiabilite-samsung.md) | En cours | Test d'endurance de 24 h |
| [07 — Cœur Rust et serveur pour le bureau](../phases/07-coeur-rust.md) | Terminée | — |
| [08 — App de bureau Windows et Linux (iced)](../phases/08-app-bureau-iced.md) | En cours | Essai sur un vrai Windows (Linux essayé : fonctionne) ; installateurs en phase 15 |
| [09 — Plusieurs ordinateurs par téléphone](../phases/09-plusieurs-ordinateurs.md) | À faire | Tout |
| [10 — Poignée d'envoi](../phases/10-poignee-envoi.md) | Terminée | — |
| [11 — Identité Lagon & Soleil, logo « La corde »](../phases/11-identite.md) | En cours (Android, Mac, Windows, Linux codés) | Essais réels sur chaque système, autres écrans Android |
| [12 — Site vitrine `rohy.kingalabs.com`](../phases/12-site-vitrine.md) | En ligne ; Guide, Confidentialité et captures en ligne (PR #32, déployé le 2026-12-01) | Envoi des fichiers dans R2 depuis le workflow de release |
| [13 — Envoi dès la copie](../phases/13-envoi-a-la-copie.md) | Terminée | — |
| [15 — Installation et mises à jour](../phases/15-installation-mises-a-jour.md) | À faire | Tout : `.msi`, Homebrew, `.deb` / AppImage, mise à jour continue (gratuit, sans signature Apple ni Windows payante) |
| [16 — Association par code court](../phases/16-association-par-code.md) | À faire | Tout : code de 6 chiffres à taper sur le téléphone (PAKE), ordinateur trouvé par Bonjour puis balayage du réseau ; remplace copier / coller le code |

## Releases

- Dernière publiée : **0.3.2**, le 2026-12-07 : correctif, un téléphone qui se reconnecte n'apparaît
  qu'une fois dans le menu (Mac, Windows, Linux).
- Avant : **0.3.1**, le 2026-12-03 : correctif, l'envoi dès la copie marche sur les Pixel
  (Android 14).
- Avant : **0.3.0** (Android, macOS, Windows, Linux), le 2026-12-03. Contenu : envoi dès la copie (option, phase 13) ; notification
  Android qu'on peut glisser pour la masquer (elle ne revient plus à chaque envoi) ; codes de
  vérification copiés envoyés seuls à l'ordinateur et effacés au bout d'une minute (phase 05).
- Avant : **0.2.0**, le 2026-11-27. Premier APK signé avec la vraie clé du propriétaire (secrets GitHub
  `ROHY_KEY*`) : passer de la 0.1.x demande de désinstaller puis de réassocier, une seule fois.
- Testé sur téléphone : Samsung S24 Ultra (Android 17), Huawei P30 Pro (Android 10), Pixel 4a 5G (Android 14). Non testés :
  Android 11 à 13, 15 et 16, `Rohy.exe` sur Windows. Bureau : l'app Linux fonctionne sur le portable du
  propriétaire.

## Backlog (docs/features)

| Fiche | Statut |
|---|---|
| [Windows et Linux](../features/windows-linux.md) | Promue en phases 07, 08 et 09 |
| [Codes de vérification](../features/codes-verification.md) | Dépend de la phase 05 |
| [Historique](../features/historique.md) | Après le MVP |
| [Images et fichiers](../features/images-fichiers.md) | Après le MVP |
| [Hors réseau local](../features/hors-reseau-local.md) | Selon la demande |

## Prochaines étapes

1. Phase 12 : envoyer un premier vrai avis depuis https://rohy.kingalabs.com.
2. Phase 11 : essayer l'identité Lagon & Soleil sur chaque système (Android clair/sombre, Mac, Windows, Linux).
3. Phase 08 : essayer `Rohy.exe` sur un vrai Windows.
4. Phase 06 : test d'endurance de 24 h, écran éteint, changement de Wi-Fi et veille du Mac.
5. Phase 15 : installateurs (`.msi`, Homebrew, `.deb` / AppImage) et mise à jour continue.
6. Phase 09 : plusieurs ordinateurs par téléphone.
7. Phase 05 : prototype des codes de vérification.
8. Clé de signature Android définitive (fin des réinstallations à chaque version).
9. Phase 16 : association par code court (avec la phase 09, qui touche aussi l'association).

## Journal

- [2026-12-17](2026-12-17.md) — phase 16 créée : association par code court à la place de copier / coller le code.

- [2026-12-07](2026-12-07.md) — menu du Mac : téléphones en double après les reconnexions, corrigé (0.3.2).
- [2026-12-04](2026-12-04.md) — phase 15 créée : installateurs et mise à jour continue, gratuit pour l'instant.
- [2026-12-02](2026-12-02.md) — notification qu'on peut masquer, codes de vérification, releases 0.3.0 et 0.3.1 (envoi dès la copie sur Pixel), POC coller un fichier dans le Finder.
- [2026-12-01](2026-12-01.md) — comparaison avec CrossPaste ; POC puis vraie fonction « Envoyer dès la copie » (phase 13), validée sur le Samsung ; site enrichi (fonctionnalités et captures, Guide, Confidentialité).
- [2026-11-27](2026-11-27.md) — tuile Ajouter / Retirer ; poignée : onglet qui glisse sans croix, déplaçable des deux côtés (barre droite) ; site vitrine en ligne (phase 12), domaine `kingalabs.com`.
- [2026-11-24](2026-11-24.md) — envoi depuis un jeu : poignée d'envoi façon Samsung (phase 10) ; piste « verre » écartée, identité Lagon & Soleil avec le logo « La corde » codée sur Android, Mac, Windows et Linux (phase 11).
- [2026-11-19](2026-11-19.md) — plantage du scan en release (R8) et plantage Android 10 corrigés, garde-fous R8, Animal Sniffer et Lint en CI ; app Mac native ; build Linux ; 0.1.2 à 0.1.4 publiées ; phase 07 terminée.
- [2026-11-18](2026-11-18.md) — étude, MVP texte dans les deux sens, premier test réel, CI dans kinga-org, début de la phase 06.
