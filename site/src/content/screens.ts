/**
 * Real screenshots of the apps, in public/screens/. Demo text only: never a capture with personal data.
 * Width and height are the file's own pixels, so the page keeps its layout while images load.
 */

export type ScreenId = "macMenu" | "tile" | "handle" | "selection" | "copyWatch";

export interface Screen {
  file: string;
  /** phone and mac get a device frame; panel is a cropped part of a screen, shown as is. */
  device: "phone" | "mac" | "panel";
  width: number;
  height: number;
}

export const SCREENS: Record<ScreenId, Screen> = {
  macMenu: { file: "/screens/mac-menu.webp", device: "mac", width: 1280, height: 800 },
  tile: { file: "/screens/tile.webp", device: "panel", width: 720, height: 477 },
  handle: { file: "/screens/handle.webp", device: "phone", width: 720, height: 1093 },
  selection: { file: "/screens/selection.webp", device: "phone", width: 720, height: 1213 },
  copyWatch: { file: "/screens/copy-watch.webp", device: "panel", width: 720, height: 913 },
};

/** Short muted loop: text chosen on the phone, pasted on the Mac. */
export const CLIP = { video: "/screens/clip.mp4", poster: "/screens/clip-poster.webp", width: 540, height: 1170 };
