import { GuidePage } from "@/components/GuidePage";
import { pageMetadata } from "../../../metadata";

export const metadata = pageMetadata("fr", "guide");

export default function Page() {
  return <GuidePage lang="fr" />;
}
