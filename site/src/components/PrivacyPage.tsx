import { t, type Lang } from "@/content/i18n";
import { CheckIcon } from "./Icons";
import { Shell } from "./Shell";

const PROTOCOL_URL = "https://github.com/kinga-org/Rohy/blob/main/docs/protocol.md";
const SOURCE_URL = "https://github.com/kinga-org/Rohy";

function CrossIcon() {
  return (
    <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.4" strokeLinecap="round" aria-hidden="true">
      <line x1="6" y1="6" x2="18" y2="18" /><line x1="18" y1="6" x2="6" y2="18" />
    </svg>
  );
}

function LockIcon() {
  return (
    <svg width="28" height="28" viewBox="0 0 24 24" fill="none" stroke="var(--sun)" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
      <rect x="5" y="11" width="14" height="10" rx="2" /><path d="M8 11V7a4 4 0 0 1 8 0v4" />
    </svg>
  );
}

export function PrivacyPage({ lang }: { lang: Lang }) {
  const d = t(lang).privacy;
  return (
    <Shell lang={lang} page="privacy">
      <main className="privacy-main">
        <div className="stack" style={{ gap: 10 }}>
          <h1 className="page-title">{d.title}</h1>
          <p className="lead lead-lg" style={{ maxWidth: 720 }}>{d.lead}</p>
        </div>

        <section aria-label={d.path.label} className="data-path" data-reveal>
          <div className="path-end"><strong>{d.path.phone}</strong><span>{d.path.phoneNote}</span></div>
          <div className="path-middle">
            <LockIcon />
            <span>{d.path.middle}</span>
            <span className="path-line" aria-hidden="true" />
            <span className="path-note">{d.path.middleNote}</span>
          </div>
          <div className="path-end"><strong>{d.path.computer}</strong><span>{d.path.computerNote}</span></div>
        </section>

        <div className="pair-grid" data-reveal-group>
          <section className="doc-card" data-reveal>
            <h2 className="icon-title"><span className="icon-tile icon-ok"><CheckIcon /></span>{d.readsTitle}</h2>
            <ul className="doc-list">{d.reads.map((x) => <li key={x}>{x}</li>)}</ul>
          </section>
          <section className="doc-card" data-reveal>
            <h2 className="icon-title"><span className="icon-tile icon-no"><CrossIcon /></span>{d.neverTitle}</h2>
            <ul className="doc-list">{d.never.map((x) => <li key={x}>{x}</li>)}</ul>
          </section>
        </div>

        <section className="doc-card" data-reveal>
          <h2>{d.crypto.title}</h2>
          <p className="doc-text">{d.crypto.text}</p>
          <div className="files">{d.crypto.primitives.map((x) => <span key={x} className="primitive">{x}</span>)}</div>
          <p className="doc-note">
            {d.crypto.open} <a href={PROTOCOL_URL}>{d.crypto.protocol}</a> · <a href={SOURCE_URL}>{d.crypto.source}</a>
          </p>
        </section>

        <section className="doc-card" data-reveal>
          <h2>{d.accessibility.title}</h2>
          <p className="doc-text">{d.accessibility.text}</p>
          <ul className="doc-list">{d.accessibility.points.map((x) => <li key={x}>{x}</li>)}</ul>
        </section>

        <div className="pair-grid" data-reveal-group>
          <section className="doc-card" data-reveal>
            <h2 className="h-small">{d.secrets.title}</h2>
            <p className="doc-text">{d.secrets.text}</p>
          </section>
          <section className="doc-card doc-card-sun" data-reveal>
            <h2 className="h-small">{d.limits.title}</h2>
            <p className="doc-text">{d.limits.text}</p>
          </section>
        </div>

        <section className="doc-card" data-reveal>
          <h2 className="h-small">{d.site.title}</h2>
          <p className="doc-text">{d.site.text}</p>
        </section>
      </main>
    </Shell>
  );
}
