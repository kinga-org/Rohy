import { describe, expect, it } from "vitest";
import sitemap from "./sitemap";

describe("sitemap", () => {
  it("lists every page in both languages", () => {
    const urls = sitemap().map((entry) => entry.url);
    expect(urls).toHaveLength(10);
    expect(urls).toContain("https://rohy.kingalabs.com/guide/");
    expect(urls).toContain("https://rohy.kingalabs.com/fr/guide/");
    expect(urls).toContain("https://rohy.kingalabs.com/privacy/");
    expect(urls).toContain("https://rohy.kingalabs.com/fr/privacy/");
  });
});
