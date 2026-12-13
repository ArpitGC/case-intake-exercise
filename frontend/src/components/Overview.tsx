import type { DocumentSummary, DuplicateGroup } from "../lib/types";
import { humanize } from "../lib/fields";

interface Props {
  documents: DocumentSummary[];
  duplicates: DuplicateGroup[];
  onOpen: (id: string) => void;
  onShowDuplicates: () => void;
}

/** Home page: where the work stands across all documents, and a way into each. */
export function Overview({ documents, duplicates, onOpen, onShowDuplicates }: Props) {
  const cases = documents.reduce((n, d) => n + d.caseCount, 0);
  const reviewed = documents.reduce((n, d) => n + d.progress.reviewed, 0);
  const total = documents.reduce((n, d) => n + d.progress.total, 0);
  const flagged = documents.filter((d) => d.flags.length > 0).length;
  const done = documents.filter((d) => d.progress.total > 0 && d.progress.reviewed === d.progress.total).length;
  const pct = total ? Math.round((reviewed / total) * 100) : 0;

  return (
    <div className="overview">
      <header className="overview-head">
        <div>
          <div className="eyebrow">Overview</div>
          <h1 className="overview-title">Case intake queue</h1>
        </div>
        <div className="overview-progress" aria-label={`${reviewed} of ${total} fields reviewed`}>
          <span className="overview-pct">{pct}%</span>
          <span className="muted">
            {reviewed} / {total} fields reviewed
          </span>
          <span className="progress wide">
            <span className="progress-bar" style={{ width: `${pct}%` }} />
          </span>
        </div>
      </header>

      <section className="stats" aria-label="Summary">
        <Stat label="Documents" value={documents.length} />
        <Stat label="Cases" value={cases} />
        <Stat label="Fully reviewed" value={`${done} / ${documents.filter((d) => d.progress.total > 0).length}`} />
        <Stat label="Flagged" value={flagged} />
        <button type="button" className="stat stat-link" onClick={onShowDuplicates}>
          <span className="stat-value">{duplicates.length}</span>
          <span className="stat-label">Duplicate groups →</span>
        </button>
      </section>

      <table className="overview-table">
        <thead>
          <tr>
            <th scope="col">Document</th>
            <th scope="col">Title</th>
            <th scope="col">Cases</th>
            <th scope="col">Flags</th>
            <th scope="col">Review</th>
          </tr>
        </thead>
        <tbody>
          {documents.map((d) => {
            const p = d.progress.total ? Math.round((d.progress.reviewed / d.progress.total) * 100) : 0;
            return (
              <tr key={d.id} onClick={() => onOpen(d.id)}>
                <td>
                  <button type="button" className="linklike docid" onClick={() => onOpen(d.id)}>
                    {d.id}
                  </button>
                </td>
                <td className="overview-doctitle">{d.title}</td>
                <td>
                  <span className={`casecount${d.caseCount === 0 ? " zero" : ""}`}>
                    {d.caseCount === 0 ? "No case" : d.caseCount}
                  </span>
                </td>
                <td>
                  {d.flags.map((f) => (
                    <span key={f} className="flag-chip">
                      {humanize(f)}
                    </span>
                  ))}
                </td>
                <td className="overview-review">
                  {d.progress.total > 0 ? (
                    <>
                      <span className="progress wide">
                        <span className="progress-bar" style={{ width: `${p}%` }} />
                      </span>
                      <span className="muted">{p}%</span>
                    </>
                  ) : (
                    <span className="muted">—</span>
                  )}
                </td>
              </tr>
            );
          })}
        </tbody>
      </table>
    </div>
  );
}

function Stat({ label, value }: { label: string; value: number | string }) {
  return (
    <div className="stat">
      <span className="stat-value">{value}</span>
      <span className="stat-label">{label}</span>
    </div>
  );
}
