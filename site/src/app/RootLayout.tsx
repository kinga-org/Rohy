import type { ReactNode } from "react";
import type { Viewport } from "next";
import type { Lang } from "@/content/i18n";
import { REVEAL_BOOT } from "@/components/reveal";
import { inter } from "./fonts";
import "./globals.css";

export const viewport: Viewport = { themeColor: "#F4F9FA", width: "device-width", initialScale: 1 };

export function RootLayout({ lang, children }: { lang: Lang; children: ReactNode }) {
  return (
    <html lang={lang} className={inter.variable} suppressHydrationWarning>
      <head>
        {/* Our own constant, no user text: decides before the first paint whether blocks may animate in. */}
        <script dangerouslySetInnerHTML={{ __html: REVEAL_BOOT }} />
      </head>
      <body>{children}</body>
    </html>
  );
}
