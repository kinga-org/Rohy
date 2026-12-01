import { existsSync } from "node:fs";
import { fileURLToPath } from "node:url";
import { describe, expect, it } from "vitest";
import { CLIP, SCREENS } from "./screens";

const publicFile = (path: string) => fileURLToPath(new URL(`../../public${path}`, import.meta.url));

describe("screens", () => {
  it("point at files that exist, so the site never shows a broken image", () => {
    for (const screen of Object.values(SCREENS)) expect(existsSync(publicFile(screen.file)), screen.file).toBe(true);
    expect(existsSync(publicFile(CLIP.video)), CLIP.video).toBe(true);
    expect(existsSync(publicFile(CLIP.poster)), CLIP.poster).toBe(true);
  });

  it("declare their size, so the page does not jump while they load", () => {
    for (const screen of Object.values(SCREENS)) {
      expect(screen.width).toBeGreaterThan(0);
      expect(screen.height).toBeGreaterThan(0);
    }
  });
});
