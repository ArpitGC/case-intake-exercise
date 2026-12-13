import type { Catalog, CatalogField, Confidence, Decision, FieldResult, Json } from "./types";

/** How much a field needs the reviewer's attention. Lower sorts first. */
export type Risk = "conflict" | "low" | "medium" | "unknown" | "high";

export const RISK_ORDER: Risk[] = ["conflict", "low", "medium", "unknown", "high"];

export const RISK_LABEL: Record<Risk, string> = {
  conflict: "Conflict",
  low: "Low confidence",
  medium: "Medium confidence",
  unknown: "Not stated",
  high: "High confidence",
};

export function riskOf(result: FieldResult | undefined): Risk {
  if (!result || result.status === "unknown") return "unknown";
  if (result.status === "conflict") return "conflict";
  return (result.confidence ?? "high") satisfies Confidence;
}

/** Conflicts and anything below high confidence: the fields a reviewer must read. */
export function isRisky(result: FieldResult | undefined): boolean {
  const r = riskOf(result);
  return r === "conflict" || r === "low" || r === "medium";
}

export function fieldsBySection(catalog: Catalog): { id: string; label: string; fields: CatalogField[] }[] {
  return catalog.sections
    .map((s) => ({ ...s, fields: catalog.fields.filter((f) => f.section === s.id) }))
    .filter((s) => s.fields.length > 0);
}

/** Catalog order of fields as the reviewer walks them: section by section. */
export function reviewOrder(catalog: Catalog): CatalogField[] {
  return fieldsBySection(catalog).flatMap((s) => s.fields);
}

function optionLabel(field: CatalogField, code: Json): string {
  return field.options?.find((o) => o.code === code)?.label ?? String(code);
}

const DATE_FORMAT = new Intl.DateTimeFormat("en-GB", { day: "numeric", month: "short", year: "numeric", timeZone: "UTC" });

/** A value as the reviewer reads it, using the catalog's option labels. */
export function formatValue(field: CatalogField, value: Json | undefined): string {
  if (value === undefined || value === null) return "";
  switch (field.type) {
    case "coded":
      return optionLabel(field, value);
    case "coded_multi":
      return Array.isArray(value) ? value.map((v) => optionLabel(field, v)).join(", ") : String(value);
    case "string_list":
      return Array.isArray(value) ? (value.length === 0 ? "None" : value.join(", ")) : String(value);
    case "date": {
      const d = typeof value === "string" ? new Date(`${value}T00:00:00Z`) : null;
      return d && !Number.isNaN(d.getTime()) ? DATE_FORMAT.format(d) : String(value);
    }
    default:
      return String(value);
  }
}

/** The value the case will carry: the reviewer's edit if there is one, else the model's. */
export function effectiveValue(result: FieldResult | undefined, decision: Decision | undefined): Json | undefined {
  if (decision?.action === "edited") return decision.value;
  return result?.value;
}

export function reviewKey(caseIndex: number, fieldId: string): string {
  return `${caseIndex}/${fieldId}`;
}

/** Turns a flag such as "no_adverse_event" into "No adverse event". */
export function humanize(flag: string): string {
  const s = flag.replace(/_/g, " ").trim();
  return s.charAt(0).toUpperCase() + s.slice(1);
}
