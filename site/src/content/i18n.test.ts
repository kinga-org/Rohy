import { describe, expect, it } from "vitest";
import { DICTS, featuresPath, formatDate, pathFor } from "./i18n";

describe("pathFor", () => {
  it("puts English at the root and French under /fr", () => {
    expect(pathFor("en", "home")).toBe("/");
    expect(pathFor("en", "releases")).toBe("/releases/");
    expect(pathFor("fr", "home")).toBe("/fr/");
    expect(pathFor("fr", "reviews")).toBe("/fr/reviews/");
  });

  it("has the guide and privacy pages in both languages", () => {
    expect(pathFor("en", "guide")).toBe("/guide/");
    expect(pathFor("fr", "guide")).toBe("/fr/guide/");
    expect(pathFor("en", "privacy")).toBe("/privacy/");
    expect(pathFor("fr", "privacy")).toBe("/fr/privacy/");
  });
});

describe("featuresPath", () => {
  it("points at the features section of the home page, from any page", () => {
    expect(featuresPath("en")).toBe("/#features");
    expect(featuresPath("fr")).toBe("/fr/#features");
  });
});

describe("dictionaries", () => {
  it("have the same lists in both languages", () => {
    expect(DICTS.fr.home.trust).toHaveLength(DICTS.en.home.trust.length);
    expect(DICTS.fr.home.toComputer.items).toHaveLength(DICTS.en.home.toComputer.items.length);
    expect(DICTS.fr.home.upcoming).toHaveLength(DICTS.en.home.upcoming.length);
    expect(DICTS.fr.home.steps).toHaveLength(DICTS.en.home.steps.length);
  });

  it("have no empty text", () => {
    const walk = (value: unknown): void => {
      if (typeof value === "string") expect(value.trim()).not.toBe("");
      else if (value && typeof value === "object") Object.values(value).forEach(walk);
    };
    walk(DICTS);
  });
});

describe("home features", () => {
  it("present send on copy and verification codes as released in 0.3.0", () => {
    expect(DICTS.en.home.upcomingTitle).toBe("New in 0.3.0");
    expect(DICTS.fr.home.upcomingTitle).toBe("Nouveau dans la 0.3.0");
    expect(DICTS.en.home.upcoming.map((u) => u.badge)).toEqual(["New", "New"]);
    expect(DICTS.fr.home.upcoming.map((u) => u.badge)).toEqual(["Nouveau", "Nouveau"]);
  });
});

describe("guide", () => {
  it("has the same sections and questions in both languages", () => {
    expect(DICTS.en.guide.faq).toHaveLength(8);
    expect(DICTS.fr.guide.faq).toHaveLength(8);
    expect(DICTS.fr.guide.sections.map((x) => x.id)).toEqual(DICTS.en.guide.sections.map((x) => x.id));
    expect(DICTS.en.guide.sections.map((x) => x.id)).toEqual(["android", "computer", "pair", "send", "copy"]);
  });
});

describe("privacy", () => {
  it("lists the same points in both languages and says the protocol is not audited", () => {
    expect(DICTS.fr.privacy.reads).toHaveLength(DICTS.en.privacy.reads.length);
    expect(DICTS.fr.privacy.never).toHaveLength(DICTS.en.privacy.never.length);
    expect(DICTS.en.privacy.limits.text).toContain("audited");
    expect(DICTS.fr.privacy.limits.text).toContain("audité");
  });

  it("says only verification codes sent on copy arrive hidden", () => {
    expect(DICTS.en.privacy.secrets.text).toContain("Verification codes sent on copy arrive hidden");
    expect(DICTS.fr.privacy.secrets.text).toContain("Les codes de vérification envoyés dès la copie arrivent masqués");
    expect(DICTS.en.privacy.secrets.text).toContain("like any other text");
    expect(DICTS.fr.privacy.secrets.text).toContain("comme n’importe quel texte");
  });

  it("does not claim Android stops the accessibility service from seeing events", () => {
    const all = JSON.stringify([DICTS.en.privacy, DICTS.fr.privacy]);
    expect(all).not.toContain("Android stops it");
    expect(all).not.toContain("Android l’empêche");
  });

  it("lists everything the review form stores", () => {
    expect(DICTS.en.privacy.site.text).toContain("IP address");
    expect(DICTS.fr.privacy.site.text).toContain("adresse IP");
  });
});

describe("guide", () => {
  it("covers the macOS 15 Gatekeeper route", () => {
    expect(DICTS.en.guide.computer[0].text).toContain("Open Anyway");
    expect(DICTS.fr.guide.computer[0].text).toContain("Ouvrir quand même");
  });
});

describe("formatDate", () => {
  it("writes the date in the page language", () => {
    expect(formatDate("2026-11-19", "en")).toBe("November 19, 2026");
    expect(formatDate("2026-11-19", "fr")).toBe("19 novembre 2026");
  });
});
