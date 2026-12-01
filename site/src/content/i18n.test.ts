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
  it("mark what is not released yet", () => {
    expect(DICTS.en.home.upcoming.map((u) => u.badge)).toEqual(["Next version", "Coming soon"]);
    expect(DICTS.fr.home.upcoming.map((u) => u.badge)).toEqual(["Prochaine version", "Bientôt"]);
  });
});

describe("guide", () => {
  it("has the same sections and questions in both languages", () => {
    expect(DICTS.en.guide.faq).toHaveLength(7);
    expect(DICTS.fr.guide.faq).toHaveLength(7);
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
});

describe("formatDate", () => {
  it("writes the date in the page language", () => {
    expect(formatDate("2026-11-19", "en")).toBe("November 19, 2026");
    expect(formatDate("2026-11-19", "fr")).toBe("19 novembre 2026");
  });
});
