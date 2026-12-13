import { describe, expect, it, vi, beforeEach } from "vitest";
import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { ReviewScreen } from "../src/components/ReviewScreen";
import { App } from "../src/App";
import { catalog, detail } from "./fixtures";

function mockFetch(routes: Record<string, unknown>) {
  const calls: { url: string; init?: RequestInit }[] = [];
  vi.stubGlobal(
    "fetch",
    vi.fn(async (url: string, init?: RequestInit) => {
      calls.push({ url, init });
      const key = Object.keys(routes).find((k) => url.endsWith(k));
      if (!key) return new Response(JSON.stringify({ detail: "nope" }), { status: 404 });
      const body = routes[key];
      return body === undefined ? new Response(null, { status: 204 }) : new Response(JSON.stringify(body), { status: 200 });
    }),
  );
  return calls;
}

beforeEach(() => {
  vi.unstubAllGlobals();
  window.location.hash = "";
});

describe("ReviewScreen", () => {
  it("renders labels and sections from the catalog, with status visible at a glance", () => {
    render(<ReviewScreen catalog={catalog} detail={detail} onChanged={async () => {}} />);
    expect(screen.getByRole("heading", { name: "Who" })).toBeInTheDocument();
    expect(screen.getByRole("heading", { name: "What" })).toBeInTheDocument();
    for (const f of catalog.fields) expect(screen.getByText(f.label)).toBeInTheDocument();
    expect(screen.getByText("Conflicting values")).toBeInTheDocument();
    expect(screen.getAllByText("Not stated").length).toBeGreaterThan(0);
    expect(screen.getByText("Ex")).toBeInTheDocument();
  });

  it("highlights the quote of the selected field", async () => {
    render(<ReviewScreen catalog={catalog} detail={detail} onChanged={async () => {}} />);
    await userEvent.click(screen.getByText("Beta kind"));
    expect(screen.getByTestId("selected-quote")).toHaveTextContent("Kind is ex");
  });

  it("selects a field when its quote is clicked, and walks fields with the keyboard", async () => {
    render(<ReviewScreen catalog={catalog} detail={detail} onChanged={async () => {}} />);
    await userEvent.click(screen.getByText("Name: Ada"));
    expect(screen.getByRole("option", { selected: true })).toHaveTextContent("Alpha name");
    await userEvent.keyboard("j");
    expect(screen.getByRole("option", { selected: true })).toHaveTextContent("Beta kind");
    await userEvent.keyboard("k");
    expect(screen.getByRole("option", { selected: true })).toHaveTextContent("Alpha name");
  });

  it("filters to risky fields", async () => {
    render(<ReviewScreen catalog={catalog} detail={detail} onChanged={async () => {}} />);
    await userEvent.click(screen.getByLabelText("Risky only"));
    expect(screen.queryByText("Alpha name")).not.toBeInTheDocument();
    expect(screen.getByText("Beta kind")).toBeInTheDocument();
    expect(screen.getByText("Gamma when")).toBeInTheDocument();
  });

  it("offers the control the catalog type calls for", async () => {
    render(<ReviewScreen catalog={catalog} detail={detail} onChanged={async () => {}} />);
    await userEvent.click(screen.getByText("Beta kind"));
    await userEvent.click(screen.getByRole("button", { name: /Edit/ }));
    const select = screen.getByRole("combobox");
    expect(within(select).getByRole("option", { name: "Why" })).toBeInTheDocument();

    await userEvent.click(screen.getByRole("button", { name: "Cancel" }));
    await userEvent.click(screen.getByText("Gamma when"));
    await userEvent.keyboard("e");
    expect(document.querySelector('input[type="date"]')).not.toBeNull();

    await userEvent.click(screen.getByText("Delta tags"));
    await userEvent.keyboard("e");
    expect(screen.getByRole("checkbox", { name: "Pea" })).toBeInTheDocument();
  });

  it("sends a review decision to the API", async () => {
    const calls = mockFetch({ "/fields/alpha": { action: "accepted", updatedAt: "now" } });
    const onChanged = vi.fn(async () => {});
    render(<ReviewScreen catalog={catalog} detail={detail} onChanged={onChanged} />);
    await userEvent.click(screen.getByText("Alpha name"));
    await userEvent.keyboard("a");
    expect(calls[0]?.url).toBe("/api/documents/T01/cases/0/fields/alpha");
    expect(JSON.parse(String(calls[0]?.init?.body))).toEqual({ action: "accepted" });
    expect(onChanged).toHaveBeenCalled();
  });

  it("presents a document with no case as intentional", () => {
    const empty = { ...detail, extraction: { ...detail.extraction!, cases: [], flags: ["no_adverse_event"] } };
    render(<ReviewScreen catalog={catalog} detail={empty} onChanged={async () => {}} />);
    expect(screen.getByText("No reportable case")).toBeInTheDocument();
    expect(screen.getAllByText("No adverse event").length).toBeGreaterThan(0);
  });
});

describe("App", () => {
  it("shows an error state with retry when the API is down", async () => {
    vi.stubGlobal("fetch", vi.fn(async () => { throw new TypeError("Failed to fetch"); }));
    render(<App />);
    expect(await screen.findByText("Cannot reach the API")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Try again" })).toBeInTheDocument();
  });

  it("opens on the overview, then shows a document when it is picked", async () => {
    mockFetch({
      "/catalog": catalog,
      "/documents": [{ id: "T01", title: "Test document", caseCount: 1, flags: [], hasText: true, progress: { reviewed: 0, total: 6 } }],
      "/duplicates": { groups: [] },
      "/documents/T01": detail,
    });
    window.location.hash = "";
    render(<App />);
    expect(await screen.findByRole("heading", { name: "Case intake queue" })).toBeInTheDocument();
    await userEvent.click(screen.getByRole("button", { name: "T01" }));
    expect(await screen.findByRole("heading", { name: "Test document" })).toBeInTheDocument();
    expect(screen.getByText("Alpha name")).toBeInTheDocument();
  });
});
