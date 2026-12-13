import { useCallback, useEffect, useMemo, useState } from "react";
import type { Catalog, DocumentDetail, Json } from "../lib/types";
import { humanize, isRisky, reviewOrder, riskOf, RISK_LABEL, RISK_ORDER, type Risk } from "../lib/fields";
import { api, ApiError } from "../lib/api";
import { DocumentPane } from "./DocumentPane";
import { FieldPanel } from "./FieldPanel";
import { EmptyState } from "./States";

interface Props {
  catalog: Catalog;
  detail: DocumentDetail;
  onChanged: () => Promise<void>;
}

/** One document: its text beside its fields, one case at a time. */
export function ReviewScreen({ catalog, detail, onChanged }: Props) {
  const cases = detail.extraction?.cases ?? [];
  const [caseIndex, setCaseIndex] = useState(0);
  const [selected, setSelected] = useState<string | undefined>();
  const [editing, setEditing] = useState(false);
  const [editError, setEditError] = useState<string>();
  const [busy, setBusy] = useState(false);
  const [riskyOnly, setRiskyOnly] = useState(false);
  const [actionError, setActionError] = useState<string>();
  const [showHelp, setShowHelp] = useState(false);

  const kase = cases[caseIndex];
  const order = useMemo(() => reviewOrder(catalog), [catalog]);
  const labels = useMemo(() => Object.fromEntries(catalog.fields.map((f) => [f.id, f.label])), [catalog]);
  const visibleOrder = useMemo(
    () => order.filter((f) => !riskyOnly || isRisky(kase?.fields[f.id]) || f.id === selected),
    [order, riskyOnly, kase, selected],
  );

  useEffect(() => {
    setCaseIndex(0);
    setSelected(undefined);
    setEditing(false);
    setActionError(undefined);
  }, [detail.id]);

  const counts = useMemo(() => {
    const c: Record<Risk, number> = { conflict: 0, low: 0, medium: 0, unknown: 0, high: 0 };
    if (kase) order.forEach((f) => c[riskOf(kase.fields[f.id])]++);
    return c;
  }, [kase, order]);

  const decide = useCallback(
    async (fieldId: string, action: "accepted" | "rejected" | "edited" | "reset", value?: Json) => {
      if (!kase) return;
      setBusy(true);
      setActionError(undefined);
      try {
        await api.decide(detail.id, kase.case_index, fieldId, action, value);
        await onChanged();
        setEditing(false);
        setEditError(undefined);
        return true;
      } catch (e) {
        const message = e instanceof ApiError ? e.message : String(e);
        if (action === "edited") setEditError(message);
        else setActionError(message);
        return false;
      } finally {
        setBusy(false);
      }
    },
    [detail.id, kase, onChanged],
  );

  const move = useCallback(
    (step: number) => {
      if (visibleOrder.length === 0) return;
      const i = selected ? visibleOrder.findIndex((f) => f.id === selected) : -1;
      const next = i < 0 ? (step > 0 ? 0 : visibleOrder.length - 1) : Math.min(visibleOrder.length - 1, Math.max(0, i + step));
      setSelected(visibleOrder[next]!.id);
      setEditing(false);
    },
    [visibleOrder, selected],
  );

  useEffect(() => {
    function onKey(e: KeyboardEvent) {
      const target = e.target as HTMLElement;
      if (target.closest("input, textarea, select") || e.metaKey || e.ctrlKey || e.altKey) return;
      const key = e.key.toLowerCase();
      if (key === "j" || key === "arrowdown") {
        e.preventDefault();
        move(1);
      } else if (key === "k" || key === "arrowup") {
        e.preventDefault();
        move(-1);
      } else if (key === "?") {
        setShowHelp((s) => !s);
      } else if (key === "escape") {
        setEditing(false);
        setShowHelp(false);
      } else if (selected && kase && !busy) {
        if (key === "a" && kase.fields[selected]?.status === "extracted") void decide(selected, "accepted").then((ok) => ok && move(1));
        else if (key === "r") void decide(selected, "rejected").then((ok) => ok && move(1));
        else if (key === "u") void decide(selected, "reset");
        else if (key === "e") {
          e.preventDefault();
          setEditing(true);
        }
      }
    }
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, [move, decide, selected, kase, busy]);

  const flags = detail.extraction?.flags ?? [];
  const pct = detail.progress.total ? Math.round((detail.progress.reviewed / detail.progress.total) * 100) : 0;

  return (
    <div className="review">
      <header className="review-head">
        <div className="review-title">
          <span className="eyebrow">
            {detail.id}
            {detail.extraction?.model && <span className="muted"> · {detail.extraction.model}</span>}
          </span>
          <h1>{detail.title}</h1>
          {flags.length > 0 && (
            <div className="flags">
              {flags.map((f) => (
                <span key={f} className="flag-chip">
                  {humanize(f)}
                </span>
              ))}
            </div>
          )}
        </div>
        {detail.progress.total > 0 && (
          <div className="review-progress" aria-label="Review progress">
            <span className="big">{pct}%</span>
            <span className="muted">
              {detail.progress.reviewed} / {detail.progress.total} fields reviewed
            </span>
            <span className="progress wide">
              <span className="progress-bar" style={{ width: `${pct}%` }} />
            </span>
          </div>
        )}
      </header>

      {!detail.hasText ? (
        <EmptyState icon="⧉" title="No text layer">
          <p>This document is an image-only file. The pipeline flagged it as an unsupported format and extracted no cases.</p>
        </EmptyState>
      ) : !detail.extraction ? (
        <EmptyState icon="…" title="Not processed yet">
          <p>There is no extraction output for this document. Run the pipeline to produce one.</p>
        </EmptyState>
      ) : (
        <>
          <div className="toolbar">
            {cases.length > 1 && (
              <div className="tabs" role="tablist" aria-label="Cases">
                {cases.map((c, i) => (
                  <button
                    key={c.case_index}
                    type="button"
                    role="tab"
                    aria-selected={i === caseIndex}
                    className={`tab${i === caseIndex ? " active" : ""}`}
                    onClick={() => {
                      setCaseIndex(i);
                      setSelected(undefined);
                      setEditing(false);
                    }}
                  >
                    {c.label ?? `Case ${i + 1}`}
                  </button>
                ))}
              </div>
            )}
            {kase && (
              <div className="risk-summary" aria-label="Fields by risk">
                {RISK_ORDER.map((r) => (
                  <span key={r} className={`count risk-${r}${counts[r] === 0 ? " none" : ""}`} title={RISK_LABEL[r]}>
                    <span className={`risk-dot risk-${r}`} aria-hidden="true" />
                    {counts[r]} {RISK_LABEL[r].toLowerCase()}
                  </span>
                ))}
                <label className="switch">
                  <input type="checkbox" checked={riskyOnly} onChange={(e) => setRiskyOnly(e.target.checked)} />
                  <span>Risky only</span>
                </label>
                <button type="button" className="btn btn-ghost btn-small" onClick={() => setShowHelp((s) => !s)} aria-expanded={showHelp}>
                  Shortcuts <kbd>?</kbd>
                </button>
              </div>
            )}
          </div>

          {showHelp && (
            <div className="help" role="note">
              <span><kbd>J</kbd>/<kbd>↓</kbd> next field</span>
              <span><kbd>K</kbd>/<kbd>↑</kbd> previous</span>
              <span><kbd>A</kbd> accept</span>
              <span><kbd>R</kbd> reject</span>
              <span><kbd>E</kbd> edit</span>
              <span><kbd>U</kbd> undo</span>
              <span>Click a highlighted quote to select its field</span>
            </div>
          )}
          {actionError && (
            <p className="banner-error" role="alert">
              {actionError}
            </p>
          )}

          <div className="split">
            <DocumentPane text={detail.text ?? ""} kase={kase} selectedFieldId={selected} labels={labels} onSelectField={(id) => {
              setSelected(id);
              setEditing(false);
            }} />
            <div className="fields-col">
              {kase ? (
                <FieldPanel
                  catalog={catalog}
                  kase={kase}
                  review={detail.review}
                  selectedFieldId={selected}
                  editing={editing}
                  editError={editError}
                  busy={busy}
                  riskyOnly={riskyOnly}
                  onSelect={(id) => {
                    setSelected(id === selected ? selected : id);
                    if (id !== selected) setEditing(false);
                  }}
                  onDecide={(id, action) => void decide(id, action)}
                  onEdit={(id) => {
                    setSelected(id);
                    setEditError(undefined);
                    setEditing(true);
                  }}
                  onSave={(id, v) => void decide(id, "edited", v)}
                  onCancelEdit={() => {
                    setEditing(false);
                    setEditError(undefined);
                  }}
                />
              ) : (
                <EmptyState icon="∅" title="No reportable case">
                  <p>
                    The document does not contain all four minimum elements of a case: an identifiable patient, a reporter, a
                    suspect drug and an adverse event. Nothing needs review.
                  </p>
                  {flags.length > 0 && (
                    <p className="muted">Pipeline flags: {flags.map(humanize).join(", ")}</p>
                  )}
                </EmptyState>
              )}
            </div>
          </div>
        </>
      )}
    </div>
  );
}

