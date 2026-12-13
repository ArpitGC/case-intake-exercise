import type { DocumentSummary } from "../lib/types";
import { humanize } from "../lib/fields";

interface Props {
  documents: DocumentSummary[];
  selectedId?: string;
  view: "home" | "document" | "duplicates";
  onSelect: (id: string) => void;
  onShowHome: () => void;
  onShowDuplicates: () => void;
  duplicateCount: number;
}

export function DocumentList({ documents, selectedId, view, onSelect, onShowDuplicates, onShowHome, duplicateCount }: Props) {
  return (
    <nav className="doclist" aria-label="Documents">
      <button
        type="button"
        className={`docitem home-link${view === "home" ? " active" : ""}`}
        aria-current={view === "home" ? "page" : undefined}
        onClick={onShowHome}
      >
        <span className="docitem-top">
          <span className="docid">Overview</span>
        </span>
        <span className="doctitle">All documents and review progress</span>
      </button>
      <div className="doclist-head">
        <span className="eyebrow">Inbox</span>
        <span className="muted">{documents.length} documents</span>
      </div>
      <ul>
        {documents.map((d) => {
          const pct = d.progress.total ? Math.round((d.progress.reviewed / d.progress.total) * 100) : 0;
          const active = view === "document" && d.id === selectedId;
          return (
            <li key={d.id}>
              <button
                type="button"
                className={`docitem${active ? " active" : ""}`}
                aria-current={active ? "page" : undefined}
                onClick={() => onSelect(d.id)}
              >
                <span className="docitem-top">
                  <span className="docid">{d.id}</span>
                  <span className={`casecount${d.caseCount === 0 ? " zero" : ""}`}>
                    {d.caseCount === 0 ? "No case" : `${d.caseCount} case${d.caseCount > 1 ? "s" : ""}`}
                  </span>
                </span>
                <span className="doctitle">{d.title}</span>
                {d.flags.length > 0 && (
                  <span className="docflags">
                    {d.flags.map((f) => (
                      <span key={f} className="flag-chip">
                        {humanize(f)}
                      </span>
                    ))}
                  </span>
                )}
                {d.progress.total > 0 && (
                  <span className="progress" title={`${d.progress.reviewed} of ${d.progress.total} fields reviewed`}>
                    <span className="progress-bar" style={{ width: `${pct}%` }} />
                  </span>
                )}
              </button>
            </li>
          );
        })}
      </ul>
      <button
        type="button"
        className={`docitem dupes-link${view === "duplicates" ? " active" : ""}`}
        onClick={onShowDuplicates}
      >
        <span className="docitem-top">
          <span className="docid">Duplicates</span>
          <span className="casecount">{duplicateCount}</span>
        </span>
        <span className="doctitle">Documents describing the same case</span>
      </button>
    </nav>
  );
}
