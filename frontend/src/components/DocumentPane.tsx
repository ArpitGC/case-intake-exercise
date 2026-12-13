import { useEffect, useMemo, useRef } from "react";
import type { CaseResult } from "../lib/types";
import { segment } from "../lib/highlight";

interface Props {
  text: string;
  kase?: CaseResult;
  selectedFieldId?: string;
  /** Label of each field id, for the tooltip of a quote. */
  labels: Record<string, string>;
  onSelectField: (fieldId: string) => void;
}

/** The document text with every quote of the current case marked; the selected field's quotes stand out. */
export function DocumentPane({ text, kase, selectedFieldId, labels, onSelectField }: Props) {
  const segments = useMemo(() => segment(text, kase), [text, kase]);
  const firstSelected = useRef<HTMLElement | null>(null);

  useEffect(() => {
    firstSelected.current?.scrollIntoView({ block: "center", behavior: "smooth" });
  }, [selectedFieldId, kase]);

  let seenSelected = false;
  firstSelected.current = null;
  return (
    <div className="docpane" aria-label="Document text">
      <pre className="doctext">
        {segments.map((s) => {
          if (s.fieldIds.length === 0) return <span key={s.start}>{s.text}</span>;
          const selected = selectedFieldId !== undefined && s.fieldIds.includes(selectedFieldId);
          const isFirst = selected && !seenSelected;
          if (selected) seenSelected = true;
          const target = selected ? selectedFieldId! : s.fieldIds[0]!;
          return (
            <mark
              key={s.start}
              ref={isFirst ? (el) => void (firstSelected.current = el) : undefined}
              className={selected ? "quote selected" : "quote"}
              title={s.fieldIds.map((id) => labels[id] ?? id).join(" · ")}
              data-testid={selected ? "selected-quote" : undefined}
              onClick={() => onSelectField(target)}
            >
              {s.text}
            </mark>
          );
        })}
      </pre>
    </div>
  );
}
