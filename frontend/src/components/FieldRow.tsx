import { forwardRef } from "react";
import type { CatalogField, Decision, FieldResult, Json } from "../lib/types";
import { effectiveValue, formatValue, riskOf, RISK_LABEL } from "../lib/fields";
import { FieldEditor } from "./FieldEditor";

interface Props {
  field: CatalogField;
  result?: FieldResult;
  decision?: Decision;
  selected: boolean;
  editing: boolean;
  editError?: string;
  busy: boolean;
  onSelect: () => void;
  onAccept: () => void;
  onReject: () => void;
  onEdit: () => void;
  onReset: () => void;
  onSave: (value: Json) => void;
  onCancelEdit: () => void;
}

export const FieldRow = forwardRef<HTMLDivElement, Props>(function FieldRow(props, ref) {
  const { field, result, decision, selected, editing, editError, busy } = props;
  const risk = riskOf(result);
  const value = effectiveValue(result, decision);
  const shown = formatValue(field, value);

  return (
    <div
      ref={ref}
      role="option"
      aria-selected={selected}
      tabIndex={-1}
      className={`field risk-${risk}${selected ? " selected" : ""}${decision ? ` decided-${decision.action}` : ""}`}
      onClick={props.onSelect}
    >
      <div className="field-main">
        <span className={`risk-dot risk-${risk}`} title={RISK_LABEL[risk]} aria-hidden="true" />
        <span className="field-label">{field.label}</span>
        <span className="field-value">
          {result?.status === "extracted" || decision?.action === "edited" ? (
            <span className={decision?.action === "edited" ? "value edited" : decision?.action === "rejected" ? "value rejected" : "value"}>
              {shown || "—"}
            </span>
          ) : result?.status === "conflict" ? (
            <span className="value-missing conflict">Conflicting values</span>
          ) : (
            <span className="value-missing">Not stated</span>
          )}
        </span>
        <span className="field-tags">
          {decision && <span className={`decision-tag ${decision.action}`}>{DECISION_LABEL[decision.action]}</span>}
          <span className={`pill risk-${risk}`}>{PILL_LABEL[risk]}</span>
        </span>
      </div>

      {selected && (
        <div className="field-detail" onClick={(e) => e.stopPropagation()}>
          {result?.note && <p className={`field-note${result.status === "conflict" ? " conflict" : ""}`}>{result.note}</p>}
          {decision?.action === "edited" && result?.status === "extracted" && (
            <p className="field-note">Model value: {formatValue(field, result.value)}</p>
          )}
          {(result?.provenance?.length ?? 0) > 0 && (
            <ul className="quotes" aria-label="Quotes">
              {result!.provenance!.map((p) => (
                <li key={`${p.start}-${p.end}`}>
                  <q>{p.quote}</q>
                  <span className="muted">
                    {" "}
                    chars {p.start}–{p.end}
                    {p.page !== undefined ? ` · page ${p.page}` : ""}
                  </span>
                </li>
              ))}
            </ul>
          )}
          {result?.status === "extracted" && (result.provenance?.length ?? 0) === 0 && (
            <p className="field-note">No quote.</p>
          )}
          {field.guidance && <p className="guidance">{field.guidance}</p>}

          {editing ? (
            <FieldEditor field={field} initial={value} error={editError} onSave={props.onSave} onCancel={props.onCancelEdit} />
          ) : (
            <div className="actions">
              <button type="button" className="btn btn-accept" disabled={busy || result?.status !== "extracted"} onClick={props.onAccept}>
                Accept <kbd>A</kbd>
              </button>
              <button type="button" className="btn btn-reject" disabled={busy} onClick={props.onReject}>
                Reject <kbd>R</kbd>
              </button>
              <button type="button" className="btn" disabled={busy} onClick={props.onEdit}>
                Edit <kbd>E</kbd>
              </button>
              {decision && (
                <button type="button" className="btn btn-ghost" disabled={busy} onClick={props.onReset}>
                  Undo <kbd>U</kbd>
                </button>
              )}
            </div>
          )}
        </div>
      )}
    </div>
  );
});

const PILL_LABEL = { conflict: "Conflict", low: "Low", medium: "Medium", unknown: "Unknown", high: "High" } as const;
const DECISION_LABEL = { accepted: "Accepted", rejected: "Rejected", edited: "Edited" } as const;
