# Phase 16 — Association par code court

**Statut :** à faire (créée le 2026-12-17)

## Objectif
Associer un téléphone sans scanner le QR code : l'ordinateur affiche un code de 6 chiffres, le
téléphone le tape dans l'app Rohy. Remplace « Copier le code » (ordinateur) et « Coller le code
d'association » (Android).

## Pourquoi
- Le scan passe par `GmsBarcodeScanning`, qui demande les services Google Play : il échoue sur les
  Huawei récents et les Android sans Google (LineageOS sans GApps, /e/OS, GrapheneOS sans Play).
  Caméra cassée et utilisateurs malvoyants (TalkBack) sont dans le même cas.
- Le chemin de secours actuel est confus. « Copier le code » met le lien dans le presse-papiers du
  Mac, mais rien n'arrive au téléphone tant qu'il n'est pas associé. Il faut l'envoyer soi-même
  (message, mail), le copier sur le téléphone, puis « Coller ». Sinon : « Code d'association
  invalide » (constat du propriétaire, 2026-12-17).

## Décisions du propriétaire (2026-12-17)
- Un code court tapé dans l'app, avec une durée de validité.
- Le QR code reste le chemin principal ; le code court remplace le copier-coller du lien.
- Un réseau qui bloque Bonjour ne doit pas empêcher l'association : balayage du réseau en secours.

## Parcours
1. Ordinateur : fenêtre « Associer un téléphone », QR code et, dessous, « Pas de caméra ? Tape ce
   code dans Rohy : 482 913 », avec le temps restant.
2. Téléphone, accueil : « Scanner le QR code » et un lien « Entrer un code ».
3. Le téléphone cherche les ordinateurs Rohy du réseau et les liste par nom (« MacBook »).
4. L'utilisateur choisit l'ordinateur et tape les 6 chiffres.
5. Association faite, comme après un scan.

## Trouver l'ordinateur sans le QR code
Le QR code donne l'adresse, le port et la clé publique de l'ordinateur ; un code de 6 chiffres ne
peut pas les porter.
1. **Bonjour** (`_rohy._tcp`, déjà annoncé par l'ordinateur, déjà lu par `MacLocator`) : immédiat.
2. **Balayage du réseau local** si rien après 2 s : le téléphone essaie les adresses de son
   sous-réseau (ex. `192.168.1.1` à `.254`) sur le port de Rohy (`47823`), en parallèle. Environ 1 à
   2 s. L'ordinateur répond avec son nom et l'empreinte de sa clé. Marche sur les réseaux qui
   bloquent le multicast mais laissent les appareils se parler.
3. Sinon : « Aucun ordinateur trouvé. Le téléphone et l'ordinateur sont-ils sur le même Wi-Fi ? »

Limite restante : un Wi-Fi qui isole les appareils (souvent invités, hôtels) bloque aussi le QR code.
C'est une limite de tout Rohy en réseau local (fiche [Hors réseau local](../features/hors-reseau-local.md)),
pas du code court.

## Sécurité
- Un code de 6 chiffres envoyé tel quel se retrouve en écoutant le Wi-Fi puis en essayant les
  millions de combinaisons hors ligne. Il faut un échange de clé authentifié par mot de passe
  (PAKE, ex. SPAKE2 comme Magic Wormhole) : une écoute n'apprend rien, chaque tentative ne teste
  qu'un code.
- L'échange établit les clés publiques des deux côtés, comme le QR code aujourd'hui (phase 02) ; la
  suite du protocole ne change pas.
- Code : 6 chiffres, valable 2 minutes, un seul usage, nouveau code après 3 essais faux. Durée et
  nombre d'essais réglables plus tard si trop stricts.
- Le code s'affiche seulement quand la fenêtre « Associer un téléphone » est ouverte ; fenêtre
  fermée, l'ordinateur refuse toute association par code.
- Le code n'apparaît jamais dans les journaux.

## Approches étudiées (2026-12-17)
- **SRP-6a, une implémentation par app** (choisie par le propriétaire) : calcul sur grands entiers
  seulement. Kotlin `java.math.BigInteger`, Rust `num-bigint`, Swift paquet `BigInt` (attaswift, sans
  code compilé à part, première dépendance de l'app Mac). Vecteurs de test communs dans
  `protocol/test-vectors.json` pour garantir que les trois donnent les mêmes valeurs.
- Rust partagé (SPAKE2 dans `rohy-core`, appelé depuis Swift et Android) : un seul code, mais Rust dans
  la construction Mac et Android (NDK). Écarté : trop de plomberie pour environ 200 lignes.
- SPAKE2 / CPace en natif : CryptoKit ne fait pas l'arithmétique de points. Écarté.
- Engagements simples (hash du code) : un intermédiaire retrouve le code hors ligne puis s'associe à
  l'ordinateur. Écarté.

## Conception

### Protocole (extension de la v1, compatible)
- `welcome` gagne un champ facultatif `name` (nom de l'ordinateur), pour la liste du téléphone.
  Les anciens téléphones l'ignorent.
- Après un `welcome` au statut `pairing`, le téléphone qui a un code envoie, en trames **texte** :
  1. `{"t":"srp-start","A":"<PAD(A)>"}`
  2. ordinateur : `{"t":"srp-challenge","s":"<sel 16 o>","B":"<PAD(B)>"}` (un essai compté ici)
  3. `{"t":"srp-proof","m":"<M1 32 o>"}`
  4. ordinateur : `{"t":"srp-ok","m":"<M2 32 o>"}`, puis le message chiffré `paired` habituel.
     Code faux : fermeture `4401`.
- Le téléphone n'enregistre la clé de l'ordinateur qu'après avoir vérifié `M2`.

### SRP-6a
- Groupe RFC 5054 de 3072 bits, `g = 5`, `H = SHA-256`, identité `I = "rohy"`, mot de passe = les 6
  chiffres en ASCII. `PAD` = 384 octets gros-boutiste.
- `x = H(s ‖ H("rohy:" ‖ code))`, `v = g^x`, `k = H(N ‖ PAD(g))`, `u = H(PAD(A) ‖ PAD(B))`,
  `a`, `b` : 32 octets aléatoires.
- `K = H(PAD(S))`.
- `M1 = HMAC-SHA256(K, "rohy/v1 srp client" ‖ pk_c ‖ pk_s ‖ n_c ‖ n_s ‖ PAD(A) ‖ PAD(B))`,
  `M2 = HMAC-SHA256(K, "rohy/v1 srp server" ‖ pk_c ‖ pk_s ‖ n_c ‖ n_s ‖ PAD(A) ‖ PAD(B) ‖ M1)`.
  Les clés X25519 et les nonces dans `M1`/`M2` empêchent un intermédiaire de substituer sa clé.
- Refus : `A mod N = 0`, `B mod N = 0`, `u = 0`, valeur qui n'a pas 384 octets.

### Recherche de l'ordinateur
- Candidats : hôtes trouvés par Bonjour en 2 s, sinon le /24 du téléphone (port `47823`, connexion
  TCP 300 ms, 64 en parallèle). Choix : /24 seulement, même sur un réseau plus grand.
- Chaque candidat est sondé : `hello`, lecture du `welcome`, fermeture. Seuls les ordinateurs dont la
  fenêtre d'association est ouverte (`pairing`) sont listés, avec `name`.

## Dépendances
Phase 02 (appairage et chiffrement), phase 07 (cœur Rust, serveur du bureau), phase 08 (app de
bureau). À coordonner avec la phase 09 (plusieurs ordinateurs), qui touche aussi l'association.

## Tâches
- [ ] Choisir la bibliothèque PAKE pour Swift, Kotlin et Rust (même algorithme, vecteurs de test
      communs), ou une construction sur les primitives déjà utilisées.
- [ ] Protocole : messages d'association par code, version du protocole, réponse au balayage (nom,
      empreinte), refus quand la fenêtre est fermée.
- [ ] Mac (Swift) : code affiché dans la fenêtre d'association, compte à rebours, renouvellement,
      essais limités ; « Copier le code » retiré.
- [ ] Bureau Windows / Linux (`rohy-core`, `rohy-server`, iced) : mêmes règles ; « Copier le code
      d'association » retiré.
- [ ] Android : lien « Entrer un code », liste des ordinateurs trouvés (Bonjour puis balayage),
      saisie des 6 chiffres ; « Coller le code d'association » retiré.
- [ ] Maquettes sur les boards avant le code (fenêtre d'association, écrans Android).
- [ ] Tests : vecteurs PAKE croisés Swift / Kotlin / Rust, code expiré, code réutilisé, 3 essais
      faux, fenêtre fermée, balayage sans Bonjour.
- [ ] Essais réels : Samsung et Pixel avec le Mac, réseau avec Bonjour bloqué, téléphone sans
      services Google si possible.
- [ ] Guide du site : association par code.

## Questions ouvertes
- Balayage : seulement un sous-réseau /24, ou aussi les plus grands (/23, /22) avec une limite ?
- Android 14+ : le balayage demande-t-il une autorisation « appareils à proximité » ou réseau local ?
  À vérifier.
