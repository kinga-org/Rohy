"use client";

import { useEffect, useRef, useState } from "react";
import { CLIP } from "@/content/screens";

/** The copy → arrives loop. It plays by itself unless the visitor asked for less motion. */
export function Clip({ label }: { label: string }) {
  const ref = useRef<HTMLVideoElement>(null);
  const [reduced, setReduced] = useState(false);

  useEffect(() => {
    const query = window.matchMedia("(prefers-reduced-motion: reduce)");
    const apply = () => {
      setReduced(query.matches);
      const video = ref.current;
      if (!video) return;
      if (query.matches) video.pause();
      else video.play().catch(() => {});
    };
    apply();
    query.addEventListener("change", apply);
    return () => query.removeEventListener("change", apply);
  }, []);

  return (
    <video
      ref={ref}
      className="clip"
      src={CLIP.video}
      poster={CLIP.poster}
      width={CLIP.width}
      height={CLIP.height}
      muted
      loop
      playsInline
      preload="metadata"
      controls={reduced}
      aria-label={label}
    />
  );
}
