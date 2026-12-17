# Association par code court (phase 16) — plan d'implémentation

> **Pour les agents :** sous-skill requis : superpowers:subagent-driven-development ou
> superpowers:executing-plans. Cases `- [ ]`.

**But :** associer un téléphone en tapant un code de 6 chiffres affiché par l'ordinateur, à la place
de copier / coller le lien d'association.

**Architecture :** extension compatible du protocole v1 : après `welcome` (statut `pairing`), échange
SRP-6a en trames texte, qui authentifie aussi les clés X25519 des deux côtés ; puis le `paired`
chiffré habituel. Une implémentation SRP par langage, tenue par des vecteurs de test communs. Le
téléphone trouve l'ordinateur par Bonjour, sinon par balayage du /24, et sonde chaque candidat avec
`hello`.

**Stack :** Rust (`desktop/`, `num-bigint`), Kotlin (`android/core`, `java.math.BigInteger` ;
`android/app`, Compose), Swift (`mac/`, paquet `BigInt` d'attaswift), iced (`desktop/apps/rohy-desktop`).

**Spec :** `docs/phases/16-association-par-code.md` (sections Conception et Sécurité),
`docs/protocol.md`.

## Contraintes globales
- Branche `docs/phase-16-short-code` (PR #45). Commits en anglais, finis par
  `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`. Jamais `--no-verify`. Push seulement
  quand le propriétaire le demande ; jamais de merge sans son accord et CI verte.
- Code : 6 chiffres tirés uniformément (zéros en tête permis), valable 120 s, un seul usage, au plus
  3 `srp-challenge` par code ; ensuite nouveau code. Code accepté seulement fenêtre d'association
  ouverte.
- SRP : groupe RFC 5054 3072 bits, `g = 5`, SHA-256, `I = "rohy"`, `PAD` = 384 octets, formules et
  messages exactement comme la section Conception de la phase 16.
- Fermeture `4401` = code d'association faux (nouveau code de fermeture, dans les trois apps).
- Jamais le code, `x`, `v`, `S`, `K` dans un journal, une notification ou un log.
- Textes visibles en français ; on dit « ordinateur » sur Android.
- Mac : composants natifs (NSWindow, polices et accent système). Maquettes validées par le
  propriétaire avant tout écran (tâche 7).
- Vérifs : `scripts/check-desktop.sh`, `scripts/check-mac.sh`, `scripts/check-android.sh`.

## Points d'attention pour la revue
1. Ancien ordinateur (sans SRP) + nouveau téléphone : `srp-start` fermé en `4400` → le téléphone dit
   « Mets à jour Rohy sur l'ordinateur », sans planter (tâche 6).
2. Nouvel ordinateur + ancien téléphone : `name` en plus dans `welcome` ne casse pas l'association
   par QR code (tâches 4 et 5 : test d'un `welcome` lu par l'ancien décodeur).
3. Deux téléphones essaient le même code en parallèle : les essais s'additionnent, 3 au total
   (tâches 4 et 5).
4. Sonde du téléphone sur un ordinateur : ne consomme ni le jeton QR ni un essai de code (tâches 4
   et 5).
5. Réseau sans Bonjour et téléphone sur un /16 : balayage limité au /24 du téléphone, fini en moins
   de 5 s (tâche 8).

---

### Tâche 1 : SRP en Rust et vecteurs de test

**Fichiers :**
- Créer : `desktop/crates/rohy-core/src/srp.rs`
- Modifier : `desktop/crates/rohy-core/src/lib.rs`, `desktop/crates/rohy-core/Cargo.toml`
  (`num-bigint`, `hmac` de la même famille que `hkdf` 0.13), `protocol/test-vectors.json`,
  `desktop/crates/rohy-core/tests/vectors.rs`, `docs/protocol.md`

**Interfaces :**
- Produit (Rust, `rohy_core::srp`) :
  - `pub fn verifier(code: &str, salt: &[u8]) -> Vec<u8>` (384 o)
  - `pub struct Transcript<'a> { pub client_key: &'a [u8], pub server_key: &'a [u8], pub client_nonce: &'a [u8], pub server_nonce: &'a [u8] }`
  - `pub struct SrpClient` : `new(code: &str, a: [u8; 32]) -> Self`, `public_a(&self) -> Vec<u8>`,
    `proof(&self, salt: &[u8], b: &[u8], t: &Transcript) -> Option<(Vec<u8> /*M1*/, Vec<u8> /*M2 attendu*/)>`
  - `pub struct SrpServer` : `new(verifier: &[u8], b: [u8; 32]) -> Self`, `public_b(&self) -> Vec<u8>`,
    `verify(&self, a: &[u8], m1: &[u8], t: &Transcript) -> Option<Vec<u8> /*M2*/>` (comparaison en
    temps constant)
  - `pub fn new_code() -> String` (6 chiffres, CSPRNG, rejet du biais modulo)
- Vecteurs : objet `"srp"` dans `protocol/test-vectors.json` : `code` `"482913"`, `salt`
  `000102…0f`, `a` = 32 × `0x11`, `b` = 32 × `0x22`, transcript = clés publiques et nonces déjà dans
  le fichier ; valeurs attendues `verifier`, `A`, `B`, `u`, `S`, `K`, `M1`, `M2` en hex.

- [ ] **Étape 1 : test des vecteurs** — dans `tests/vectors.rs`, `srp_matches_vectors` : lit
  `"srp"`, vérifie `verifier`, `public_a`, `public_b`, `proof` = (`M1`, `M2`) et `verify` = `M2`.
  Les valeurs n'existent pas encore : écrire d'abord le test `#[ignore] print_srp_vectors` qui les
  imprime, l'exécuter une fois l'implémentation faite, les coller dans le JSON.
- [ ] **Étape 2 : tests de refus** (unitaires dans `srp.rs`) : `rejects_zero_a` (`A = 0` et
  `A = N` → `None`), `rejects_zero_b`, `rejects_short_values` (383 o → `None`), `wrong_code_fails`
  (client avec `"482914"` → `verify` = `None`), `transcript_bound` (même code, une clé de
  `Transcript` changée côté serveur → `None`), `new_code_is_six_digits` (1000 tirages, tous
  `^[0-9]{6}$`).
- [ ] **Étape 3 :** `cargo test -p rohy-core srp` → échec (module absent).
- [ ] **Étape 4 :** implémenter `srp.rs` selon la phase 16 ; le N de 3072 bits recopié de la
  RFC 5054 annexe A (constante hex, test `group_prime_matches_rfc` sur ses 8 premiers et derniers
  octets).
- [ ] **Étape 5 :** générer les vecteurs, les coller, `scripts/check-desktop.sh` → vert.
- [ ] **Étape 6 :** `docs/protocol.md` : section « Appairage par code » (messages, formules, `4401`,
  `name` dans `welcome`). Commit `feat(core): SRP-6a for short-code pairing, shared test vectors`.

### Tâche 2 : SRP en Kotlin

**Fichiers :** créer `android/core/src/main/kotlin/app/rohy/core/Srp.kt` ; tests dans
`android/core/src/test/kotlin/app/rohy/core/SrpTest.kt`.

**Interfaces :**
- Consomme : vecteurs `"srp"` (tâche 1).
- Produit : `object Srp { fun verifier(code: String, salt: ByteArray): ByteArray; fun newCode(): String }`,
  `class SrpTranscript(clientKey, serverKey, clientNonce, serverNonce: ByteArray)`,
  `class SrpClient(code: String, a: ByteArray = Random.bytes(32))` avec `val publicA: ByteArray` et
  `fun proof(salt: ByteArray, b: ByteArray, t: SrpTranscript): Pair<ByteArray, ByteArray>?`
  (M1, M2 attendu). Pas de côté serveur en Kotlin.

- [ ] **Étape 1 :** `SrpTest` : `matchesVectors` (mêmes valeurs que la tâche 1, via la propriété
  `rohy.vectors`), `rejectsZeroB`, `rejectsShortB`, `newCodeIsSixDigits`.
- [ ] **Étape 2 :** `./gradlew :core:test` (depuis `android/`, après `source ../scripts/env.sh`) → échec.
- [ ] **Étape 3 :** implémenter avec `java.math.BigInteger` et HMAC de `javax.crypto` (Animal Sniffer
  doit rester vert : API Android 10).
- [ ] **Étape 4 :** `scripts/check-android.sh` → vert. Commit `feat(android-core): SRP-6a client`.

### Tâche 3 : SRP en Swift

**Fichiers :** créer `mac/Sources/RohyCore/Srp.swift` ; modifier `mac/Package.swift` (dépendance
`https://github.com/attaswift/BigInt`, dernière version 5.x, `.upToNextMajor`, seulement pour
`RohyCore`) ; tests dans `mac/Tests/RohyCoreTests/SrpTests.swift`.

**Interfaces :**
- Produit : `enum Srp { static func verifier(code: String, salt: Data) -> Data; static func newCode() -> String }`,
  `struct SrpTranscript { clientKey, serverKey, clientNonce, serverNonce: Data }`,
  `struct SrpServer { init(verifier: Data, b: Data = Random.bytes(32)); var publicB: Data; func verify(a: Data, m1: Data, transcript: SrpTranscript) -> Data? }`.
  Pas de côté client en Swift.

- [ ] **Étape 1 :** `SrpTests` : `testMatchesVectors` (verifier, B, M2 pour le `M1` des vecteurs),
  `testRejectsZeroA`, `testRejectsShortA`, `testWrongProofFails`, `testNewCodeIsSixDigits`.
- [ ] **Étape 2 :** `swift test --filter SrpTests` dans `mac/` → échec.
- [ ] **Étape 3 :** implémenter ; HMAC et SHA-256 par CryptoKit, grands entiers par `BigUInt`.
- [ ] **Étape 4 :** mesurer `verify` (doit rester sous 1 s en build release sur le Mac ; sinon le
  signaler dans le rapport). `scripts/check-mac.sh` → vert. Commit `feat(mac-core): SRP-6a server`.

### Tâche 4 : fenêtre de code et session serveur, Rust

**Fichiers :** modifier `desktop/crates/rohy-core/src/pairing.rs`, `session.rs`, `messages.rs`,
`crypto.rs` (code `4401`) ; `desktop/crates/rohy-server/src/lib.rs` ; tests dans `session.rs` et
`desktop/crates/rohy-server/tests/server.rs`.

**Interfaces :**
- Produit :
  - `pub struct CodePairing` dans `pairing.rs` : `open(now: Instant)`, `close()`,
    `current(now: Instant) -> Option<(String /*code*/, Instant /*expire*/)>` (régénère si expiré ou
    3 essais), `challenge(now: Instant) -> Option<(Vec<u8> /*sel*/, Vec<u8> /*verifier*/)>` (compte un
    essai), `succeeded()` (consomme le code, en tire un nouveau). Horloge injectée pour les tests.
  - `PairingWindow` possède un `CodePairing` ; ouvrir / fermer la fenêtre ouvre / ferme les deux.
  - `Welcome` gagne `name: Option<String>` (`skip_serializing_if = "Option::is_none"`), rempli par le
    serveur.
  - `ServerSession` : état `AwaitingPair` accepte en texte `srp-start` → `srp-challenge` ; puis
    `srp-proof` → `srp-ok` + `paired` chiffré et `Action::Paired`, ou fermeture `4401`.
  - `rohy-server` : expose le code courant et son expiration à l'app (même canal que le jeton QR).
- [ ] **Étape 1 :** tests (`session.rs`, avec `TestPhone` étendu d'un client SRP Rust) :
  `pairs_with_the_right_code`, `wrong_code_closes_4401`, `three_challenges_then_new_code`,
  `expired_code_is_replaced` (horloge +121 s), `code_refused_when_window_closed` (pas de `welcome`
  `pairing` → `4403`), `probe_consumes_nothing` (hello puis fermeture : jeton et essais intacts),
  `welcome_without_name_still_parses` (JSON de `welcome` sans `name` décodé).
- [ ] **Étape 2 :** test bout en bout `server.rs` : `a_phone_pairs_with_the_code`, et
  `two_phones_share_three_tries` (2 + 1 essais faux depuis deux connexions → le code change).
- [ ] **Étape 3 :** échec, implémenter, `scripts/check-desktop.sh` → vert. Commit
  `feat(desktop): pair with a short code (server side)`.

### Tâche 5 : fenêtre de code et session serveur, Swift

**Fichiers :** modifier `mac/Sources/RohyCore/Pairing.swift`, `ServerSession.swift`,
`Messages.swift`, `Crypto.swift` (`case wrongCode = 4401`) ; `mac/Sources/RohyServer/SyncServer.swift` ;
`mac/Sources/rohy-harness/main.swift` (argument `--code 482913` qui fixe le code) ; tests dans
`mac/Tests/RohyCoreTests/ServerSessionTests.swift`.

**Interfaces :** mêmes noms et règles que la tâche 4, en Swift : `final class CodePairing`
(`open(now:)`, `close()`, `current(now:) -> (code: String, expires: Date)?`, `challenge(now:)`,
`succeeded()`), `Welcome.name: String?`, `SessionAction.paired(TrustedDevice)` réutilisé,
`SyncServer` publie le code courant pour l'interface (`var pairingCode: (code: String, expires: Date)?`).

- [ ] **Étape 1 :** mêmes sept tests que la tâche 4 étape 1, en XCTest ; le client SRP de test est
  une petite implémentation dans le dossier de tests, vérifiée par les vecteurs.
- [ ] **Étape 2 :** échec, implémenter, `scripts/check-mac.sh` → vert. Commit
  `feat(mac): pair with a short code (server side)`.

### Tâche 6 : client Kotlin, sonde et test d'interopérabilité

**Fichiers :** modifier `android/core/src/main/kotlin/app/rohy/core/ClientSession.kt`,
`RohyClient.kt`, `Messages.kt` ; créer `android/core/src/main/kotlin/app/rohy/core/Probe.kt` ; tests
`ClientSessionTest.kt`, `InteropTest.kt`.

**Interfaces :**
- Consomme : `SrpClient` (tâche 2), `--code` du harness (tâche 5).
- Produit :
  - `ClientSession(identity, macPublicKey: ByteArray?, deviceName, pairingToken: ByteArray? = null, pairingCode: String? = null, clientNonce)` :
    `macPublicKey == null` seulement avec `pairingCode` ; la clé du `welcome` est retenue et vérifiée
    par `M2`.
  - `ClientAction.Paired(macName: String, macPublicKey: ByteArray)` (plain class, plus `data`).
  - `ClientAction.Close(CloseCode)` avec `CloseCode.WRONG_CODE` (4401).
  - `data class ProbeResult(val host: String, val port: Int, val name: String, val publicKey: ByteArray)` ;
    `fun probe(host: String, port: Int, identity: Identity, timeoutMillis: Long = 1_500): ProbeResult?`
    (bloquant, à appeler hors du thread principal ; seulement si statut `pairing` ; `name` absent → `host`).
- [ ] **Étape 1 :** tests `ClientSessionTest` : `pairsWithCode` (serveur simulé par des valeurs des
  vecteurs), `badServerProofCloses` (`M2` faux → `Close(FORBIDDEN)`, pas de `Paired`),
  `oldServerRefusesSrp` (fermeture `4400` après `srp-start` → l'action dit `INVALID_FRAME`),
  `tokenPairingUnchanged` (tests QR existants verts).
- [ ] **Étape 2 :** `InteropTest.pairsWithCodeAgainstSwiftServer` (harness `--code 482913`) et
  `wrongCodeAgainstSwiftServer` (`4401`).
- [ ] **Étape 3 :** échec, implémenter, `ROHY_HARNESS=… scripts/check-android.sh` → vert. Commit
  `feat(android-core): pair with a short code`.

### Tâche 7 : maquettes (arrêt : validation du propriétaire)

**Fichiers :** boards Android, macOS et bureau (adresses dans la mémoire projet / phase 11).

- [ ] Android : accueil (lien « Entrer un code » sous « Scanner le QR code », à la place de « Coller
  le code d'association ») ; écran « Entrer un code » : recherche en cours, liste des ordinateurs,
  aucun trouvé (« Aucun ordinateur trouvé. Le téléphone et l'ordinateur sont-ils sur le même
  Wi-Fi ? »), saisie 6 chiffres, erreurs « Code incorrect », « Mets à jour Rohy sur
  l'ordinateur » ; clair et sombre.
- [ ] Mac : fenêtre « Associer un téléphone » : sous les étapes, « Pas de caméra ? Dans Rohy, touche
  « Entrer un code » : » + `482 913` en gros + « Nouveau code dans 1:42 » ; bouton « Copier le code »
  retiré.
- [ ] Bureau iced : même contenu que le Mac.
- [ ] Montrer au propriétaire, attendre son accord. **Ne pas commencer les tâches 9 à 11 avant.**

### Tâche 8 : recherche des ordinateurs sur Android

**Fichiers :** créer `android/app/src/main/kotlin/app/rohy/ComputerFinder.kt` et
`ComputerFinderRules.kt` (pur, testable) ; test `android/app/src/test/kotlin/app/rohy/ComputerFinderRulesTest.kt`.

**Interfaces :**
- Produit : `object ComputerFinderRules { fun scanHosts(address: Inet4Address, prefix: Int): List<String> }`
  (le /24 du téléphone, sans lui-même, sans `.0` ni `.255`, quel que soit `prefix`) ;
  `class ComputerFinder(context, identity)` avec `fun find(): Flow<List<ProbeResult>>` : Bonjour 2 s ;
  si aucun `pairing`, balayage (`Socket.connect` 300 ms, 64 en parallèle, port `47823`) puis `probe`.
- [ ] **Étape 1 :** `ComputerFinderRulesTest` : `scansTheSlash24` (`192.168.1.23/24` → 253 hôtes,
  sans `.23`), `largeNetworkStaysOnSlash24` (`10.4.7.9/16` → `10.4.7.x` seulement),
  `smallNetworkStaysInside` (`/28` → 13 hôtes du /28 seulement).
- [ ] **Étape 2 :** échec, implémenter, `scripts/check-android.sh` → vert. Commit
  `feat(android): find computers by Bonjour, then a subnet scan`.

### Tâche 9 : écrans Android (après la tâche 7)

**Fichiers :** `Screens.kt` (accueil), créer `CodePairingScreen.kt` ; `MainActivity.kt` (retirer
`pairFromClipboard` et `readClipboard` s'ils ne servent plus) ; `SyncService.kt`
(`fun pairWithCode(context, host: String, port: Int, code: String)`), `Model.kt`
(`PairedMac` construit depuis `ClientAction.Paired` et l'hôte sondé).

- [ ] Écrans conformes au board validé ; clavier numérique, 6 chiffres, bouton actif à 6.
- [ ] Erreurs : `4401` → « Code incorrect » (champ vidé) ; `4400` après `srp-start` → « Mets à jour
  Rohy sur l'ordinateur ».
- [ ] Tests unitaires de l'état d'écran s'il est séparé (comme `CopySendState`) ;
  `scripts/check-android.sh` → vert. Commit `feat(android): pair by typing the computer's code`.

### Tâche 10 : fenêtre Mac (après la tâche 7)

**Fichiers :** `mac/Sources/Rohy/RohyApp.swift`, `AppModel.swift` ; `DesktopPresentation.swift` pour
le formatage pur.

- [ ] Test `DesktopPresentationTests.testCodeFormatting` : `"482913"` → `"482 913"`,
  compte à rebours `102 s` → `"1:42"`.
- [ ] Code et compte à rebours rafraîchis chaque seconde ; nouveau code affiché dès qu'il change ;
  « Copier le code » retiré. `scripts/check-mac.sh` → vert. Commit
  `feat(mac): show the pairing code in the pairing window`.

### Tâche 11 : fenêtre bureau iced (après la tâche 7)

**Fichiers :** `desktop/apps/rohy-desktop/src/ui.rs`, `state.rs`.

- [ ] Même formatage testé dans `state.rs` (`code_formatting`) ; « Copier le code d'association »
  retiré ; abonnement à la seconde pendant que la fenêtre est ouverte.
  `scripts/check-desktop.sh` → vert. Commit `feat(desktop): show the pairing code`.

### Tâche 12 : docs et essais réels

- [ ] Phase 16 : cases cochées ; `docs/avancement/README.md` et journal daté ; Guide du site
  (`site/`) : association par code.
- [ ] Essais (propriétaire) : Samsung et Pixel avec le Mac, code juste, code faux, code expiré ;
  Bonjour coupé si possible (ex. partage de connexion) ; Linux si disponible.
- [ ] Commit `docs: phase 16 progress and guide`.
