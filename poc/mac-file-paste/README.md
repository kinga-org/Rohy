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

## Piste C — volume WebDAV local : ça marche (2026-12-03)

```bash
python3 -I davserver.py video-test.mp4 25 47900          # faux téléphone + serveur WebDAV
mkdir -p Rohy && /sbin/mount_webdav -v Rohy http://127.0.0.1:47900/ Rohy
osascript -e 'set the clipboard to (POSIX file "'$PWD'/Rohy/video-test.mp4")'
# puis ⌘V dans un dossier du Finder
```

Essais du propriétaire (fichier de 500 Mo, téléphone simulé à 25 Mo/s) :

- **Copie** : le presse-papiers contient l'adresse du fichier sur le volume. Raycast la lit,
  aucun octet ne part (0 lecture). Le volume se monte en lecture seule, sans mot de passe, sans
  admin ; il apparaît dans la barre latérale (« 127.0.0.1 »).
- **⌘V** : fenêtre « Copie » native du Finder, jauge et temps restant. Le module WebDAV de macOS lit
  le fichier deux fois en parallèle (une lecture entière + 62 lectures de 8 Mo). Sans cache, le
  téléphone envoyait donc 1 Go en 2 min 23 s. **Avec un seul flux du téléphone vers un cache temporaire**
  et toutes les lectures servies depuis ce cache : 500 Mo envoyés une fois, en 24 s ; fichier collé
  identique à l'original (`cmp`).
- **✕ dans la fenêtre « Copie »** : le Mac ferme ses lectures ; plus de lecteur pendant 2 s, le
  téléphone s'arrête (ici à 324 Mo). Le Finder supprime le fichier à moitié copié.

À régler pour la vraie version :

- Nom du volume : le Finder affiche « 127.0.0.1 ». Essayer un nom d'hôte (`rohy.localhost`) ou un
  autre mode de montage, et voir si on peut le cacher de la barre latérale.
- Répondre « non » aux recherches Spotlight (`.metadata_never_index`) et aux fichiers `._*`.
- Détecter l'annulation sans attendre 2 s, et effacer le cache après le collage ou à la copie suivante.
- Coller deux fois le même fichier : servir depuis le cache tant qu'il existe, sinon retirer le fichier.
- Erreur « accès expiré » : répondre une erreur de lecture que le Finder affiche proprement.
