import Link from "next/link";
import { pathFor, t, type Lang } from "@/content/i18n";
import { downloadUrl, LATEST, type Platform } from "@/content/releases";
import { softwareApplication } from "@/content/structuredData";
import { Clip } from "./Clip";
import { DownloadIcon, Duo, PlatformIcon } from "./Icons";
import { Shell } from "./Shell";
import { Shot } from "./Shot";

const SOURCE_URL = "https://github.com/kinga-org/Rohy";

const PLATFORMS: { id: Platform; tone: "soft" | "sun" }[] = [
  { id: "android", tone: "soft" },
  { id: "macos", tone: "sun" },
  { id: "windows", tone: "soft" },
  { id: "linux", tone: "sun" },
];

export function HomePage({ lang }: { lang: Lang }) {
  const d = t(lang).home;
  const version = LATEST.version;
  return (
    <Shell lang={lang} page="home">
      <main>
        <script
          type="application/ld+json"
          // Built from our own constants only, so no user text can reach this script.
          dangerouslySetInnerHTML={{ __html: JSON.stringify(softwareApplication(lang)).replace(/</g, "\\u003c") }}
        />
        <section className="hero">
          <div className="hero-text">
            <span className="chip chip-sun">{d.badge}</span>
            <h1>{d.title}</h1>
            <p className="hero-lead">{d.lead}</p>
            <div className="row">
              <a href="#download" className="pill pill-primary"><DownloadIcon />{d.downloadFree}</a>
              <Link href={pathFor(lang, "releases")} className="pill pill-tonal">{d.seeReleases}</Link>
            </div>
            <span className="small">{d.versionLine(version)} · <a href={SOURCE_URL}>{d.sourceCode}</a></span>
          </div>
          <div className="hero-art">
            <Duo label={d.illustration} />
            <span className="chip chip-ok"><span className="dot" />{d.sentChip}</span>
          </div>
        </section>

        <section className="trust-band" aria-label={d.trustLabel}>
          <ul className="trust">
            {d.trust.map((item, i) => (
              <li key={item.title}>
                <span className={`tile ${i % 2 === 0 ? "tile-soft" : "tile-sun"}`} aria-hidden="true">{item.mark}</span>
                <span className="stack" style={{ gap: 2 }}><strong>{item.title}</strong><span>{item.text}</span></span>
              </li>
            ))}
          </ul>
          <Link href={pathFor(lang, "privacy")} className="trust-link">{d.privacyLink}</Link>
        </section>

        <section id="features" className="features" aria-labelledby="features-title">
          <div className="features-intro">
            <div className="stack" style={{ gap: 12 }}>
              <h2 id="features-title" className="features-title">{d.featuresTitle}</h2>
              <p className="lead lead-lg">{d.featuresLead}</p>
            </div>
            <figure className="clip-card">
              <Clip label={d.clipLabel} />
              <figcaption>{d.clipCaption}</figcaption>
            </figure>
          </div>

          <div className="stack" style={{ gap: 16 }}>
            <div className="group-head"><h3>{d.toPhone.title}</h3><span className="badge badge-ok">{d.toPhone.badge}</span></div>
            <article className="wide-feature">
              <div className="stack" style={{ gap: 10 }}>
                <h4>{d.toPhone.heading}</h4>
                <p>{d.toPhone.text}</p>
              </div>
              <div className="shot-stage shot-stage-soft"><Shot id="macMenu" alt={d.toPhone.alt} /></div>
            </article>
          </div>

          <div className="stack" style={{ gap: 16 }}>
            <div className="group-head"><h3>{d.toComputer.title}</h3><span className="badge badge-soft">{d.toComputer.badge}</span></div>
            <div className="gesture-grid">
              {d.toComputer.items.map((item, i) => (
                <article key={item.title} className="gesture">
                  <div className={`shot-stage ${i % 2 === 0 ? "shot-stage-sun" : "shot-stage-soft"}`}><Shot id={item.shot} alt={item.alt} /></div>
                  <div className="stack" style={{ gap: 6 }}>
                    <h4>{item.title}</h4>
                    <p>{item.text}</p>
                  </div>
                </article>
              ))}
            </div>
          </div>

          <div className="upcoming">
            <h3>{d.upcomingTitle}</h3>
            <div className="upcoming-grid">
              {d.upcoming.map((item) => (
                <article key={item.title} className="upcoming-item">
                  {item.shot && <Shot id={item.shot} alt={item.alt} small />}
                  <div className="stack" style={{ gap: 6 }}>
                    <div className="group-head"><h4>{item.title}</h4><span className="badge badge-sun">{item.badge}</span></div>
                    <p>{item.text}</p>
                  </div>
                </article>
              ))}
            </div>
          </div>
        </section>

        <section className="section steps-band" aria-labelledby="steps-title">
          <div className="wrap stack" style={{ gap: 32 }}>
            <div className="steps-head">
              <h2 id="steps-title" className="section-title">{d.stepsTitle}</h2>
              <Link href={pathFor(lang, "guide")}>{d.guideLink}</Link>
            </div>
            <ol className="steps">
              {d.steps.map((step, i) => (
                <li key={step}><span className="step-num" aria-hidden="true">{i + 1}</span><span>{step}</span></li>
              ))}
            </ol>
          </div>
        </section>

        <section id="download" className="section downloads" aria-labelledby="download-title">
          <div className="wrap stack" style={{ gap: 32 }}>
            <div className="stack" style={{ gap: 8 }}>
              <h2 id="download-title" className="section-title">{d.downloadTitle}</h2>
              <p className="lead">{d.downloadLead(version)}</p>
            </div>
            <div className="grid-cards">
              {PLATFORMS.map(({ id, tone }) => {
                const p = d.platforms[id];
                const file = LATEST.files[id];
                return (
                  <article key={id} className="platform">
                    <span className={`tile tile-${tone}`}><PlatformIcon platform={id} /></span>
                    <div className="stack" style={{ gap: 4 }}>
                      <h3>{p.name}</h3>
                      <span className="needs">{p.needs}</span>
                    </div>
                    {file && <a href={downloadUrl(file)} className="pill pill-primary pill-small" download>{p.button}</a>}
                    <span className="note">{p.note}</span>
                  </article>
                );
              })}
            </div>
          </div>
        </section>

        <section className="section">
          <div className="wrap">
            <div className="review-cta">
              <div className="stack" style={{ gap: 8, maxWidth: 620 }}>
                <h2>{d.reviewTitle}</h2>
                <p>{d.reviewLead}</p>
              </div>
              <Link href={pathFor(lang, "reviews")} className="pill pill-sun">{d.reviewButton}</Link>
            </div>
          </div>
        </section>
      </main>
    </Shell>
  );
}
