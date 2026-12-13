import type { Catalog, Decision, DocumentDetail, DocumentSummary, DuplicateGroup, Json, ReviewAction } from "./types";

export class ApiError extends Error {
  constructor(
    message: string,
    readonly status: number,
  ) {
    super(message);
  }
}

async function request<T>(path: string, init?: RequestInit): Promise<T> {
  const res = await fetch(`/api${path}`, {
    ...init,
    headers: { "Content-Type": "application/json", ...(init?.headers ?? {}) },
  });
  if (res.status === 204) return undefined as T;
  const body = await res.text();
  if (!res.ok) {
    let detail = body;
    try {
      detail = (JSON.parse(body) as { detail?: string }).detail ?? body;
    } catch {
      // body was not JSON; show it as is
    }
    throw new ApiError(detail || `${res.status} ${res.statusText}`, res.status);
  }
  return JSON.parse(body) as T;
}

export const api = {
  catalog: () => request<Catalog>("/catalog"),
  documents: () => request<DocumentSummary[]>("/documents"),
  document: (id: string) => request<DocumentDetail>(`/documents/${encodeURIComponent(id)}`),
  duplicates: () => request<{ groups: DuplicateGroup[] }>("/duplicates"),
  decide: (id: string, caseIndex: number, fieldId: string, action: ReviewAction | "reset", value?: Json) =>
    request<Decision | undefined>(
      `/documents/${encodeURIComponent(id)}/cases/${caseIndex}/fields/${encodeURIComponent(fieldId)}`,
      { method: "PATCH", body: JSON.stringify({ action, value }) },
    ),
};
