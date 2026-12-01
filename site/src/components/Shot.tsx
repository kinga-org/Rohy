import { SCREENS, type ScreenId } from "@/content/screens";

/** A real screenshot inside a plain phone or laptop frame. */
export function Shot({ id, alt, small = false }: { id: ScreenId; alt: string; small?: boolean }) {
  const s = SCREENS[id];
  return (
    <div className={`shot shot-${s.device}${small ? " shot-small" : ""}`}>
      <img src={s.file} width={s.width} height={s.height} alt={alt} loading="lazy" decoding="async" />
    </div>
  );
}
