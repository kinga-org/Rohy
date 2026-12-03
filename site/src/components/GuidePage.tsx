import Link from "next/link";
import { pathFor, t, type Lang } from "@/content/i18n";
import { Shell } from "./Shell";
import { Shot } from "./Shot";

export function GuidePage({ lang }: { lang: Lang }) {
  const d = t(lang).guide;
  const [android, computer, pair, send, copy] = d.sections;
  return (
    <Shell lang={lang} page="guide">
      <div className="doc-layout">
        <nav aria-label={d.tocLabel} className="toc">
          <span className="toc-label">{d.tocLabel}</span>
          {d.sections.map((s) => <a key={s.id} href={`#${s.id}`}>{s.title}</a>)}
          <a href="#faq">{d.faqTitle}</a>
        </nav>

        <main className="doc-main">
          <div className="stack" style={{ gap: 8 }}>
            <h1 className="page-title">{d.title}</h1>
            <p className="lead lead-lg">{d.lead}</p>
          </div>

          <section id={android.id} className="doc-card" data-reveal>
            <h2>{android.title}</h2>
            <ol className="doc-list">{d.android.steps.map((x) => <li key={x}>{x}</li>)}</ol>
            <p className="callout callout-sun">{d.android.note}</p>
          </section>

          <section id={computer.id} className="doc-card" data-reveal>
            <h2>{computer.title}</h2>
            <div className="os-grid">
              {d.computer.map((c) => (
                <article key={c.title} className="os-card">
                  <h3>{c.title}</h3>
                  <p>{c.text}</p>
                </article>
              ))}
            </div>
          </section>

          <section id={pair.id} className="doc-card" data-reveal>
            <h2>{pair.title}</h2>
            <div className="pair-row">
              <div className="stack" style={{ gap: 14, flex: "1 1 300px" }}>
                <ol className="doc-list">{d.pair.steps.map((x) => <li key={x}>{x}</li>)}</ol>
                <p className="doc-note">{d.pair.note}</p>
              </div>
              <div className="pair-shot"><Shot id="macPair" alt={d.pair.alt} /></div>
            </div>
          </section>

          <section id={send.id} className="doc-card" data-reveal>
            <h2>{send.title}</h2>
            <p className="doc-text">{d.send.intro}</p>
            <ul className="doc-list">
              {d.send.items.map((x) => <li key={x.label}><strong>{x.label}</strong> {x.text}</li>)}
            </ul>
          </section>

          <section id={copy.id} className="doc-card" data-reveal>
            <div className="release-head">
              <h2>{copy.title}</h2>
              <span className="badge badge-sun">{d.copy.badge}</span>
            </div>
            <p className="doc-text">
              {d.copy.intro} <Link href={pathFor(lang, "privacy")}>{d.copy.privacyLink}</Link>
            </p>
            <ol className="doc-list">{d.copy.steps.map((x) => <li key={x}>{x}</li>)}</ol>
            <div className="callout">
              <strong>{d.copy.restrictedTitle}</strong>
              <span>{d.copy.restrictedText}</span>
            </div>
          </section>

          <section id="faq" className="faq" aria-labelledby="faq-title" data-reveal>
            <h2 id="faq-title">{d.faqTitle}</h2>
            {d.faq.map((x) => (
              <details key={x.q}>
                <summary>{x.q}</summary>
                <p>{x.a}</p>
              </details>
            ))}
          </section>
        </main>
      </div>
    </Shell>
  );
}
