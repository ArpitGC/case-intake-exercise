import { useState, type FormEvent } from "react";
import type { CatalogField, Json } from "../lib/types";

interface Props {
  field: CatalogField;
  initial: Json | undefined;
  error?: string;
  onSave: (value: Json) => void;
  onCancel: () => void;
}

/** The control for a field comes from its catalog type: options, date picker, multi-select, list, number or text. */
export function FieldEditor({ field, initial, error, onSave, onCancel }: Props) {
  const [draft, setDraft] = useState<Json>(initial ?? emptyFor(field));
  const inputId = `edit-${field.id}`;

  function submit(e: FormEvent) {
    e.preventDefault();
    onSave(toValue(field, draft));
  }

  return (
    <form className="editor" onSubmit={submit} onKeyDown={(e) => e.key === "Escape" && onCancel()}>
      <label htmlFor={inputId} className="sr-only">
        {field.label}
      </label>
      {renderControl(field, inputId, draft, setDraft)}
      {error && (
        <p className="editor-error" role="alert">
          {error}
        </p>
      )}
      <div className="editor-actions">
        <button type="submit" className="btn btn-primary">
          Save edit
        </button>
        <button type="button" className="btn btn-ghost" onClick={onCancel}>
          Cancel
        </button>
      </div>
    </form>
  );
}

function renderControl(field: CatalogField, id: string, draft: Json, setDraft: (v: Json) => void) {
  switch (field.type) {
    case "coded":
      return (
        <select id={id} autoFocus value={typeof draft === "string" ? draft : ""} onChange={(e) => setDraft(e.target.value)}>
          <option value="" disabled>
            Choose…
          </option>
          {field.options?.map((o) => (
            <option key={o.code} value={o.code}>
              {o.label}
            </option>
          ))}
        </select>
      );
    case "coded_multi": {
      const selected = Array.isArray(draft) ? (draft as string[]) : [];
      return (
        <fieldset id={id} className="multi" aria-label={field.label}>
          {field.options?.map((o) => {
            const on = selected.includes(o.code);
            return (
              <label key={o.code} className={`chip-toggle${on ? " on" : ""}`}>
                <input
                  type="checkbox"
                  checked={on}
                  onChange={() => setDraft(on ? selected.filter((c) => c !== o.code) : [...selected, o.code])}
                />
                {o.label}
              </label>
            );
          })}
        </fieldset>
      );
    }
    case "date":
      return <input id={id} type="date" autoFocus value={typeof draft === "string" ? draft : ""} onChange={(e) => setDraft(e.target.value)} />;
    case "integer":
    case "number":
      return (
        <input
          id={id}
          type="number"
          autoFocus
          step={field.type === "integer" ? 1 : "any"}
          min={field.validation?.min}
          max={field.validation?.max}
          value={draft === null || draft === undefined ? "" : String(draft)}
          onChange={(e) => setDraft(e.target.value)}
        />
      );
    case "string_list":
      return (
        <textarea
          id={id}
          autoFocus
          rows={3}
          placeholder="One item per line"
          value={Array.isArray(draft) ? draft.join("\n") : String(draft ?? "")}
          onChange={(e) => setDraft(e.target.value.split("\n"))}
        />
      );
    case "string":
      return (
        <input
          id={id}
          type="text"
          autoFocus
          pattern={field.validation?.pattern?.replace(/^\^|\$$/g, "")}
          value={typeof draft === "string" ? draft : ""}
          onChange={(e) => setDraft(e.target.value)}
        />
      );
  }
}

function emptyFor(field: CatalogField): Json {
  return field.type === "coded_multi" || field.type === "string_list" ? [] : "";
}

/** Converts the draft to the catalog type. The server validates it again and has the final say. */
export function toValue(field: CatalogField, draft: Json): Json {
  switch (field.type) {
    case "integer":
    case "number": {
      const n = typeof draft === "number" ? draft : Number(String(draft).trim());
      return String(draft).trim() === "" || Number.isNaN(n) ? String(draft) : n;
    }
    case "string_list":
      return Array.isArray(draft) ? draft.map((s) => String(s).trim()).filter((s) => s.length > 0) : [];
    case "string":
      return String(draft).trim();
    default:
      return draft;
  }
}
