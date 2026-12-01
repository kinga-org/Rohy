import type { Lang } from "@/content/i18n";
import { Shell } from "./Shell";

export function PrivacyPage({ lang }: { lang: Lang }) {
  return (
    <Shell lang={lang} page="privacy">
      <main />
    </Shell>
  );
}
