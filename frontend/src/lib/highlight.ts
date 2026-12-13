import type { CaseResult } from "./types";

export interface Segment {
  text: string;
  /** Code point offset of the segment start in the document. */
  start: number;
  /** Ids of the fields whose quotes cover this segment. */
  fieldIds: string[];
}

interface Span {
  start: number;
  end: number;
  fieldId: string;
}

/**
 * Splits the document into segments at every quote boundary of the case. Offsets in the output files
 * count Unicode code points, so the text is split by code point, not by UTF-16 unit.
 */
export function segment(text: string, kase: CaseResult | undefined): Segment[] {
  const chars = Array.from(text);
  const spans: Span[] = [];
  if (kase) {
    for (const [fieldId, result] of Object.entries(kase.fields)) {
      if (result.status !== "extracted") continue;
      for (const p of result.provenance ?? []) {
        if (p.start >= 0 && p.end <= chars.length && p.start < p.end) spans.push({ start: p.start, end: p.end, fieldId });
      }
    }
  }
  const cuts = new Set<number>([0, chars.length]);
  spans.forEach((s) => {
    cuts.add(s.start);
    cuts.add(s.end);
  });
  const points = [...cuts].sort((a, b) => a - b);
  const out: Segment[] = [];
  for (let i = 0; i < points.length - 1; i++) {
    const start = points[i]!;
    const end = points[i + 1]!;
    const fieldIds = [...new Set(spans.filter((s) => s.start <= start && s.end >= end).map((s) => s.fieldId))];
    out.push({ text: chars.slice(start, end).join(""), start, fieldIds });
  }
  return out;
}
