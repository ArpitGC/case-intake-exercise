import { useEffect, useState } from "react";
import type { Catalog, DocumentDetail, DuplicateGroup } from "../lib/types";
import { fieldsBySection, formatValue } from "../lib/fields";
import { api } from "../lib/api";
import { EmptyState, ErrorState, Loading } from "./States";

interface Props {
  catalog: Catalog;
  groups: DuplicateGroup[];
  onOpen: (id: string) => void;
}

/** Two documents that describe the same case, side by side, with the fields that match and differ. */
export function DuplicatesView({ catalog, groups, onOpen }: Props) {
  if (groups.length === 0) {
    return (
      <EmptyState icon="≠" title="No duplicates found">
        <p>No two documents were found to describe the same patient, drug and reaction.</p>
      </EmptyState>
    );
  }
  return (
    <div className="dupes">
      <header className="review-head">
        <div className="review-title">
          <span className="eyebrow">Duplicates</span>
          <h1>Documents that describe the same case</h1>
        </div>
      </header>
      {groups.map((g) => (
        <DuplicateGroupView key={g.document_ids.join("+")} catalog={catalog} group={g} onOpen={onOpen} />
      ))}
    </div>
  );
}

function DuplicateGroupView({ catalog, group, onOpen }: { catalog: Catalog; group: DuplicateGroup; onOpen: (id: string) => void }) {
  const [docs, setDocs] = useState<DocumentDetail[]>();
  const [error, setError] = useState<string>();

  useEffect(() => {
    Promise.all(group.document_ids.map((id) => api.document(id)))
      .then(setDocs)
      .catch((e: unknown) => setError(String(e)));
  }, [group]);

  if (error) return <ErrorState title="Could not load the documents" detail={error} />;
  if (!docs) return <Loading label="Loading documents" />;

  const firstCase = (d: DocumentDetail) => d.extraction?.cases[0];
  let matches = 0;
  let differs = 0;

  const rows = fieldsBySection(catalog).map((s) => ({
    ...s,
    fields: s.fields.map((f) => {
      const shown = docs.map((d) => {
        const r = firstCase(d)?.fields[f.id];
        return r?.status === "extracted" ? formatValue(f, r.value) : r?.status === "conflict" ? "Conflict" : "";
      });
      const known = shown.filter((v) => v !== "");
      const state = known.length < 2 ? "partial" : new Set(known.map((v) => v.toLowerCase())).size === 1 ? "match" : "differ";
      if (state === "match") matches++;
      if (state === "differ") differs++;
      return { field: f, shown, state };
    }),
  }));

  return (
    <section className="dupe-group">
      <div className="dupe-meta">
        <span className="pill risk-high">{matches} match</span>
        <span className="pill risk-conflict">{differs} differ</span>
        {group.confidence && <span className="muted">Confidence: {group.confidence}</span>}
        {group.reason && <p className="dupe-reason">{group.reason}</p>}
      </div>
      <table className="compare">
        <thead>
          <tr>
            <th scope="col">Field</th>
            {docs.map((d) => (
              <th key={d.id} scope="col">
                <button type="button" className="link" onClick={() => onOpen(d.id)}>
                  {d.id}
                </button>
                <span className="muted compare-title">{d.title}</span>
              </th>
            ))}
          </tr>
        </thead>
        {rows.map((s) => (
          <tbody key={s.id}>
            <tr className="compare-section">
              <th colSpan={docs.length + 1}>{s.label}</th>
            </tr>
            {s.fields.map(({ field, shown, state }) => (
              <tr key={field.id} className={`cmp-${state}`}>
                <th scope="row">
                  <span className={`cmp-mark cmp-${state}`} aria-label={state} />
                  {field.label}
                </th>
                {shown.map((v, i) => (
                  <td key={docs[i]!.id}>{v || <span className="value-missing">Not stated</span>}</td>
                ))}
              </tr>
            ))}
          </tbody>
        ))}
      </table>
    </section>
  );
}
