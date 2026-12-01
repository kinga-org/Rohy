/**
 * Real screenshots of the apps, in public/screens/. Demo text only: never a capture with personal data.
 * Width and height are the file's own pixels, so the page keeps its layout while images load.
 */

export type ScreenId = "macMenu" | "tile" | "handle" | "selection" | "copyWatch" | "concealed";

export interface Screen {
  file: string;
  device: "phone" | "mac";
  width: number;
  height: number;
}

export const SCREENS: Record<ScreenId, Screen> = {
  macMenu: { file: "/screens/mac-menu.webp", device: "mac", width: 1280, height: 800 },
  tile: { file: "/screens/tile.webp", device: "phone", width: 1080, height: 2340 },
  handle: { file: "/screens/handle.webp", device: "phone", width: 1080, height: 2340 },
  selection: { file: "/screens/selection.webp", device: "phone", width: 1080, height: 2340 },
  copyWatch: { file: "/screens/copy-watch.webp", device: "phone", width: 1080, height: 2340 },
  concealed: { file: "/screens/concealed.webp", device: "mac", width: 1280, height: 800 },
};

/** Short muted loop: text chosen on the phone, pasted on the Mac. */
export const CLIP = { video: "/screens/clip.mp4", poster: "/screens/clip-poster.webp" };
