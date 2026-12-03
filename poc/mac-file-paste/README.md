# POC phase 14 — coller un fichier du téléphone dans le Finder (Mac)

But : le téléphone « copie » un fichier ; sur le Mac, ⌘V dans le Finder lance le transfert, pas avant.
Le téléphone est simulé par un fichier local lu par morceaux à débit limité (`main.swift`).

```bash
swiftc -O -o FilePastePoc main.swift
mkfile -n 500m video-test.mp4
./FilePastePoc promise video-test.mp4 25   # piste A
./FilePastePoc lazyurl video-test.mp4 25   # piste B
```

## Résultats (2026-12-03, macOS 27.2, Raycast ouvert)

- **A — promesse de fichier (`NSFilePromiseProvider`) dans le presse-papiers** : écrite sans erreur,
  mais ⌘V dans le Finder n'appelle jamais `writePromiseTo`. Le Finder n'accepte les promesses qu'en
  glisser-déposer. **Écartée.**
- **B — `public.file-url` fourni à la demande (`NSPasteboardItemDataProvider`)** : la demande arrive
  1 ms après la copie, avant tout collage. Raycast (historique du presse-papiers) lit le presse-papiers
  à chaque changement ; Rohy Mac et les autres gestionnaires feraient pareil. Les 500 Mo partent à la
  copie, pas au collage. **Écartée.**

## Conséquence

Le presse-papiers doit contenir l'adresse d'un fichier qui existe déjà sur le disque sans ses octets
(fichier « en attente »), et dont la lecture déclenche le transfert. Lire l'adresse ne coûte rien ;
seul le Finder qui copie le fichier lit son contenu, avec sa fenêtre de copie native.

Deux façons de l'obtenir sur Mac :

1. **Extension File Provider** (comme iCloud Drive, Dropbox) : fichiers en attente natifs, jauge du
   Finder. Demande une app signée avec une équipe Apple (Xcode + identifiant Apple ; pour diffuser :
   Developer ID payant et notarisation). Aujourd'hui l'app est signée ad hoc.
2. **Petit volume local monté par Rohy** (WebDAV ou NFS sur `localhost`) : pas de signature Apple.
   Le fichier est servi par Rohy, qui le tire du téléphone pendant que le Finder le lit. Effet de
   bord : un volume « Rohy » dans la barre latérale du Finder.
