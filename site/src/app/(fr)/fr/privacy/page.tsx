import { PrivacyPage } from "@/components/PrivacyPage";
import { pageMetadata } from "../../../metadata";

export const metadata = pageMetadata("fr", "privacy");

export default function Page() {
  return <PrivacyPage lang="fr" />;
}
