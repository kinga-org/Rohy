# Envoi dès la copie — plan d'implémentation

> **Pour les agents :** sous-skill requis : superpowers:subagent-driven-development (recommandé) ou
> superpowers:executing-plans, tâche par tâche. Les étapes utilisent des cases `- [ ]`.

**But :** quand l'utilisateur touche « Copier » sur Android, le texte part seul vers l'ordinateur.

**Architecture :** un service d'accessibilité (`CopyWatchService`, porté du POC) repère la copie
(`CopySignals`), lit le presse-papiers depuis une fenêtre de 1 px qui prend le focus (repli : activité
invisible), puis une règle pure (`CopySendRules`) décide d'envoyer ou non. L'accueil gagne un
interrupteur et deux écrans (activation, aide « Paramètre restreint »).

**Stack :** Kotlin, Jetpack Compose (Material 3), `AccessibilityService`, JUnit 4 (tests JVM).

**Spec :** `docs/phases/13-envoi-a-la-copie.md` ; maquette « Rohy Android — refonte », rangée « Envoyer
dès la copie (phase 13) » (`CopyHome`, `CopyActivate`, `CopyRestricted`). Code du POC : branche
`poc/copy-accessibility`, `android/app/src/debug/kotlin/app/rohy/`.

## Contraintes globales
- Branche `feat/send-on-copy` ; commits en anglais, avec `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.
- Code dans `android/app/src/main` (plus de source set debug, plus de suffixe `.poc`).
- Textes de l'interface en français, copiés de la maquette mot pour mot.
- Composants Material 3 natifs, couleurs `rohyColors`, typo `RohyText` (comme la poignée).
- Jamais le texte copié dans le Journal ni dans logcat : seulement sa longueur.
- `minSdk` 29 : appels d'API plus récents sous garde `Build.VERSION.SDK_INT`.
- Vérification locale : `source ../scripts/env.sh && ./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleRelease` (depuis `android/`), puis `scripts/check-r8-registrars.sh`.

## Points d'attention pour la revue
1. **Texte reçu de l'ordinateur** : écrire le presse-papiers déclenche aussi l'aperçu « Copié » d'Android → ne doit pas repartir (test dans la tâche 2).
2. **Interrupteur éteint pendant que le service tourne** : aucune lecture ni envoi, et le service se coupe (`disableSelf()`) (tâche 3).
3. **Copie pendant une déconnexion** : rien n'est mis en file ; la copie suivante, une fois reconnecté, part normalement (tâche 2).
4. **Menu qui propose « Copier » sans copier** (fenêtre d'un menu contextuel) : pas d'envoi (test hérité du POC, tâche 1).
5. **Même texte copié deux fois** : un seul envoi ; un autre texte puis le premier à nouveau : envoyé (tâche 2).

---

### Tâche 1 : Repérage des copies (`CopySignals`)

**Fichiers :**
- Créer : `android/app/src/main/kotlin/app/rohy/CopySignals.kt` (copie de la version du POC)
- Test : `android/app/src/test/kotlin/app/rohy/CopySignalsTest.kt` (copie du POC)

**Interfaces :**
- Produit : `object CopySignals { enum class Kind { CopyTap, CopiedNotice }; fun tap(texts: List<CharSequence?>, contentDescription: CharSequence?, viewId: String?): Boolean; fun notice(className: CharSequence?, texts: List<CharSequence?>): Boolean }`

- [ ] **Étape 1 :** copier les deux fichiers depuis `poc/copy-accessibility` (`git show poc/copy-accessibility:android/app/src/debug/kotlin/app/rohy/CopySignals.kt`, et `.../src/testDebug/.../CopySignalsTest.kt` vers `src/test`).
- [ ] **Étape 2 :** ajouter au test le cas Samsung réel vu au POC : `assertTrue(CopySignals.notice("com.android.systemui.clipboardoverlay.ClipboardOverlayView", emptyList()))`.
- [ ] **Étape 3 :** `./gradlew :app:testDebugUnitTest --tests app.rohy.CopySignalsTest` → PASS.
- [ ] **Étape 4 :** commit `feat(android): recognise copy signals from accessibility events`.

### Tâche 2 : Règle d'envoi et anti-écho (`CopySendRules`, `ClipEcho`)

**Fichiers :**
- Créer : `android/app/src/main/kotlin/app/rohy/CopySendRules.kt`
- Modifier : `android/app/src/main/kotlin/app/rohy/SyncService.kt` (`writeClipboard`)
- Test : `android/app/src/test/kotlin/app/rohy/CopySendRulesTest.kt`

**Interfaces :**
- Produit :
  - `enum class CopyDecision { Send, Disabled, Offline, Sensitive, FromComputer, Repeat }`
  - `object CopySendRules { fun decide(text: String, sensitive: Boolean, enabled: Boolean, connected: Boolean, lastSentHash: Int?, lastReceivedHash: Int?): CopyDecision; fun journalLine(decision: CopyDecision, length: Int): String? }`
  - `object ClipEcho { @Volatile var lastReceivedHash: Int? }` (même fichier) ; `SyncService.writeClipboard` y met `clip.text.hashCode()` avant `setPrimaryClip`.
- Ordre des refus : `Disabled`, `Offline`, `Sensitive`, `FromComputer`, `Repeat`, sinon `Send`.
- `journalLine` : `Send` → `"Envoi automatique (N caractères)"` ; `Sensitive` → `"Copie marquée secrète : pas envoyée"` ; les autres → `null` (pas de bruit dans le Journal).

- [ ] **Étape 1 : tests qui échouent** (`CopySendRulesTest`) :
  - `sends a new text when on and connected` → `Send`
  - `never sends when the switch is off` (`enabled=false`, même texte sensible) → `Disabled`
  - `does not queue while offline` (`connected=false`) → `Offline`
  - `never sends a sensitive text automatically` → `Sensitive`
  - `does not send back what the computer just sent` (`lastReceivedHash = text.hashCode()`) → `FromComputer`
  - `sends the same text once` (`lastSentHash = text.hashCode()`) → `Repeat` ; et `"b"` après `"a"` → `Send`
  - `journal lines never contain the text` : `journalLine(Send, 12) == "Envoi automatique (12 caractères)"`, `journalLine(Repeat, 3) == null`
- [ ] **Étape 2 :** lancer → FAIL (`CopySendRules` inconnu).
- [ ] **Étape 3 :** écrire `CopySendRules.kt` ; brancher `ClipEcho.lastReceivedHash` dans `SyncService.writeClipboard`.
- [ ] **Étape 4 :** tests → PASS.
- [ ] **Étape 5 :** commit `feat(android): rules for sending on copy, with echo guard`.

### Tâche 3 : Service d'accessibilité (`CopyWatchService`)

**Fichiers :**
- Créer : `android/app/src/main/kotlin/app/rohy/CopyWatchService.kt` (porté du POC)
- Créer : `android/app/src/main/res/xml/copy_watch.xml` (copie du POC)
- Modifier : `android/app/src/main/AndroidManifest.xml` (service + `CopyReadActivity`, comme dans le manifeste debug du POC, `exported="false"`)
- Modifier : `android/app/src/main/res/values/strings.xml` : `copy_watch_label` = `Rohy : envoyer dès la copie` ; `copy_watch_description` = `Quand tu touches « Copier », Rohy envoie le texte copié à ton ordinateur. Rohy ne lit ni ne garde rien d'autre. Les mots de passe ne partent jamais seuls.`
- Modifier : `android/app/src/main/kotlin/app/rohy/Storage.kt` : `var copySendEnabled: Boolean` (clé `copy_send_enabled`, défaut `false`).

**Interfaces :**
- Consomme : `CopySignals` (tâche 1), `CopySendRules`, `ClipEcho` (tâche 2), `SyncService.send`, `SyncService.note`, `SyncService.status`.
- Produit : `class CopyWatchService : AccessibilityService` ; `companion fun isEnabled(context: Context): Boolean` (cherche `ComponentName(context, CopyWatchService::class.java)` dans `Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES`) ; `class CopyReadActivity : Activity` (repli, ex-`PocReadActivity`).
- Changements par rapport au POC :
  - au début de `onAccessibilityEvent` : si `!Storage(this).copySendEnabled` → `disableSelf()` et retour ;
  - après lecture : `CopySendRules.decide(...)` avec `connected = SyncService.status.value.isConnected` ; `Send` → `SyncService.send` puis mémoriser le hash ; ligne de Journal via `journalLine` ;
  - supprimer les lignes de Journal de diagnostic du POC (garder `Log.d` sous le tag `RohyCopy`, sans texte) ;
  - reporter dans `SyncService` l'action `ACTION_NOTE` et `fun note(context: Context, message: String)` du POC (absents de `main`).
- Tests : la logique testable est dans les tâches 1-2 ; ici, `./gradlew :app:lintDebug :app:assembleRelease` + `scripts/check-r8-registrars.sh` (R8 ne doit pas retirer le service ni l'activité).

- [ ] **Étape 1 :** porter le service, l'activité, le XML, le manifeste, les textes et `Storage.copySendEnabled`.
- [ ] **Étape 2 :** build release + lint + `check-r8-registrars.sh` → OK.
- [ ] **Étape 3 :** commit `feat(android): accessibility service that sends on copy`.

### Tâche 4 : Interrupteur, activation et aide (UI)

**Fichiers :**
- Modifier : `android/app/src/main/kotlin/app/rohy/Screens.kt`
- Modifier : `android/app/src/main/kotlin/app/rohy/MainActivity.kt`
- Créer : `android/app/src/main/kotlin/app/rohy/CopySendState.kt`
- Test : `android/app/src/test/kotlin/app/rohy/CopySendStateTest.kt`

**Interfaces :**
- Produit : `enum class CopySendState { Off, On, Interrupted }` ; `fun copySendState(wanted: Boolean, serviceEnabled: Boolean): CopySendState` (`wanted && enabled` → `On` ; `wanted && !enabled` → `Interrupted` ; sinon `Off`) ; `fun CopySendState.detail(): String` avec les textes de la maquette :
  - `Off` → `Copie un texte : il part tout seul vers l'ordinateur.`
  - `On` → `Actif. Les mots de passe copiés ne partent jamais.`
  - `Interrupted` → `Coupé par Android : touche pour le réactiver.`
- `HomeScreen` / `Shortcuts` gagnent `copySend: CopySendState` et `onToggleCopySend: (Boolean) -> Unit` ; nouvelle ligne en tête (index 0 sur 5, `groupShape(i, 5)`), icône pleine `c.primary`/`c.onPrimary`, interrupteur coché seulement pour `On`, texte de détail en couleur `successText` (On), `warningText` (Interrupted), `muted` (Off). Icône : ajouter `RohyIcons.Copy` (deux rectangles, comme la maquette).
- Écrans (copie mot pour mot de `CopyActivate` et `CopyRestricted`) : `CopySendActivateScreen(onOpenSettings, onLater, onRestrictedHelp)` et `RestrictedSettingsScreen(onOpenAppInfo, onRetry, onBack)` ; même gabarit que `HandlePermissionScreen` (`BackBar`, carte de garanties `Guarantee`, bouton plein + bouton texte). Sous le bouton principal de l'activation, sur Android 13+ seulement, un lien texte `Android affiche « Paramètre restreint » ?` → aide.
- `MainActivity` : écrans `COPY_ACTIVATE`, `COPY_RESTRICTED` ; état `copySend` recalculé dans `onResume` ; allumer → `storage.copySendEnabled = true` puis écran d'activation si le service n'est pas actif ; « Ouvrir les réglages d'accessibilité » → `Settings.ACTION_ACCESSIBILITY_DETAILS_SETTINGS` avec `Intent.EXTRA_COMPONENT_NAME` (API 33+), sinon `ACTION_ACCESSIBILITY_SETTINGS` ; retour dans l'app sans service actif, Android 13+ → écran d'aide ; « Ouvrir les infos de Rohy » → `ACTION_APPLICATION_DETAILS_SETTINGS` ; éteindre → `storage.copySendEnabled = false` (le service se coupe seul à l'événement suivant).
- Corriger la garantie de la poignée (`Screens.kt:555`) : `La poignée ne lit le presse-papiers que quand tu touches « Envoyer ».`

- [ ] **Étape 1 : tests qui échouent** (`CopySendStateTest`) : les trois combinaisons de `copySendState`, et `CopySendState.Interrupted.detail() == "Coupé par Android : touche pour le réactiver."`.
- [ ] **Étape 2 :** → FAIL ; écrire `CopySendState.kt` ; → PASS.
- [ ] **Étape 3 :** ligne de l'accueil, deux écrans, navigation, garantie corrigée.
- [ ] **Étape 4 :** `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug` → OK ; comparer chaque écran à la maquette (capture sur le Samsung).
- [ ] **Étape 5 :** commit `feat(android): switch, activation and restricted-settings help for sending on copy`.

### Tâche 5 : Essai sur téléphone, docs, PR

**Fichiers :**
- Modifier : `docs/phases/13-envoi-a-la-copie.md` (statut, résultats), `docs/avancement/README.md` (ligne phase 13, « pas encore publié »), journal `docs/avancement/2026-12-01.md` (créer), `docs/protocol.md` (section « Hygiène des secrets » : règle Android automatique vs geste), `site/src/content/releases.ts` (`UPCOMING` : une ligne EN/FR « Android: copy a text, it goes to the computer on its own (option). » / « Android : copie un texte, il part tout seul vers l'ordinateur (option). »).

- [ ] **Étape 1 :** installer le debug sur le Samsung (`adb install -r`, débogage sans fil), désinstaller d'abord « Rohy POC » (`app.rohy.poc`) ; avec le propriétaire : parcours d'activation, copie dans 4 apps + un jeu, mot de passe depuis un gestionnaire (ne part pas), texte envoyé du Mac (ne repart pas), interrupteur éteint (rien ne part).
- [ ] **Étape 2 :** noter les résultats dans la phase 13 et le journal ; mettre à jour avancement, protocole, `UPCOMING` ; `npx vitest run` dans `site/`.
- [ ] **Étape 3 :** commit `docs: phase 13 results and progress`, push, PR vers `main` (ne pas fusionner sans le feu vert du propriétaire et une CI verte) ; fermer la PR brouillon #30 du POC en la liant.
