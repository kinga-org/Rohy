# Phase 15 — Installation et mises à jour

**Statut :** à faire (créée le 2026-12-04)

## Objectif
Installer Rohy sur l'ordinateur comme une app normale, puis recevoir les nouvelles versions sans
retourner sur le site : installateur Windows, Homebrew sur macOS, paquets Linux, et une mise à jour
continue sur les trois systèmes.

## Décision du propriétaire (2026-12-04)
- **Gratuit pour l'instant** : pas de compte développeur Apple (99 $/an, notarisation) ni de
  certificat de signature Windows. L'app Mac garde sa signature « ad hoc ».
- Conséquences acceptées : au premier lancement, macOS affiche « développeur non identifié » et
  Windows SmartScreen « Windows a protégé votre ordinateur ». Le guide du site explique comment passer.
- Les installateurs `.msi` et `.deb` / AppImage, prévus en phase 08, sont faits ici.

## Périmètre

| Système | Installation | Mise à jour continue |
|---|---|---|
| Windows | installateur `.msi` | vérification au lancement + téléchargement du nouvel installateur ; winget en option |
| macOS | dépôt Homebrew à nous (`kinga-org/homebrew-rohy`, `brew install --cask kinga-org/rohy/rohy`) | Sparkle (flux `appcast.xml`, archives signées EdDSA) ; `brew upgrade` pour ceux qui passent par Homebrew |
| Linux | `.deb` et AppImage | AppImage : mise à jour intégrée (zsync) ; `.deb` : avis « nouvelle version » dans le menu |

- Le dépôt GitHub est privé : les flux de mise à jour et les fichiers sont servis par le site
  (`rohy.kingalabs.com`, bucket R2 `rohy-downloads`), comme les téléchargements actuels.
- Un seul fichier de version (`latest.json` : version, date, fichiers par système, empreinte SHA-256),
  publié avec chaque release, sert de source à toutes les apps de bureau.
- Les mises à jour restent sous contrôle de l'utilisateur : Rohy propose, l'utilisateur accepte.
  Interrupteur « Chercher les mises à jour » dans le menu.
- Android n'est pas dans cette phase : APK du site aujourd'hui, Play Store ensuite.

## Dépendances
Phase 08 (app de bureau), phase 12 (site et R2), workflow `release.yml`.

## Tâches
- [ ] Vérifier les règles du moment : Homebrew (dépôts tiers et apps non signées), Sparkle avec une
      signature ad hoc, winget avec un installateur non signé.
- [ ] Windows : `.msi` (WiX) construit par `release.yml`, raccourci menu Démarrer, lancement à
      l'ouverture de session en option, désinstallation propre.
- [ ] macOS : cask dans `kinga-org/homebrew-rohy`, mis à jour par `release.yml` à chaque tag.
- [ ] macOS : Sparkle dans l'app Swift, clé EdDSA en secret GitHub, `appcast.xml` publié dans R2.
- [ ] Linux : `.deb` et AppImage (zsync) construits par `release.yml`.
- [ ] `latest.json` généré par `release.yml` et envoyé dans R2 avec les fichiers.
- [ ] App de bureau (iced) : vérification de `latest.json` au lancement puis une fois par jour, avis
      dans le menu, téléchargement vérifié par SHA-256.
- [ ] Envoi des fichiers dans R2 depuis le workflow de release (aujourd'hui `upload-release.sh` à la
      main, reste de la phase 12).
- [ ] Site : boutons de téléchargement vers les installateurs, Guide (« développeur non identifié »,
      SmartScreen, commande Homebrew).
- [ ] Maquettes : avis « nouvelle version » dans le menu Mac et le menu du bureau.
- [ ] Essais : installation puis mise à jour 0.x → 0.x+1 sur Mac, Windows 11 et Linux.

## Questions ouvertes
- Sparkle accepte-t-il une app signée ad hoc d'une version à l'autre ? À essayer avant de choisir.
- Windows : installateur par utilisateur (sans droits administrateur) ou pour toute la machine.
- Linux : dépôt apt plus tard, ou AppImage seulement.
