import { GuidePage } from "@/components/GuidePage";
import { pageMetadata } from "../../metadata";

export const metadata = pageMetadata("en", "guide");

export default function Page() {
  return <GuidePage lang="en" />;
}
