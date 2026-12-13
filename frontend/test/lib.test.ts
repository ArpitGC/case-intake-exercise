import { describe, expect, it } from "vitest";
import { segment } from "../src/lib/highlight";
import { effectiveValue, fieldsBySection, formatValue, isRisky, riskOf } from "../src/lib/fields";
import { toValue } from "../src/components/FieldEditor";
import { catalog, detail, text } from "./fixtures";

const kase = detail.extraction!.cases[0]!;

describe("segment", () => {
  it("cuts the text at quote boundaries and keeps all of it", () => {
    const segs = segment(text, kase);
    expect(segs.map((s) => s.text).join("")).toBe(text);
    expect(segs.find((s) => s.text === "Name: Ada")?.fieldIds).toEqual(["alpha"]);
  });

  it("counts code points, not UTF-16 units", () => {
    const emoji = "😀 rash";
    const segs = segment(emoji, {
      case_index: 0,
      fields: { f: { status: "extracted", value: "rash", provenance: [{ quote: "rash", start: 2, end: 6 }] } },
    });
    expect(segs.find((s) => s.fieldIds.length > 0)?.text).toBe("rash");
  });

  it("ignores spans outside the text", () => {
    const segs = segment("abc", { case_index: 0, fields: { f: { status: "extracted", provenance: [{ quote: "x", start: 2, end: 99 }] } } });
    expect(segs).toEqual([{ text: "abc", start: 0, fieldIds: [] }]);
  });
});

describe("fields", () => {
  it("groups fields by catalog section in catalog order", () => {
    expect(fieldsBySection(catalog).map((s) => s.fields.map((f) => f.id))).toEqual([["alpha", "beta"], ["gamma", "delta", "epsilon", "zeta"]]);
  });

  it("ranks risk and flags what a reviewer must read", () => {
    expect(riskOf(kase.fields.gamma)).toBe("conflict");
    expect(riskOf(kase.fields.delta)).toBe("unknown");
    expect(riskOf(undefined)).toBe("unknown");
    expect(isRisky(kase.fields.beta)).toBe(true);
    expect(isRisky(kase.fields.alpha)).toBe(false);
  });

  it("formats values with catalog labels", () => {
    const [, beta, gamma, delta] = catalog.fields;
    expect(formatValue(beta!, "y")).toBe("Why");
    expect(formatValue(delta!, ["p", "q"])).toBe("Pea, Queue");
    expect(formatValue(gamma!, "2026-03-01")).toBe("1 Mar 2026");
    expect(formatValue(catalog.fields[5]!, [])).toBe("None");
  });

  it("prefers the reviewer's edit over the model value", () => {
    expect(effectiveValue(kase.fields.alpha, { action: "edited", value: "Bea", updatedAt: "" })).toBe("Bea");
    expect(effectiveValue(kase.fields.alpha, { action: "accepted", updatedAt: "" })).toBe("Ada");
  });

  it("converts edits to the catalog type", () => {
    expect(toValue(catalog.fields[4]!, "7")).toBe(7);
    expect(toValue(catalog.fields[5]!, [" a ", "", "b"])).toEqual(["a", "b"]);
  });
});
