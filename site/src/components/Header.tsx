"use client";

import Link from "next/link";
import { useEffect, useId, useRef, useState } from "react";
import { featuresPath, pathFor, t, type Lang, type Page } from "@/content/i18n";
import { Logo, MenuIcon } from "./Icons";
import { LangSwitch } from "./LangSwitch";

/** Site header. On phones the links move into a menu so the bar stays on one line. */
export function Header({ lang, page }: { lang: Lang; page: Page }) {
  const d = t(lang).nav;
  const [open, setOpen] = useState(false);
  const [scrolled, setScrolled] = useState(false);
  const panelId = useId();
  const buttonRef = useRef<HTMLButtonElement>(null);
  const download = `${pathFor(lang, "home")}#download`;

  useEffect(() => {
    const onScroll = () => setScrolled(window.scrollY > 4);
    onScroll();
    window.addEventListener("scroll", onScroll, { passive: true });
    return () => window.removeEventListener("scroll", onScroll);
  }, []);

  useEffect(() => {
    if (!open) return;
    const onKey = (event: KeyboardEvent) => {
      if (event.key === "Escape") {
        setOpen(false);
        buttonRef.current?.focus();
      }
    };
    document.addEventListener("keydown", onKey);
    return () => document.removeEventListener("keydown", onKey);
  }, [open]);

  const current = (p: Page) => (p === page ? "page" : undefined);
  const close = () => setOpen(false);

  return (
    <div className="header-bar" data-scrolled={scrolled}>
    <header className="header">
      <Link href={pathFor(lang, "home")} className="brand">
        <Logo />
        <span className="brand-name">Rohy</span>
      </Link>
      <span className="spacer" />
      <nav aria-label={d.label} className="links">
        <Link href={featuresPath(lang)}>{d.features}</Link>
        <Link href={pathFor(lang, "guide")} aria-current={current("guide")}>{d.guide}</Link>
        <Link href={pathFor(lang, "releases")} aria-current={current("releases")}>{d.releases}</Link>
        <Link href={pathFor(lang, "reviews")} aria-current={current("reviews")}>{d.reviews}</Link>
      </nav>
      <LangSwitch lang={lang} page={page} label={d.language} className="lang-header" />
      <Link href={download} className="pill pill-primary cta">{d.download}</Link>
      <button
        ref={buttonRef}
        type="button"
        className="menu-button"
        aria-label={open ? d.closeMenu : d.menu}
        aria-expanded={open}
        aria-controls={panelId}
        onClick={() => setOpen((v) => !v)}
      >
        <MenuIcon open={open} />
      </button>
      {open && (
        <nav id={panelId} aria-label={d.label} className="menu-panel">
          <Link href={download} onClick={close}>{d.download}</Link>
          <Link href={featuresPath(lang)} onClick={close}>{d.features}</Link>
          <Link href={pathFor(lang, "guide")} aria-current={current("guide")} onClick={close}>{d.guide}</Link>
          <Link href={pathFor(lang, "releases")} aria-current={current("releases")} onClick={close}>{d.releases}</Link>
          <Link href={pathFor(lang, "reviews")} aria-current={current("reviews")} onClick={close}>{d.reviews}</Link>
          <Link href={pathFor(lang, "privacy")} aria-current={current("privacy")} onClick={close}>{d.privacy}</Link>
          <hr />
          <div className="menu-lang">
            <span>{d.language}</span>
            <LangSwitch lang={lang} page={page} label={d.language} onPick={close} />
          </div>
        </nav>
      )}
    </header>
    </div>
  );
}
