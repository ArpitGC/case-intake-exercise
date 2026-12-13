import type { Catalog, DocumentDetail } from "../src/lib/types";

/** A synthetic catalog: the UI must render whatever the catalog says, so tests do not use the real field ids. */
export const catalog: Catalog = {
  catalog_version: "test",
  statuses: { extracted: "", unknown: "", conflict: "" },
  confidence_levels: ["high", "medium", "low"],
  sections: [
    { id: "who", label: "Who" },
    { id: "what", label: "What" },
  ],
  fields: [
    { id: "alpha", label: "Alpha name", section: "who", type: "string" },
    { id: "beta", label: "Beta kind", section: "who", type: "coded", options: [{ code: "x", label: "Ex" }, { code: "y", label: "Why" }] },
    { id: "gamma", label: "Gamma when", section: "what", type: "date" },
    { id: "delta", label: "Delta tags", section: "what", type: "coded_multi", options: [{ code: "p", label: "Pea" }, { code: "q", label: "Queue" }] },
    { id: "epsilon", label: "Epsilon count", section: "what", type: "integer", validation: { min: 0, max: 9 } },
    { id: "zeta", label: "Zeta items", section: "what", type: "string_list" },
  ],
};

export const text = "Name: Ada. Kind is ex. Seen on 1 March 2026.";

export const detail: DocumentDetail = {
  id: "T01",
  title: "Test document",
  text,
  hasText: true,
  progress: { reviewed: 0, total: 6 },
  review: {},
  extraction: {
    document_id: "T01",
    catalog_version: "test",
    model: "fake/model",
    flags: [],
    cases: [
      {
        case_index: 0,
        label: "Ada",
        fields: {
          alpha: { status: "extracted", value: "Ada", confidence: "high", provenance: [{ quote: "Name: Ada", start: 0, end: 9 }] },
          beta: { status: "extracted", value: "x", confidence: "low", provenance: [{ quote: "Kind is ex", start: 11, end: 21 }] },
          gamma: { status: "conflict", note: "1 March or 3 January" },
          delta: { status: "unknown" },
          epsilon: { status: "extracted", value: 3, confidence: "medium", provenance: [{ quote: "Seen on 1 March 2026", start: 23, end: 43 }] },
        },
      },
    ],
  },
};
