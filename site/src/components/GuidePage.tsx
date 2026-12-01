import type { Lang } from "@/content/i18n";
import { Shell } from "./Shell";

export function GuidePage({ lang }: { lang: Lang }) {
  return (
    <Shell lang={lang} page="guide">
      <main />
    </Shell>
  );
}
