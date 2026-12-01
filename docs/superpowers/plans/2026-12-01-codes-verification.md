# Codes de vérification (phase 05, étape 1) — plan d'implémentation

> **Pour les agents :** sous-skill requis : superpowers:subagent-driven-development. Cases `- [ ]`.

**But :** un code de vérification copié sur le téléphone (marqué secret par Messages) part seul vers
l'ordinateur, marqué secret, et s'efface de l'ordinateur au bout de 60 s.

**Architecture :** la règle pure `CopySendRules` (phase 13) gagne une décision `SendCode` quand un texte
secret ressemble à un code ; l'envoi porte alors `sensitive = true` dans le message `clip` (champ déjà
dans le protocole). Mac et Windows/Linux écrivent déjà ou écriront les textes secrets hors historique et
les effacent après 60 s si rien n'a changé.

**Stack :** Kotlin (Android), Swift (Mac, `mac/`), Rust (`desktop/`, `arboard` 3.7).

**Spec :** `docs/phases/05-prototype-otp-compagnon.md` (étape 1). Maquette : `CopyActivate` (2e garantie).

## Contraintes globales
- Branche `feat/verification-codes` ; commits en anglais, `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`, `git commit --no-verify`, jamais de push.
- Jamais le code ni un texte copié dans un journal, une notification ou un log.
- Code = espaces et tirets retirés, 4 à 8 chiffres ; texte d'origine fait seulement de chiffres, espaces, tirets ; 12 caractères au plus.
- Délai d'effacement : 60 s, seulement si le presse-papiers n'a pas changé depuis l'écriture.
- Vérifs : Android `source ../scripts/env.sh && ./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleRelease` (depuis `android/`) ; Mac `scripts/check-mac.sh` ou `swift test` dans `mac/` ; bureau `cargo test` et `cargo clippy` dans `desktop/` (voir `scripts/` à la racine).

## Points d'attention pour la revue
1. Un mot de passe fait de chiffres seulement (ex. un PIN de 6 chiffres marqué secret) partira comme un code et sera effacé après 60 s : choix A du propriétaire (2026-12-01), sinon les codes ne partiraient plus.
2. L'utilisateur recopie autre chose sur l'ordinateur avant 60 s : rien n'est effacé (tâches 2 et 3).
3. Deux codes reçus à la suite : l'effacement du premier ne doit pas effacer le second (tâches 2 et 3).
4. Tuile, poignée, partage : inchangés (texte envoyé non secret comme avant).
5. Texte non secret fait de chiffres : envoyé comme avant, non marqué secret, pas effacé.

---

### Task 1: Android — décision `SendCode` et envoi marqué secret

**Fichiers :** `android/app/src/main/kotlin/app/rohy/CopySendRules.kt`, `SyncService.kt`, `CopyWatchService.kt`, `CopySendScreens.kt` ; test `android/app/src/test/kotlin/app/rohy/CopySendRulesTest.kt`.

**Interfaces :**
- `enum class CopyDecision { Send, SendCode, Disabled, Offline, AlreadySynced, Sensitive }`
- `object VerificationCode { fun looksLike(text: String): Boolean }` (dans `CopySendRules.kt`)
- `decide(...)` inchangé en signature ; à la place de `sensitive -> Sensitive` : `sensitive && VerificationCode.looksLike(text) -> SendCode`, puis `sensitive -> Sensitive`.
- `journalLine(SendCode, n) == "Code de vérification envoyé"`.
- `SyncService.send(context: Context, text: String, sensitive: Boolean = false)` ; extra `EXTRA_SENSITIVE` ; `ACTION_SEND` construit `Clip(text = text, sensitive = sensitive)`. Les appels existants (tuile, poignée, partage, menu) ne changent pas.
- `deliverClip` : `SendCode` → `SyncService.send(context, text, sensitive = true)`.
- 2e garantie de l'écran d'activation (`CopySendScreens.kt`) : `Les mots de passe ne partent jamais seuls. Un code de vérification part, puis s'efface de l'ordinateur au bout d'une minute.`

- [ ] **Tests d'abord** : `looksLike` vrai pour `"482913"`, `"4829"`, `"48291375"`, `"482 913"`, `"482-913"` ; faux pour `"482"`, `"482913751"`, `"4F7K92QX"`, `"mot2passe"`, `"1234 5678 9012"` (plus de 12 caractères), `""`. `decide` : secret + `"482913"` → `SendCode` ; secret + `"hunter2"` → `Sensitive` ; non secret + `"482913"` → `Send` ; secret + code mais `enabled=false` → `Disabled` ; secret + code égal à `lastSyncedHash` → `AlreadySynced`. `journalLine(SendCode, 6) == "Code de vérification envoyé"`.
- [ ] FAIL → implémenter → PASS ; build release + lint.
- [ ] Commit `feat(android): send verification codes on copy, marked sensitive`.

### Task 2: Mac — effacer un texte secret reçu après 60 s

**Fichiers :** `mac/Sources/RohyCore/ClipboardPolicy.swift` (logique pure), `mac/Sources/Rohy/PasteboardWatcher.swift` ; test dans `mac/Tests/RohyCoreTests/`.

**Interfaces :**
- `public enum SensitiveClear { public static let delay: TimeInterval = 60; public static func shouldClear(writtenChangeCount: Int, currentChangeCount: Int) -> Bool }` (vrai seulement si égaux).
- `PasteboardWatcher.write(_:)` : si `clip.sensitive`, après l'écriture, programmer (`DispatchQueue.main.asyncAfter`, `SensitiveClear.delay`) un effacement (`clearContents()`) si `shouldClear(writtenChangeCount: <changeCount après écriture>, currentChangeCount: pasteboard.changeCount)`. L'effacement ne doit pas être renvoyé au téléphone (passer par l'`echoGuard`, comme une écriture).

- [ ] **Tests d'abord** : `shouldClear(5, 5)` vrai ; `shouldClear(5, 6)` faux (l'utilisateur a recopié, ou un 2e code est arrivé) ; `delay == 60`.
- [ ] FAIL → implémenter → PASS ; build de l'app Mac.
- [ ] Commit `feat(mac): clear sensitive clips from the phone after a minute`.

### Task 3: Windows / Linux — écrire hors historique et effacer après 60 s

**Fichiers :** `desktop/apps/rohy-desktop/src/platform.rs` (`write_clipboard`), `clipboard.rs` (logique pure), `main.rs` (appel + minuterie) ; tests dans `clipboard.rs`.

**Interfaces :**
- `pub fn write_clipboard(clipboard: &mut Option<arboard::Clipboard>, text: &str, sensitive: bool) -> bool` : si `sensitive`, utiliser les options d'`arboard` 3.7 qui excluent de l'historique (`clipboard.set()` + extension Windows `exclude_from_history` / `exclude_from_monitoring`, Linux `exclude_from_history`), sinon `set_text` comme avant.
- `pub struct SensitiveExpiry` dans `clipboard.rs` : `pub fn written(&mut self, text: &str, at: Instant)` ; `pub fn due(&mut self, now: Instant, current: Option<&str>) -> bool` (vrai une seule fois, quand 60 s sont passées et que `current == Some(texte écrit)` ; un nouveau `written` remplace l'ancien). `main.rs` l'appelle au rythme du sondage déjà en place et efface le presse-papiers (chaîne vide, marquée comme écrite pour ne pas la renvoyer) quand `due` est vrai.

- [ ] **Tests d'abord** : avant 60 s → faux ; à 60 s, même texte → vrai, puis faux ensuite ; à 60 s, texte différent → faux ; deux `written` à la suite → seule la 2e échéance compte.
- [ ] FAIL → implémenter → PASS ; `cargo test`, `cargo clippy -- -D warnings`.
- [ ] Commit `feat(desktop): keep sensitive clips out of history and clear them after a minute`.

### Task 4: Docs, essai réel, PR

**Fichiers :** `docs/protocol.md` (« Hygiène des secrets » : règle des codes, effacement 60 s, Windows/Linux hors historique), `docs/phases/05-prototype-otp-compagnon.md` (statut, résultats), `docs/avancement/README.md` (ligne phase 05, « pas encore publié »), `docs/avancement/2026-12-01.md` (section), `site/src/content/releases.ts` (`UPCOMING` : EN « Verification codes you copy reach the computer on their own and are cleared after a minute. » / FR « Les codes de vérification copiés arrivent seuls sur l’ordinateur et s’effacent au bout d’une minute. »).

- [ ] Essai avec le propriétaire : SMS de code → « Copier le code » → code sur le Mac, notification « Contenu masqué », effacé après 60 s ; recopier autre chose avant 60 s → pas effacé ; mot de passe → pas envoyé.
- [ ] Docs, `npx vitest run` dans `site/`, commit, push, PR (fusion sur feu vert du propriétaire avec CI verte).
