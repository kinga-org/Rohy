/** Every text on the site, in English (default, at /) and French (at /fr). */

import type { ScreenId } from "./screens";

export type Lang = "en" | "fr";
export const LANGS: Lang[] = ["en", "fr"];

export type Page = "home" | "releases" | "reviews" | "guide" | "privacy";

/** Path of a page in a language, with the trailing slash the static export uses. */
export function pathFor(lang: Lang, page: Page): string {
  const base = lang === "en" ? "/" : "/fr/";
  return page === "home" ? base : `${base}${page}/`;
}

/** The features section of the home page, reachable from every page. */
export function featuresPath(lang: Lang): string {
  return `${pathFor(lang, "home")}#features`;
}

const en = {
  meta: {
    homeTitle: "Rohy: copy on your phone, paste on your computer",
    homeDescription:
      "Rohy links your Android phone and your computer. Text you copy on one arrives on the other, over your Wi-Fi, end-to-end encrypted. No account, no cloud.",
    releasesTitle: "What’s new in Rohy",
    releasesDescription: "What changes in each version of Rohy, and the files to download.",
    reviewsTitle: "Reviews of Rohy",
    reviewsDescription: "Tell us what works and what doesn’t. Reviews are published after they are read.",
    guideTitle: "Rohy guide: install, pair, send",
    guideDescription: "Install Rohy on Android, Mac, Windows or Linux, pair your phone with a QR code, choose how to send, and fix common problems.",
    privacyTitle: "Rohy and your privacy",
    privacyDescription: "What Rohy reads, sends and keeps, how your text travels over your Wi-Fi, end-to-end encrypted, and why it asks for accessibility.",
    notFoundTitle: "Page not found",
  },
  nav: {
    label: "Main",
    download: "Download",
    features: "Features",
    guide: "Guide",
    privacy: "Privacy",
    releases: "What’s new",
    reviews: "Reviews",
    menu: "Menu",
    closeMenu: "Close menu",
    otherLanguage: "Français",
    otherLanguageLabel: "Lire en français",
    language: "Language",
  },
  home: {
    badge: "Android ⇄ Mac, Windows, Linux",
    title: "Copy on your phone. Paste on your computer.",
    lead: "Rohy links your Android and your computer. Text you copy on one arrives on the other, over your Wi-Fi, end-to-end encrypted. No account, no cloud.",
    downloadFree: "Download for free",
    seeReleases: "See what’s new",
    versionLine: (v: string) => `Version ${v} · free and open source`,
    sourceCode: "source code",
    illustration: "A phone and a computer smiling at each other, linked by a heart",
    sentChip: "Text sent to the computer",
    downloadTitle: "Download Rohy",
    downloadLead: (v: string) => `Install the app on your phone and on your computer. Version ${v}.`,
    platforms: {
      android: {
        name: "Android",
        needs: "Android 10 or newer.",
        button: "Download the APK",
        note: "Android will ask you to allow the install.",
      },
      macos: {
        name: "macOS",
        needs: "macOS 14 or newer, Apple silicon or Intel. Lives in the menu bar.",
        button: "Download for Mac",
        note: "A .zip file: open it, then drag Rohy into Applications.",
      },
      windows: {
        name: "Windows",
        needs: "Windows 10 or 11, 64-bit. Lives next to the clock.",
        button: "Download for Windows",
        note: "A .zip file with Rohy.exe.",
      },
      linux: {
        name: "Linux",
        needs: "x86_64, Ubuntu 22.04 or similar (glibc 2.35+).",
        button: "Download for Linux",
        note: "A .tar.gz archive with the rohy program.",
      },
    },
    trustLabel: "In short",
    trust: [
      { mark: "E2E", title: "End-to-end encrypted", text: "Only your two devices can read what goes across." },
      { mark: "Wi-Fi", title: "On your Wi-Fi", text: "Straight across, no server, no cloud. No Wi-Fi? Your phone’s hotspot is enough, even with mobile data off." },
      { mark: "QR", title: "No account", text: "Pair with a QR code, that’s all." },
      { mark: "0 €", title: "Free and open source", text: "Open code, no ads, no trackers." },
    ],
    privacyLink: "What Rohy reads, sends and keeps →",
    featuresTitle: "What Rohy can do",
    featuresLead: "What you copy on the computer lands on the phone by itself. The other way, Android asks for a gesture from you: Rohy gives you several, pick yours.",
    toPhone: {
      title: "From the computer to the phone",
      badge: "Automatic",
      heading: "Copy on the computer, it’s already on the phone",
      text: "Cmd+C or Ctrl+C, and the text is in the phone’s clipboard. Nothing to tap, even with the phone in your pocket. Rohy sits quietly in the Mac menu bar, or next to the clock on Windows and Linux.",
      alt: "The Rohy menu in the Mac menu bar: connected to the phone, with the list of paired phones.",
    },
    toComputer: {
      title: "From the phone to the computer",
      badge: "One gesture, your choice",
      items: [
        { shot: "tile" as ScreenId, title: "Quick Settings tile", text: "Copy, swipe down from the top, tap the Rohy “Send” tile.", alt: "Android Quick Settings with the Rohy “Send” tile." },
        { shot: "handle" as ScreenId, title: "Handle on the edge", text: "Swipe the small handle: the text goes, even from a full-screen game.", alt: "The Rohy handle pulled out on the edge of the screen." },
        { shot: "selection" as ScreenId, title: "Selection and Share", text: "Select a text, then “Send to computer”. Or Share → “Computer (Rohy)”.", alt: "The text selection menu with “Send to computer”." },
      ],
    },
    upcomingTitle: "New in 0.3.0",
    upcoming: [
      { shot: "copyWatch" as ScreenId | null, badge: "New", title: "Send on copy", text: "Tap “Copy” and it’s sent. Off by default; passwords are never sent on their own.", alt: "The Rohy screen to turn on sending on copy." },
      { shot: null as ScreenId | null, badge: "New", title: "Verification codes", text: "With send on copy, the code you copy on the phone reaches the computer by itself, hidden, and is wiped after a minute.", alt: "A Mac notification from Rohy saying “Hidden content”." },
    ],
    stepsTitle: "Ready in three steps",
    guideLink: "Step-by-step guide →",
    steps: [
      "Install Rohy on your computer and on your Android.",
      "On the computer, choose “Pair a phone”, then scan the QR code with the app.",
      "Copy on one side, paste on the other. That’s it.",
    ],
    reviewTitle: "A review, an idea, a problem?",
    reviewLead: "Tell us what works and what doesn’t. Every message is read.",
    reviewButton: "Give my review",
  },
  releases: {
    title: "What’s new",
    lead: "What changes in each version of Rohy, and the files to download.",
    soon: "Coming soon",
    nextVersion: "Next version",
    latest: "Latest version",
    files: { android: "Android (APK)", macos: "macOS", windows: "Windows", linux: "Linux" },
    downloadFile: (name: string, version: string) => `Download ${name}, version ${version}`,
  },
  reviews: {
    title: "Your review of Rohy",
    lead: "What works, what doesn’t, an idea. Reviews are published after they are read.",
    name: "Your first name",
    nameHint: "Optional. Leave it empty to stay anonymous.",
    rating: "Your rating",
    star: (n: number) => (n === 1 ? "1 star" : `${n} stars`),
    devices: "You use Rohy with",
    deviceOptions: { mac: "Android and Mac", windows: "Android and Windows", linux: "Android and Linux" },
    body: "Your review",
    bodyCount: (n: number, max: number) => `${n} / ${max}`,
    robot: "Anti-robot check",
    consent: "I agree that my first name (if filled in) and my review are published on this site.",
    submit: "Send my review",
    sending: "Sending…",
    sentTitle: "Thank you, it’s sent!",
    sentText: "Your review will be read, then published here if it follows the rules.",
    sendAnother: "Send another review",
    errors: {
      rating: "Pick a rating from 1 to 5 stars.",
      body: "Write at least 10 characters.",
      token: "The anti-robot check didn’t pass. Try again.",
      network: "Couldn’t send your review. Check your connection and try again.",
      other: "Something is wrong in the form. Check it and try again.",
    },
    publishedTitle: "Published reviews",
    loading: "Loading reviews…",
    empty: "No published reviews yet. Yours could be the first.",
    loadError: "Reviews can’t be loaded right now.",
    anonymous: "Anonymous",
    ratingLabel: (n: number) => `Rating: ${n} out of 5`,
  },
  guide: {
    title: "Guide",
    lead: "Install Rohy, pair the phone and the computer, choose how to send. Allow five minutes.",
    tocLabel: "Contents",
    sections: [
      { id: "android", title: "1. Install on Android" },
      { id: "computer", title: "2. Install on the computer" },
      { id: "pair", title: "3. Pair the phone" },
      { id: "send", title: "4. Send from the phone to the computer" },
      { id: "copy", title: "5. Send on copy" },
    ],
    android: {
      steps: [
        "On the phone, open this site and tap “Download the APK”. Android 10 or newer.",
        "Open the downloaded file. Android asks you to allow installs from your browser: accept, then “Install”.",
        "Open Rohy and allow notifications: they keep the connection open.",
      ],
      note: "Had version 0.1.x? Uninstall it first, then pair again. This is the last time.",
    },
    computer: [
      { title: "Mac", text: "Open the .zip, drag Rohy into Applications. The first time, macOS blocks it: open System Settings → Privacy & Security, then “Open Anyway” (on macOS 14, right-click Rohy → Open also works). Rohy lives in the menu bar." },
      { title: "Windows", text: "Extract the .zip, run Rohy.exe. If SmartScreen shows up: “More info” → “Run anyway”. Rohy lives next to the clock." },
      { title: "Linux", text: "Extract the archive, run Rohy/rohy. On GNOME, the icon needs the “AppIndicator” extension (already there on Ubuntu)." },
    ],
    pair: {
      steps: [
        "Phone and computer on the same Wi-Fi, or the computer connected to the phone’s hotspot.",
        "On the computer, Rohy menu → “Pair a phone”. A QR code appears.",
        "In the Android app, tap “Scan the QR code” and point it at the computer screen.",
      ],
      note: "The QR code holds the computer’s key: nobody else can slip in between the two.",
      alt: "The “Pair a phone” window on the Mac, with its QR code (blurred here).",
    },
    send: {
      intro: "Android lets no app read the clipboard in the background. Pick the gesture that suits you:",
      items: [
        { label: "“Send” tile:", text: "in the app, “Quick Settings tile” → “Add”. After copying, swipe down from the top and tap it." },
        { label: "Send handle:", text: "in the app, turn on “Send handle”. After copying, swipe it towards the middle. Long-press to move it." },
        { label: "Selection:", text: "select a text, then “Send to computer” in the menu (⋮ if hidden)." },
        { label: "Share:", text: "from any app, Share → “Computer (Rohy)”." },
      ],
    },
    copy: {
      badge: "Option",
      intro: "No gesture at all: tap “Copy” and the text is sent. Rohy uses an accessibility service to know a copy just happened.",
      privacyLink: "Why, and what it does not read",
      steps: [
        "In the app, tap “Send on copy”, then “Open accessibility settings”.",
        "In Accessibility, open “Installed apps” (Samsung) or the list of services, then Rohy, and turn it on.",
      ],
      restrictedTitle: "Greyed out, “Restricted setting”? (Android 13 and newer)",
      restrictedText: "Android blocks accessibility for apps installed outside the Play Store. Go to Settings → Apps → Rohy, tap ⋮ at the top right, then “Allow restricted settings”. Then come back and turn Rohy on.",
    },
    faqTitle: "Questions and troubleshooting",
    faq: [
      { q: "Nothing arrives on the computer", a: "Check that both are on the same Wi-Fi, and not on a “guest” network: those often stop devices from seeing each other. The Android app should show “Connected”. If not, open the Rohy menu on the computer to see its state." },
      { q: "No Wi-Fi around?", a: "Turn on your phone’s mobile hotspot and connect the computer to it. Rohy only needs that link between the two, not the internet: it works even with mobile data off. If you leave data on, the computer may use your plan for everything else." },
      { q: "The connection drops when the screen is off", a: "Samsung and Huawei put apps to sleep. On the app’s home screen, “Keep the connection” has a button that opens the right setting (battery “Unrestricted” on Samsung, “Manage manually” on Huawei)." },
      { q: "Why can’t Android send everything by itself?", a: "Since Android 10, no app can read the clipboard in the background. Hence the tile, the handle, the selection menu and Share. Send on copy gets around this with accessibility, without root." },
      { q: "Linux: what I copy doesn’t reach the phone", a: "On GNOME with Wayland, an app can’t know you copied something. Send from the Rohy icon menu. On KDE, Xfce and Cinnamon, it works by itself." },
      { q: "Are passwords sent too?", a: "Not automatically: a text marked secret (password manager) is never sent on its own. With a deliberate gesture (tile, handle, Share), it is sent, since you asked for it. On the Mac, anything marked secret is never sent." },
      { q: "Several computers with one phone?", a: "Not yet: a phone is paired with one computer at a time. It’s planned." },
      { q: "Images and files?", a: "Not yet: Rohy sends text. It’s planned for later." },
    ],
  },
  privacy: {
    title: "Privacy",
    lead: "What you copy goes from your phone to your computer, encrypted, over your Wi-Fi. No server, no account, no analytics. Here are the details, without jargon.",
    path: { label: "The path of a text", phone: "Your phone", phoneNote: "encrypts with its key", middle: "your Wi-Fi, directly", middleNote: "no server in between", computer: "Your computer", computerNote: "the only one that can read" },
    readsTitle: "What Rohy reads",
    reads: [
      "The text you send, when you send it (tile, handle, selection, Share).",
      "On the computer: the text you copy, to send it to the paired phone.",
      "With “Send on copy”: the text you just copied, right after “Copy”.",
    ],
    neverTitle: "What Rohy never sends or keeps",
    never: [
      "Anything from your screens, messages or apps: the accessibility service only looks for “Copy”, and keeps nothing.",
      "Your images and files: Rohy only sends text.",
      "Your passwords when sending automatically: a text marked secret is never sent on its own.",
      "No history: Rohy doesn’t keep a list of what goes across.",
    ],
    crypto: {
      title: "End-to-end encrypted",
      text: "Each device creates its own key, which never leaves it. When pairing, the QR code gives the phone the computer’s public key: from then on they recognise each other with no go-between. Each text is encrypted before it leaves.",
      primitives: ["X25519 key exchange", "HKDF-SHA256", "ChaCha20-Poly1305"],
      open: "The protocol is published and the code is open:",
      protocol: "read the protocol",
      source: "source code",
    },
    accessibility: {
      title: "Why Rohy asks for accessibility",
      text: "Only for “Send on copy”, an option that is off by default. Android tells no app when you copy; without root, an accessibility service is the only way to know.",
      points: [
        "Android hands it short events from every app: the label of a tapped button, a pop-up message, a notification. Rohy only checks whether they say “Copy” or “Copied”, and keeps none of them.",
        "It is declared without access to window content: it cannot read the layout or the text of your screens.",
        "Turn it off whenever you like, in the app or in Android settings.",
      ],
    },
    secrets: { title: "Secrets on the computer", text: "Today, a text you send with a gesture (tile, handle, Share) reaches the computer like any other text, even a password. Verification codes sent on copy arrive hidden, kept out of clipboard managers’ history, and are wiped after a minute." },
    limits: { title: "The limits, honestly", text: "The protocol has not been audited yet. Keys are fixed: someone who stole a device’s key could read what they had recorded before. To remove a phone, forget it from the computer." },
    site: { title: "And this site?", text: "No trackers, no ads, no analytics. The review form keeps your first name (optional), your rating, your devices, the page language, your text and the date. The anti-robot check is done by Cloudflare Turnstile, which receives your IP address." },
  },
  footer: {
    by: "Rohy, by Kinga",
    copyright: "© 2026 Kinga",
  },
  notFound: {
    title: "This page doesn’t exist",
    text: "The link may be old or mistyped.",
    home: "Back to home",
  },
};

export type Dict = typeof en;

const fr: Dict = {
  meta: {
    homeTitle: "Rohy : copie sur ton téléphone, colle sur ton ordinateur",
    homeDescription:
      "Rohy relie ton Android et ton ordinateur. Un texte copié d’un côté arrive de l’autre, sur ton Wi-Fi, chiffré de bout en bout. Sans compte, sans cloud.",
    releasesTitle: "Nouveautés de Rohy",
    releasesDescription: "Ce qui change à chaque version de Rohy, et les fichiers à télécharger.",
    reviewsTitle: "Avis sur Rohy",
    reviewsDescription: "Dis-nous ce qui marche et ce qui coince. Les avis sont publiés après relecture.",
    guideTitle: "Guide de Rohy : installer, associer, envoyer",
    guideDescription: "Installer Rohy sur Android, Mac, Windows ou Linux, associer le téléphone avec un QR code, choisir comment envoyer, et régler les soucis courants.",
    privacyTitle: "Rohy et ta vie privée",
    privacyDescription: "Ce que Rohy lit, envoie et garde, le chemin d’un texte sur ton Wi-Fi, chiffré de bout en bout, et pourquoi il demande l’accessibilité.",
    notFoundTitle: "Page introuvable",
  },
  nav: {
    label: "Principale",
    download: "Télécharger",
    features: "Fonctionnalités",
    guide: "Guide",
    privacy: "Confidentialité",
    releases: "Nouveautés",
    reviews: "Avis",
    menu: "Menu",
    closeMenu: "Fermer le menu",
    otherLanguage: "English",
    otherLanguageLabel: "Read in English",
    language: "Langue",
  },
  home: {
    badge: "Android ⇄ Mac, Windows, Linux",
    title: "Copie sur ton téléphone. Colle sur ton ordinateur.",
    lead: "Rohy relie ton Android et ton ordinateur. Un texte copié d’un côté arrive de l’autre, sur ton Wi-Fi, chiffré de bout en bout. Sans compte, sans cloud.",
    downloadFree: "Télécharger gratuitement",
    seeReleases: "Voir les nouveautés",
    versionLine: (v: string) => `Version ${v} · gratuite et libre`,
    sourceCode: "code source",
    illustration: "Un téléphone et un ordinateur qui se sourient, reliés par un cœur",
    sentChip: "Texte envoyé à l’ordinateur",
    downloadTitle: "Télécharger Rohy",
    downloadLead: (v: string) => `Installe l’app sur ton téléphone et sur ton ordinateur. Version ${v}.`,
    platforms: {
      android: {
        name: "Android",
        needs: "Android 10 ou plus récent.",
        button: "Télécharger l’APK",
        note: "Android te demandera d’autoriser l’installation.",
      },
      macos: {
        name: "macOS",
        needs: "macOS 14 ou plus récent, puce Apple ou Intel. Dans la barre des menus.",
        button: "Télécharger pour Mac",
        note: "Fichier .zip à ouvrir, puis glisser Rohy dans Applications.",
      },
      windows: {
        name: "Windows",
        needs: "Windows 10 ou 11, 64 bits. Près de l’horloge.",
        button: "Télécharger pour Windows",
        note: "Fichier .zip avec Rohy.exe.",
      },
      linux: {
        name: "Linux",
        needs: "x86_64, Ubuntu 22.04 ou équivalent (glibc 2.35+).",
        button: "Télécharger pour Linux",
        note: "Archive .tar.gz avec l’exécutable rohy.",
      },
    },
    trustLabel: "En bref",
    trust: [
      { mark: "E2E", title: "Chiffré de bout en bout", text: "Seuls tes deux appareils lisent ce qui passe." },
      { mark: "Wi-Fi", title: "Sur ton Wi-Fi", text: "Directement, sans serveur ni cloud. Pas de Wi-Fi ? Le partage de connexion du téléphone suffit, même sans données mobiles." },
      { mark: "QR", title: "Sans compte", text: "On associe avec un QR code, c’est tout." },
      { mark: "0 €", title: "Gratuit et libre", text: "Code ouvert, pas de pub, pas de traceur." },
    ],
    privacyLink: "Ce que Rohy lit, envoie et garde →",
    featuresTitle: "Ce que Rohy sait faire",
    featuresLead: "Ce que tu copies sur l’ordinateur arrive tout seul sur le téléphone. Dans l’autre sens, Android exige un geste de ta part : Rohy t’en propose plusieurs, choisis le tien.",
    toPhone: {
      title: "De l’ordinateur au téléphone",
      badge: "Automatique",
      heading: "Copie sur l’ordinateur, c’est déjà sur le téléphone",
      text: "Cmd+C ou Ctrl+C, et le texte est dans le presse-papiers du téléphone. Rien à toucher, même téléphone en poche. Rohy vit discrètement dans la barre des menus du Mac, ou près de l’horloge sur Windows et Linux.",
      alt: "Le menu de Rohy dans la barre des menus du Mac : connecté au téléphone, avec la liste des téléphones associés.",
    },
    toComputer: {
      title: "Du téléphone à l’ordinateur",
      badge: "Un geste, au choix",
      items: [
        { shot: "tile" as ScreenId, title: "Tuile des réglages rapides", text: "Copie, glisse depuis le haut, touche la tuile « Envoyer » de Rohy.", alt: "Les réglages rapides d’Android avec la tuile « Envoyer » de Rohy." },
        { shot: "handle" as ScreenId, title: "Poignée sur le bord", text: "Fais glisser la petite poignée : ça part, même depuis un jeu en plein écran.", alt: "La poignée de Rohy ouverte sur le bord de l’écran." },
        { shot: "selection" as ScreenId, title: "Sélection et partage", text: "Sélectionne un texte, puis « Envoyer à l’ordinateur ». Ou Partager → « Ordinateur (Rohy) ».", alt: "Le menu de sélection de texte avec « Envoyer à l’ordinateur »." },
      ],
    },
    upcomingTitle: "Nouveau dans la 0.3.0",
    upcoming: [
      { shot: "copyWatch" as ScreenId | null, badge: "Nouveau", title: "Envoyer dès la copie", text: "Touche « Copier », c’est parti. Option éteinte par défaut ; les mots de passe ne partent jamais seuls.", alt: "L’écran de Rohy pour activer l’envoi dès la copie." },
      { shot: null as ScreenId | null, badge: "Nouveau", title: "Codes de vérification", text: "Avec l’envoi dès la copie, le code copié sur le téléphone arrive seul sur l’ordinateur, masqué, et s’efface au bout d’une minute.", alt: "Une notification de Rohy sur le Mac : « Contenu masqué »." },
    ],
    stepsTitle: "Prêt en trois gestes",
    guideLink: "Le guide pas à pas →",
    steps: [
      "Installe Rohy sur ton ordinateur et sur ton Android.",
      "Sur l’ordinateur, choisis « Associer un téléphone », puis scanne le QR code avec l’app.",
      "Copie d’un côté, colle de l’autre. C’est tout.",
    ],
    reviewTitle: "Un avis, une idée, un souci ?",
    reviewLead: "Dis-nous ce qui marche et ce qui coince. Chaque message est lu.",
    reviewButton: "Donner mon avis",
  },
  releases: {
    title: "Nouveautés",
    lead: "Ce qui change à chaque version de Rohy, et les fichiers à télécharger.",
    soon: "Bientôt",
    nextVersion: "Prochaine version",
    latest: "Dernière version",
    files: { android: "Android (APK)", macos: "macOS", windows: "Windows", linux: "Linux" },
    downloadFile: (name: string, version: string) => `Télécharger ${name}, version ${version}`,
  },
  reviews: {
    title: "Ton avis sur Rohy",
    lead: "Ce qui marche, ce qui coince, une idée. Les avis sont publiés après relecture.",
    name: "Ton prénom",
    nameHint: "Facultatif. Laisse vide pour rester anonyme.",
    rating: "Ta note",
    star: (n: number) => (n === 1 ? "1 étoile" : `${n} étoiles`),
    devices: "Tu utilises Rohy avec",
    deviceOptions: { mac: "Android et Mac", windows: "Android et Windows", linux: "Android et Linux" },
    body: "Ton avis",
    bodyCount: (n: number, max: number) => `${n} / ${max}`,
    robot: "Vérification anti-robot",
    consent: "J’accepte que mon prénom (s’il est rempli) et mon avis soient publiés sur ce site.",
    submit: "Envoyer mon avis",
    sending: "Envoi…",
    sentTitle: "Merci, c’est envoyé !",
    sentText: "Ton avis sera lu, puis publié ici s’il respecte les règles.",
    sendAnother: "Envoyer un autre avis",
    errors: {
      rating: "Choisis une note de 1 à 5 étoiles.",
      body: "Écris au moins 10 caractères.",
      token: "La vérification anti-robot n’est pas passée. Réessaie.",
      network: "Impossible d’envoyer ton avis. Vérifie ta connexion et réessaie.",
      other: "Quelque chose cloche dans le formulaire. Vérifie-le et réessaie.",
    },
    publishedTitle: "Avis publiés",
    loading: "Chargement des avis…",
    empty: "Aucun avis publié pour l’instant. Le tien peut être le premier.",
    loadError: "Les avis ne peuvent pas être chargés pour le moment.",
    anonymous: "Anonyme",
    ratingLabel: (n: number) => `Note : ${n} sur 5`,
  },
  guide: {
    title: "Guide",
    lead: "Installer Rohy, associer le téléphone et l’ordinateur, choisir comment envoyer. Compte cinq minutes.",
    tocLabel: "Sommaire",
    sections: [
      { id: "android", title: "1. Installer sur Android" },
      { id: "computer", title: "2. Installer sur l’ordinateur" },
      { id: "pair", title: "3. Associer le téléphone" },
      { id: "send", title: "4. Envoyer du téléphone vers l’ordinateur" },
      { id: "copy", title: "5. Envoyer dès la copie" },
    ],
    android: {
      steps: [
        "Sur le téléphone, ouvre ce site et touche « Télécharger l’APK ». Android 10 ou plus récent.",
        "Ouvre le fichier téléchargé. Android demande d’autoriser l’installation depuis ton navigateur : accepte, puis « Installer ».",
        "Ouvre Rohy et autorise les notifications : elles gardent la connexion ouverte.",
      ],
      note: "Tu avais une version 0.1.x ? Désinstalle-la d’abord, puis associe à nouveau. C’est la dernière fois.",
    },
    computer: [
      { title: "Mac", text: "Ouvre le .zip, glisse Rohy dans Applications. La première fois, macOS le bloque : ouvre Réglages Système → Confidentialité et sécurité, puis « Ouvrir quand même » (sur macOS 14, clic droit sur Rohy → Ouvrir marche aussi). Rohy vit dans la barre des menus." },
      { title: "Windows", text: "Extrais le .zip, lance Rohy.exe. Si SmartScreen s’affiche : « Informations complémentaires » → « Exécuter quand même ». Rohy vit près de l’horloge." },
      { title: "Linux", text: "Extrais l’archive, lance Rohy/rohy. Sous GNOME, l’icône demande l’extension « AppIndicator » (déjà là sur Ubuntu)." },
    ],
    pair: {
      steps: [
        "Téléphone et ordinateur sur le même Wi-Fi, ou l’ordinateur connecté au partage de connexion du téléphone.",
        "Sur l’ordinateur, menu de Rohy → « Associer un téléphone ». Un QR code s’affiche.",
        "Dans l’app Android, touche « Scanner le QR code » et vise l’écran de l’ordinateur.",
      ],
      note: "Le QR code contient la clé de l’ordinateur : personne d’autre ne peut se glisser entre les deux.",
      alt: "La fenêtre « Associer un téléphone » du Mac, avec son QR code (flouté ici).",
    },
    send: {
      intro: "Android ne laisse aucune app lire le presse-papiers en arrière-plan. Choisis le geste qui te va :",
      items: [
        { label: "Tuile « Envoyer » :", text: "dans l’app, « Tuile des réglages rapides » → « Ajouter ». Après avoir copié, glisse depuis le haut et touche-la." },
        { label: "Poignée d’envoi :", text: "dans l’app, active « Poignée d’envoi ». Après avoir copié, fais-la glisser vers le centre. Appui long pour la déplacer." },
        { label: "Sélection :", text: "sélectionne un texte, puis « Envoyer à l’ordinateur » dans le menu (⋮ si caché)." },
        { label: "Partager :", text: "depuis n’importe quelle app, Partager → « Ordinateur (Rohy) »." },
      ],
    },
    copy: {
      badge: "Option",
      intro: "Plus aucun geste : tu touches « Copier », le texte part. Rohy passe par un service d’accessibilité pour savoir qu’une copie vient d’avoir lieu.",
      privacyLink: "Pourquoi, et ce qu’il ne lit pas",
      steps: [
        "Dans l’app, touche « Envoyer dès la copie », puis « Ouvrir les réglages d’accessibilité ».",
        "Dans Accessibilité, ouvre « Applications installées » (Samsung) ou la liste des services, puis Rohy, et active-le.",
      ],
      restrictedTitle: "Grisé, « Paramètre restreint » ? (Android 13 et plus)",
      restrictedText: "Android bloque l’accessibilité des apps installées hors Play Store. Va dans Réglages → Applications → Rohy, touche ⋮ en haut à droite, puis « Autoriser les paramètres restreints ». Reviens ensuite activer Rohy.",
    },
    faqTitle: "Questions et dépannage",
    faq: [
      { q: "Rien n’arrive sur l’ordinateur", a: "Vérifie que les deux sont sur le même Wi-Fi, et pas sur un réseau « invité » : ces réseaux empêchent souvent les appareils de se voir. L’app Android doit afficher « Connecté ». Sinon, ouvre le menu de Rohy sur l’ordinateur pour voir son état." },
      { q: "Pas de Wi-Fi sous la main ?", a: "Active le point d’accès mobile (partage de connexion) de ton téléphone et connecte l’ordinateur à ce réseau. Rohy n’a besoin que de ce lien entre les deux, pas d’Internet : ça marche même avec les données mobiles coupées. Si tu les laisses allumées, l’ordinateur peut utiliser ton forfait pour le reste." },
      { q: "La connexion se coupe quand l’écran est éteint", a: "Samsung et Huawei mettent les apps en veille. Sur l’accueil de l’app, « Garder la connexion » propose un bouton qui ouvre le bon réglage (batterie « Non restreinte » sur Samsung, « Gérer manuellement » sur Huawei)." },
      { q: "Pourquoi Android ne peut-il pas tout envoyer seul ?", a: "Depuis Android 10, aucune app ne peut lire le presse-papiers en arrière-plan. D’où la tuile, la poignée, le menu de sélection et le partage. L’envoi dès la copie contourne cette limite avec l’accessibilité, sans root." },
      { q: "Linux : ce que je copie n’arrive pas sur le téléphone", a: "Sous GNOME en Wayland, une app ne peut pas savoir qu’on a copié. Envoie depuis le menu de l’icône de Rohy. Sous KDE, Xfce et Cinnamon, ça marche tout seul." },
      { q: "Les mots de passe partent-ils aussi ?", a: "Pas en automatique : un texte marqué secret (gestionnaire de mots de passe) ne part jamais seul. Par un geste volontaire (tuile, poignée, partage), il part, puisque tu l’as demandé. Sur le Mac, ce qui est marqué secret n’est jamais envoyé." },
      { q: "Plusieurs ordinateurs avec un même téléphone ?", a: "Pas encore : un téléphone est associé à un ordinateur à la fois. C’est prévu." },
      { q: "Images et fichiers ?", a: "Pas encore : Rohy envoie du texte. C’est prévu après." },
    ],
  },
  privacy: {
    title: "Confidentialité",
    lead: "Ce que tu copies passe de ton téléphone à ton ordinateur, chiffré, sur ton Wi-Fi. Pas de serveur, pas de compte, pas de statistiques. Voici le détail, sans jargon.",
    path: { label: "Le chemin d’un texte", phone: "Ton téléphone", phoneNote: "chiffre avec sa clé", middle: "ton Wi-Fi, directement", middleNote: "aucun serveur au milieu", computer: "Ton ordinateur", computerNote: "seul à pouvoir lire" },
    readsTitle: "Ce que Rohy lit",
    reads: [
      "Le texte que tu envoies, au moment où tu l’envoies (tuile, poignée, sélection, partage).",
      "Sur l’ordinateur : le texte que tu copies, pour l’envoyer au téléphone associé.",
      "Avec « Envoyer dès la copie » : le texte que tu viens de copier, juste après « Copier ».",
    ],
    neverTitle: "Ce que Rohy n’envoie ni ne garde jamais",
    never: [
      "Rien de tes écrans, de tes messages ou de tes apps : le service d’accessibilité ne cherche que « Copier », et ne garde rien.",
      "Tes images et tes fichiers : Rohy n’envoie que du texte.",
      "Tes mots de passe en envoi automatique : un texte marqué secret ne part jamais seul.",
      "Pas d’historique : Rohy ne garde pas la liste de ce qui passe.",
    ],
    crypto: {
      title: "Chiffré de bout en bout",
      text: "Chaque appareil crée sa propre clé, qui ne le quitte jamais. Au moment de l’association, le QR code donne au téléphone la clé publique de l’ordinateur : ils se reconnaissent ensuite sans intermédiaire. Chaque texte est chiffré avant de partir.",
      primitives: ["Échange de clés X25519", "HKDF-SHA256", "ChaCha20-Poly1305"],
      open: "Le protocole est publié et le code est libre :",
      protocol: "lire le protocole",
      source: "code source",
    },
    accessibility: {
      title: "Pourquoi Rohy demande l’accessibilité",
      text: "Seulement pour « Envoyer dès la copie », une option éteinte par défaut. Android ne prévient aucune app quand tu copies ; sans root, le service d’accessibilité est le seul moyen de le savoir.",
      points: [
        "Android lui transmet de courts événements de toutes les apps : le nom d’un bouton touché, un message bref, une notification. Rohy vérifie seulement s’ils disent « Copier » ou « Copié », et n’en garde aucun.",
        "Il est déclaré sans accès au contenu des fenêtres : il ne peut pas lire la mise en page ni le texte de tes écrans.",
        "Tu l’éteins quand tu veux, dans l’app ou dans les réglages d’Android.",
      ],
    },
    secrets: { title: "Les secrets sur l’ordinateur", text: "Aujourd’hui, un texte envoyé par un geste (tuile, poignée, partage) arrive sur l’ordinateur comme n’importe quel texte, même un mot de passe. Les codes de vérification envoyés dès la copie arrivent masqués, hors de l’historique des gestionnaires de presse-papiers, et s’effacent au bout d’une minute." },
    limits: { title: "Les limites, franchement", text: "Le protocole n’a pas encore été audité. Les clés sont fixes : si quelqu’un volait la clé d’un appareil, il pourrait lire ce qu’il aurait enregistré avant. Pour retirer un téléphone, oublie-le depuis l’ordinateur." },
    site: { title: "Et ce site ?", text: "Aucun traceur, aucune publicité, aucune statistique. Le formulaire d’avis garde ton prénom (facultatif), ta note, tes appareils, la langue de la page, ton texte et la date. La vérification anti-robot est faite par Cloudflare Turnstile, qui reçoit ton adresse IP." },
  },
  footer: {
    by: "Rohy, par Kinga",
    copyright: "© 2026 Kinga",
  },
  notFound: {
    title: "Cette page n’existe pas",
    text: "Le lien est peut-être ancien ou mal tapé.",
    home: "Retour à l’accueil",
  },
};

export const DICTS: Record<Lang, Dict> = { en, fr };

export function t(lang: Lang): Dict {
  return DICTS[lang];
}

export function formatDate(iso: string, lang: Lang): string {
  return new Intl.DateTimeFormat(lang === "fr" ? "fr-FR" : "en-US", {
    day: "numeric",
    month: "long",
    year: "numeric",
    timeZone: "UTC",
  }).format(new Date(iso));
}
