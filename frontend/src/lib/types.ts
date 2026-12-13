/** Shapes of the REST API. Field ids are data here: nothing in the UI names one. */

export type FieldType = "string" | "integer" | "number" | "date" | "coded" | "coded_multi" | "string_list";
export type Status = "extracted" | "unknown" | "conflict";
export type Confidence = "high" | "medium" | "low";
export type Json = string | number | boolean | null | Json[] | { [key: string]: Json };

export interface CatalogOption {
  code: string;
  label: string;
}

export interface CatalogField {
  id: string;
  label: string;
  section: string;
  type: FieldType;
  options?: CatalogOption[];
  validation?: { pattern?: string; min?: number; max?: number };
  guidance?: string;
}

export interface Catalog {
  catalog_version: string;
  statuses: Record<Status, string>;
  confidence_levels: Confidence[];
  sections: { id: string; label: string }[];
  fields: CatalogField[];
}

export interface Provenance {
  quote: string;
  start: number;
  end: number;
  page?: number;
}

export interface FieldResult {
  status: Status;
  value?: Json;
  confidence?: Confidence;
  provenance?: Provenance[];
  note?: string;
}

export interface CaseResult {
  case_index: number;
  label?: string;
  fields: Record<string, FieldResult>;
}

export interface Extraction {
  document_id: string;
  catalog_version: string;
  model?: string;
  flags: string[];
  cases: CaseResult[];
}

export type ReviewAction = "accepted" | "rejected" | "edited";

export interface Decision {
  action: ReviewAction;
  value?: Json;
  updatedAt: string;
}

export interface Progress {
  reviewed: number;
  total: number;
}

export interface DocumentSummary {
  id: string;
  title: string;
  caseCount: number;
  flags: string[];
  hasText: boolean;
  model?: string;
  progress: Progress;
}

export interface DocumentDetail {
  id: string;
  title: string;
  text?: string;
  hasText: boolean;
  extraction?: Extraction;
  review: Record<string, Decision>;
  progress: Progress;
}

export interface DuplicateGroup {
  document_ids: string[];
  confidence?: Confidence;
  reason?: string;
}
