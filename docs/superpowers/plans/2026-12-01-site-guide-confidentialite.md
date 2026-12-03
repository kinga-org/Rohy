# Site : fonctionnalités, Guide, Confidentialité — plan d'implémentation

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Ajouter au site la section « Ce que Rohy sait faire » (captures réelles, clip), une page Guide (avec FAQ) et une page Confidentialité, en anglais et en français.

**Architecture:** Next.js export statique existant. Tous les textes dans `src/content/i18n.ts` (même forme EN/FR, vérifiée par le type `Dict`). Deux nouvelles valeurs de `Page` (`guide`, `privacy`) qui passent par `pathFor`, `pageMetadata`, `sitemap`, l'en-tête et le pied de page. Captures dans `site/public/screens/`, listées dans `src/content/screens.ts`.

**Tech Stack:** Next.js (export statique), React, TypeScript, Vitest, CSS global (`globals.css`).

**Spec:** `docs/superpowers/specs/2026-12-01-site-guide-confidentialite-design.md`. Maquette validée : canvas « Rohy — site vitrine » (https://claude.ai/artifact/DridFj4pX5YrDQvkvS5M9w), artboards Main, Guide, Privacy, GuideMobile, MenuMobile. Les textes FR viennent de la maquette, mot pour mot.

## Global Constraints
- Anglais à `/`, français à `/fr/` ; nouvelles pages `/guide/`, `/privacy/`, `/fr/guide/`, `/fr/privacy/`.
- Envoi dès la copie : badge « Prochaine version » / « Next version ». Codes de vérification : « Bientôt » / « Coming soon ». Jamais présentés comme publiés.
- Libellés de l'app tels qu'ils sont : « Envoyer à l'ordinateur », « Poignée d'envoi », « Scanner le QR code », « Associer un téléphone », « Garder la connexion », « Ouvrir les réglages d'accessibilité » (EN : reprendre les libellés anglais de l'app s'ils existent, sinon traduire).
- Confidentialité dit : protocole non audité, clés fixes (pas de confidentialité persistante), aucun traceur sur le site.
- Captures : texte de démo seulement, aucune donnée personnelle ; WebP ; texte alternatif EN et FR.
- Clip : `<video muted loop playsinline>` avec `poster`, sans `autoplay` quand `prefers-reduced-motion: reduce`.
- En-tête : Fonctionnalités (`#features` de l'accueil), Guide, Nouveautés, Avis ; pied de page : Guide, Confidentialité, Nouveautés, Avis, autre langue.

## Review Focus
- Téléphone 360 px : l'en-tête tient sur une ligne, le menu contient Fonctionnalités, Guide, Nouveautés, Avis, Confidentialité → test de rendu du menu (Task 1).
- Lien « Fonctionnalités » depuis une autre page : doit mener à `/#features` (ou `/fr/#features`), pas à `#features` de la page courante → test (Task 1).
- Changement de langue sur Guide/Confidentialité : reste sur la même page → test `pathFor` (Task 1).
- Capture absente du dossier `public/screens/` : le build doit échouer en test, pas afficher une image cassée → test (Task 2).
- `prefers-reduced-motion` : le clip ne démarre pas tout seul → vérifié à la main (Task 5).

---

### Task 1: Routes, métadonnées, navigation

**Files:**
- Modify: `site/src/content/i18n.ts` (type `Page`, `meta`, `nav`)
- Modify: `site/src/app/metadata.ts`, `site/src/app/sitemap.ts`
- Modify: `site/src/components/Header.tsx`, `site/src/components/Footer.tsx`
- Create: `site/src/app/(en)/guide/page.tsx`, `site/src/app/(en)/privacy/page.tsx`, `site/src/app/(fr)/fr/guide/page.tsx`, `site/src/app/(fr)/fr/privacy/page.tsx` (rendent d'abord un `Shell` vide, remplis en Tasks 3 et 4)
- Test: `site/src/content/i18n.test.ts`, `site/src/app/sitemap.test.ts`

**Interfaces:**
- Produces: `type Page = "home" | "releases" | "reviews" | "guide" | "privacy"` ; `featuresPath(lang: Lang): string` dans `i18n.ts` (= `pathFor(lang, "home") + "#features"`) ; `nav.features`, `nav.guide`, `nav.privacy` ; `meta.guideTitle/guideDescription/privacyTitle/privacyDescription`.

- [ ] Tests : `pathFor("en","guide") === "/guide/"`, `pathFor("fr","privacy") === "/fr/privacy/"`, `featuresPath("fr") === "/fr/#features"` ; sitemap contient 10 URL dont `https://rohy.kingalabs.com/fr/guide/`.
- [ ] Lancer `npx vitest run` → échec attendu.
- [ ] Implémenter ; en-tête et menu : Fonctionnalités, Guide, Nouveautés, Avis (menu : + Confidentialité) ; pied de page comme dans Global Constraints.
- [ ] `npx vitest run` et `npx tsc --noEmit` → verts. Commit `feat(site): guide and privacy routes, new navigation`.

### Task 2: Accueil — bandeau de garanties et « Ce que Rohy sait faire »

**Files:**
- Create: `site/src/content/screens.ts`, `site/src/components/Shot.tsx`, `site/src/components/Features.tsx`
- Modify: `site/src/components/HomePage.tsx`, `site/src/content/i18n.ts` (`home`), `site/src/app/globals.css`
- Test: `site/src/content/screens.test.ts`, `site/src/content/i18n.test.ts`

**Interfaces:**
- Produces: `type ScreenId = "macMenu" | "tile" | "handle" | "selection" | "copyWatch" | "concealed"` ; `SCREENS: Record<ScreenId, { file: string; device: "phone" | "mac"; width: number; height: number }>` ; `<Shot id={ScreenId} alt={string} />` ; `CLIP = { video: string; poster: string }`.
- `home.trust` (4 entrées), `home.featuresTitle/featuresLead`, `home.toPhone` (titre, badge « Automatique », texte), `home.toComputer` (titre, badge, 3 gestes), `home.upcoming` (2 entrées avec `badge`), `home.clipCaption`, `home.clipAlt`, liens vers Guide et Confidentialité. La section « Pourquoi Rohy » (`whyTitle`, `features`) disparaît ; l'ancre est `id="features"`.

- [ ] Tests : chaque `SCREENS[*].file` et `CLIP.*` existe dans `site/public/` (`fs.existsSync`) ; `home.trust`, `toComputer.items`, `upcoming` ont la même longueur en EN et FR ; `upcoming` porte les badges « Next version » / « Prochaine version » et « Coming soon » / « Bientôt ».
- [ ] Lancer → échec (fichiers absents tant que Task 5 n'est pas faite : pour avancer, Task 5 peut passer avant, ou le test reste rouge jusqu'aux captures).
- [ ] Implémenter selon l'artboard Main : ordre héros → garanties → fonctionnalités → trois gestes (+ lien Guide) → télécharger → avis. Ligne de version : « gratuite et libre · code source » (lien `https://github.com/kinga-org/Rohy`). `Shot` : `<img loading="lazy">` avec `width`/`height` dans un cadre CSS (téléphone ou Mac).
- [ ] `npx vitest run`, `npx tsc --noEmit`. Commit `feat(site): features section with screenshots and clip`.

### Task 3: Page Guide

**Files:**
- Create: `site/src/components/GuidePage.tsx`
- Modify: `site/src/content/i18n.ts` (`guide`), routes de Task 1, `globals.css`
- Test: `site/src/content/i18n.test.ts`

**Interfaces:**
- Consumes: `Shell`, `pathFor`, `t`.
- Produces: `guide.sections` (android, computer, pair, send, copyWatch — chacune `id`, `title`, contenu), `guide.restricted` (titre + texte), `guide.faq: { q: string; a: string }[]` (7 entrées, celles de l'artboard Guide).

- [ ] Tests : `guide.faq` a 7 entrées dans les deux langues ; ids de sections identiques EN/FR.
- [ ] Implémenter selon l'artboard Guide : sommaire (masqué sous 900 px), sections en cartes, FAQ en `<details>`/`<summary>`, badge « Prochaine version » sur la section 5, lien vers Confidentialité. Capture de la fenêtre d'association : cadre vide retiré si la capture n'est pas faite (pas d'image cassée).
- [ ] `npx vitest run`. Commit `feat(site): guide page with FAQ`.

### Task 4: Page Confidentialité

**Files:**
- Create: `site/src/components/PrivacyPage.tsx`
- Modify: `site/src/content/i18n.ts` (`privacy`), routes de Task 1, `globals.css`
- Test: `site/src/content/i18n.test.ts`

**Interfaces:**
- Produces: `privacy.reads: string[]` (3), `privacy.never: string[]` (4), `privacy.crypto` (texte + `primitives: ["X25519 key exchange", "HKDF-SHA256", "ChaCha20-Poly1305"]`), `privacy.accessibility` (texte + 3 points), `privacy.secrets`, `privacy.limits`, `privacy.site`, liens protocole `https://github.com/kinga-org/Rohy/blob/main/docs/protocol.md` et code source.

- [ ] Tests : longueurs `reads`/`never` identiques EN/FR ; `privacy.limits` contient « audit » (EN) / « audité » (FR).
- [ ] Implémenter selon l'artboard Privacy (schéma du chemin d'un texte en HTML, pas d'image).
- [ ] `npx vitest run`. Commit `feat(site): privacy page`.

### Task 5: Captures et clip (avec le propriétaire)

**Files:**
- Create: `site/public/screens/*.webp`, `site/public/screens/clip.mp4`, `site/public/screens/clip-poster.webp`

- [ ] Demander l'accord et l'adresse du débogage sans fil ; `adb connect <adresse>` ; textes de démo seulement ; mode Ne pas déranger, batterie et heure neutres.
- [ ] Téléphone : `adb exec-out screencap -p > <id>.png` pour tile, handle, selection, copyWatch. Clip : `adb shell screenrecord --time-limit 8`. Mac : `screencapture -x` / `-w` pour macMenu ; `concealed` seulement si un build de `feat/verification-codes` est installé, sinon retirer l'entrée et sa carte garde un cadre neutre.
- [ ] Convertir (`cwebp -q 82`, `ffmpeg -an -crf 28` pour le clip, < 1 Mo), relire chaque image à l'œil pour les données personnelles.
- [ ] `npx vitest run` (test de Task 2 vert). Commit `feat(site): real screenshots and clip`.

### Task 6: Vérification, docs, PR

- [ ] `scripts/check-site.sh` (types, tests, export statique) vert ; vérifier à la main 360 px et 1440 px, EN et FR, `prefers-reduced-motion`.
- [ ] Mettre à jour `docs/phases/12-site-vitrine.md` (Fait), `docs/avancement/README.md` et `docs/avancement/2026-12-01.md`.
- [ ] Pousser la branche `feat/site-guide-privacy`, ouvrir la PR ; fusion seulement sur le mot du propriétaire et CI verte.
