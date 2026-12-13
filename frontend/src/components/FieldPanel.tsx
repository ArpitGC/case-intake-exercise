import { useEffect, useRef } from "react";
import type { CaseResult, Catalog, Decision, Json } from "../lib/types";
import { fieldsBySection, isRisky, reviewKey } from "../lib/fields";
import { FieldRow } from "./FieldRow";

interface Props {
  catalog: Catalog;
  kase: CaseResult;
  review: Record<string, Decision>;
  selectedFieldId?: string;
  editing: boolean;
  editError?: string;
  busy: boolean;
  riskyOnly: boolean;
  onSelect: (fieldId: string) => void;
  onDecide: (fieldId: string, action: "accepted" | "rejected" | "reset") => void;
  onEdit: (fieldId: string) => void;
  onSave: (fieldId: string, value: Json) => void;
  onCancelEdit: () => void;
}

/** Fields grouped by catalog section, in catalog order. */
export function FieldPanel(props: Props) {
  const { catalog, kase, review, selectedFieldId, riskyOnly } = props;
  const rows = useRef<Record<string, HTMLDivElement | null>>({});

  useEffect(() => {
    if (selectedFieldId) rows.current[selectedFieldId]?.scrollIntoView({ block: "nearest" });
  }, [selectedFieldId]);

  const sections = fieldsBySection(catalog)
    .map((s) => ({
      ...s,
      fields: s.fields.filter((f) => !riskyOnly || isRisky(kase.fields[f.id]) || f.id === selectedFieldId),
    }))
    .filter((s) => s.fields.length > 0);

  if (sections.length === 0) {
    return <p className="panel-empty">No risky fields in this case. Turn off the filter to see every field.</p>;
  }

  return (
    <div className="fieldpanel" role="listbox" aria-label="Extracted fields">
      {sections.map((s) => (
        <section key={s.id} className="section">
          <h3 className="section-title">{s.label}</h3>
          {s.fields.map((f) => (
            <FieldRow
              key={f.id}
              ref={(el) => void (rows.current[f.id] = el)}
              field={f}
              result={kase.fields[f.id]}
              decision={review[reviewKey(kase.case_index, f.id)]}
              selected={f.id === selectedFieldId}
              editing={props.editing && f.id === selectedFieldId}
              editError={f.id === selectedFieldId ? props.editError : undefined}
              busy={props.busy}
              onSelect={() => props.onSelect(f.id)}
              onAccept={() => props.onDecide(f.id, "accepted")}
              onReject={() => props.onDecide(f.id, "rejected")}
              onReset={() => props.onDecide(f.id, "reset")}
              onEdit={() => props.onEdit(f.id)}
              onSave={(v) => props.onSave(f.id, v)}
              onCancelEdit={props.onCancelEdit}
            />
          ))}
        </section>
      ))}
    </div>
  );
}
