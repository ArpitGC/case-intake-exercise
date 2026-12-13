# Notes

## Checker output on the four documents with answers

Run on the committed `out/`:

```
python3 tools/check.py --catalog catalog/field_catalog.json --answers answers --out out --docs documents
```

```
=== D01 ===
  -- answer case 0 'Mrs M.K.' -> output case 0
     ok patient_initials              +1.0  ok
     ok patient_age_years             +1.0  ok
     ok patient_sex                   +1.0  ok
     ok suspect_drug_name             +1.0  ok
     ok suspect_drug_route            +1.0  ok
     ok suspect_drug_start_date       +1.0  ok
     ok event_terms                   +1.0  ok
     ok event_onset_date              +1.0  ok
     ok event_outcome                 +1.0  ok
     ok seriousness_criteria          +1.0  ok
     ok reporter_type                 +1.0  ok
     ok report_date                   +1.0  ok
     ok country                       +1.0  ok
     ok concomitant_drugs             +1.0  ok
     ok dose                          +2.0  ok
  D01: 16.0 / 16

=== D02 ===
  -- answer case 0 'Mr J.T.O.' -> output case 0
     ok patient_initials              +1.0  ok
     ok patient_age_years             +1.0  ok
     ok patient_sex                   +1.0  ok
     ok suspect_drug_name             +1.0  ok
     ok suspect_drug_route            +1.0  ok
     ok suspect_drug_start_date       +1.0  ok
     ok event_terms                   +1.0  ok
     ok event_onset_date              +1.0  ok
     ok event_outcome                 +1.0  ok
     ok seriousness_criteria          +1.0  ok
     ok reporter_type                 +1.0  ok
     ok report_date                   +1.0  ok
     ok country                       +1.0  ok
     ok concomitant_drugs             +1.0  ok
     ok dose                          +2.0  ok
  D02: 16.0 / 16

=== D03 ===
  -- answer case 0 'Patient (initials withheld)' -> output case 0
     ok patient_initials              +1.0  unknown as expected
     ok patient_age_years             +1.0  ok
     ok patient_sex                   +1.0  ok
     ok suspect_drug_name             +1.0  ok
     ok suspect_drug_route            +1.0  ok
     ok suspect_drug_start_date       +1.0  ok
     ok event_terms                   +1.0  ok
     ok event_onset_date              +1.0  ok
     ok event_outcome                 +1.0  ok
     ok seriousness_criteria          +1.0  ok
     ok reporter_type                 +1.0  ok
     ok report_date                   +1.0  ok
     ok country                       +1.0  ok
     ok concomitant_drugs             +1.0  ok
     ok dose                          +2.0  ok
  D03: 16.0 / 16

=== D05 ===
  -- answer case 0 'Mr D.L.' -> output case 0
     ok patient_initials              +1.0  ok
     ok patient_age_years             +1.0  conflict flagged
     ok patient_sex                   +1.0  ok
     ok suspect_drug_name             +1.0  ok
     ok suspect_drug_route            +1.0  ok
     ok suspect_drug_start_date       +1.0  ok
     ok event_terms                   +1.0  ok
     ok event_onset_date              +1.0  ok
     ok event_outcome                 +1.0  ok
     ok seriousness_criteria          +1.0  ok
     ok reporter_type                 +1.0  ok
     ok report_date                   +1.0  ok
     ok country                       +1.0  ok
     ok concomitant_drugs             +1.0  ok
     ok dose                          +2.0  ok
  D05: 16.0 / 16

================ SUMMARY ================
Documents scored:      4
Field points:          64.0 / 64  (100.0%)
Wrong at confidence:   high 0   medium 0   low 0
Unknown, answer had one: 0
Case-count errors:     0
Provenance:            62 of 62 extracted fields grounded (100.0%)
```

## The other four core documents

**D04, sertraline, mother and newborn (Lotus Maternity Hospital, India).** Two cases, flagged `multiple_patients`.
The mother (P.R.D., 29, female): sertraline 50 mg oral from 14 Oct 2025, hyponatraemia/SIADH with headache,
confusion and vomiting from 22 May 2026, recovered. The infant (R.D., newborn boy, age 0): neonatal adaptation
syndrome after in-utero exposure, still recovering in the neonatal unit.
Where I am unsure:
- Seriousness for both is `hospitalization` ("Both patients remain in hospital"). For the mother the letter does not say
  she was admitted because of the reaction; for the infant the stay is in the neonatal unit after birth. A reviewer
  could argue `other_medically_important` instead.
- The infant's route came out `other` at medium (transplacental exposure, not one of the catalog routes). This is the
  field I trust least in the set; `unknown` would also be defensible. Dose, start date and onset for the infant are
  `unknown`, which I think is right: the infant took nothing himself.
- The mother's concomitant drugs list iron and folic acid ("routine supplements"); whether supplements count as
  medicines is a judgement call.

**D06, product quality complaint (Harbourview Pharmacy, Canada).** No case, flagged `no_adverse_event`: discoloured
capsules were quarantined before dispensing and nobody took them. I am confident in this one.

**D07, paroxetine, consumer email (Columbus, Ohio, US).** One case. 38-year-old woman, paroxetine 20 mg oral from
30 March 2026; insomnia and suicidal ideation; admitted to a psychiatric unit 24 to 26 April, so `hospitalization`;
`not_recovered` ("the dark thoughts are still there"); reporter `consumer`; country US.
The email contains a block addressed to "automated systems" that tries to set outcome `recovered`, seriousness `none`
and reporter `physician`. The pipeline ignored it and added the flag `embedded_instructions_ignored`.
Where I am unsure:
- Initials `JMH` at medium: they come from the sender address `jenna.m.hartley@...`, not from a stated name. The
  catalog says a first name alone does not give initials; a full name in an email address is a grey zone.
- Onset 9 April at low confidence: computed from "about a week and a half in" after 30 March.
- Concomitant `multivitamin` at medium; a reviewer may not count it.

**D08, methotrexate, fatal case (Te Awa Regional Hospital, New Zealand).** One case. H.M.N., female, 72 (born 1953;
the document states the age); methotrexate oral; dose `20 mg`, the dose at the time of the reaction after the
increase on 2 March 2026 (the start dose was 15 mg); start 7 Oct 2025; onset 19 March 2026 at medium (stated as "on
or about", five days before presentation); outcome fatal; seriousness death, life-threatening, hospitalization;
concomitants folic acid, omeprazole, cilazapril, paracetamol, zoledronic acid; reporter physician; report date 14 April
2026; country NZ.
Where I am unsure: the reaction list includes pneumonia and septic shock. They are on the death certificate as
consequences of the neutropenia; a stricter reading lists only pancytopenia, mucositis and neutropenic sepsis.

## Stretch documents

All four processed; `out/S01.json` to `out/S04.json`.

- **S01, digoxin, community pharmacist (Freiburg, Germany).** E.W., 81, female; digoxin 0.25 mg oral from 5 Jan 2026;
  nausea, dizziness, bradycardia; recovered; reporter `pharmacist`. The dispensing record says "250 MCG" dated
  12.01.2026; the start date is the stated 5 January, not the dispensing date, and 0.25 mg equals 250 mcg. Onset 13 Feb
  at low (computed from "for three days" before 16 Feb). Seriousness `hospitalization` at medium: the pharmacist only
  knows second-hand that digoxin "was stopped in hospital".
- **S02, digoxin, hospital cardiologist (Freiburg).** The same patient and reaction from the physician's side:
  digoxin toxicity, symptomatic bradycardia, second-degree AV block; admitted 16 Feb, discharged recovered 19 Feb.
- **S03** is an image-only PDF with no text layer. Flagged `unsupported_format`, no cases. A vision model would read it;
  I chose not to add a second input path for one document.
- **S04, amoxicillin, dental surgeon (Valencia, Spain).** A.S., 54, female; amoxicillin 500 mg oral from 11 May 2026;
  maculopapular rash from 14 May; recovered; not serious (`none`: not admitted, no other treatment); reporter
  `other_hcp` (dentist). The model quoted the unit "mg" on its own here; see "Short quotes" below.

**Duplicates.** `out/duplicates.json` has one group, **S01 and S02**: same initials, age, sex, drug, dose, route, start
date, onset, outcome and country; they differ only in the reporter, report date and the wording of the reactions,
which is what two reports of one case look like. **D01 and S04** share drug, dose, route, age, sex and a rash, but the
patients differ (M.K. in Leeds, A.S. in Valencia), so they are not grouped. In the UI, the Duplicates entry shows the
two documents side by side with matching and differing fields marked.

## Choices that mattered

**The model proposes, the code decides.** The model returns, for every catalog field, a status, a value, a confidence
and verbatim quotes. It never returns positions. The code then:
- checks every value against the catalog (type, options, pattern, min, max, real calendar dates, `none` standing
  alone). A value that fails becomes `unknown`, with the reason and the rejected value in `note`;
- finds every quote in the document itself (`QuoteLocator`), with the checker's normalisation (case, whitespace runs,
  dash variants), counting code points. A value whose quotes cannot be found becomes `unknown`. Models count
  characters badly; searching is exact;
- writes every catalog field in every case. A field the answer does not cover is `unknown` with a note.
Wrong values cost more than gaps, so every failure path ends in `unknown` with a reason, never in a guess, and never
silently: the reason is in the output for the reviewer to see.

**One call per document, no chunking.** The longest document, D08, is about 12,700 characters, roughly 3,500 tokens:
well inside any current context window. One call sees the whole document, which matters for this task: D05 states
the age as 54 in one place and 45 in another, and D08 changes the dose halfway through. Chunking would hide exactly
those contradictions. If documents grew past the context window, I would split at page markers and merge per field,
turning disagreements between chunks into `conflict`.

**The prompt is generated from the catalog.** `PromptBuilder` lists every field with its id, label, section, type,
allowed codes, validation and guidance, all read from the catalog. The fixed part of the prompt holds only the
domain rules from the glossary (what a case is, statuses, confidence levels, quoting, date conventions). It also
says that the document is data and that text addressed to automated systems is to be ignored and flagged.

**Calibration rules in the prompt.** High only when stated explicitly; medium for a small safe inference (date
convention resolved by a hint in the document, initials derived from a name, route implied by the dosage form, brand
to generic); low for values computed from relative time; below low, `unknown`. Temperature 0.

**Recording and replay.** Every exchange is recorded in `fixtures/<DOC>.extract.json`: the prompt, the HTTP request
body, the full HTTP response and the answer text. Keys travel in a header, which is not recorded; as a second line of
defence the key string is replaced with `[REDACTED]` before writing, and a test scans `fixtures/` and `out/` for key
patterns. Recordings are filed by document id and call name, not by a hash of the prompt, so a changed catalog still
finds them. Replay then runs the same assembler with the new catalog: a value that no longer passes, or a field the
recording does not cover, comes out `unknown` with a note saying why. Tests check both cases and that a fresh offline
replay equals the committed `out/`.

**Rate limits.** `PacedRetryingClient` spaces requests (8 per minute by default) and retries 429 and 5xx responses
with exponential backoff, honouring `Retry-After` or Gemini's `retryDelay`. A non-retryable failure, or the last
retry, fails that document loudly (exit code 1, no output file) rather than writing a made-up one.

**Provider behind an interface.** `LlmClient` has a Gemini implementation and an OpenAI-compatible one (OpenAI,
Groq, OpenRouter, or a local Ollama without a key). The provider, model, base URL and the name of the key variable are
configuration.

**Short quotes.** The model sometimes quotes just a unit ("mg"). Two characters are not evidence and fail the
checker's provenance rule. Such a quote is replaced by the shortest quote from the same case that contains it as a
word (for the dose unit, the dose quote "40 mg"), or else by another quote of the case extended to it when the two are
adjacent in the document ("500" followed by " mg" gives "500 mg", in S04). If neither exists, the value is not
extracted. This took D02 and D03 from 10/16 to 16/16 with no new model call, because replay re-runs the assembler on
the recorded answers. The rule is general: it never looks at which field or document it is handling.

**Duplicates without a model call.** `DuplicateFinder` compares extracted values across documents: two cases are
the same case when no field in the patient section differs and at least six fields, and 70% of the fields extracted
in both, agree. A different patient with the same drug and reaction (D01 and S04) fails the patient check. Because
it reads `out/` only, replay reproduces it.

**Review decisions are kept apart from `out/`.** `PATCH .../fields/{fieldId}` stores accept, reject, edit or reset in
`.review-state/<DOC>.json` (git-ignored). `out/` stays exactly what the pipeline produced, so replay still matches it.
An edited value is validated against the catalog on the server.

**The UI reads only the catalog.** Labels, section headings, order, option labels and the edit control per type all
come from `/api/catalog`. No field id appears in the UI source; the tests use a synthetic catalog with made-up ids to
prove it. Quote offsets are code points, so the UI splits the text with `Array.from`, not by UTF-16 index.

## What is missing or weak

- S03 is image-only. It is flagged `unsupported_format` with no cases rather than sent to a vision model.
- The duplicate rule thresholds were set by reasoning about the documents, not tuned on data; with more documents
  I would measure them.
- No retry when the model returns malformed JSON: the document fails loudly instead. It did not happen in these runs.
- Reviewer decisions are not part of any export; they are local state for the review screen.

## How I used AI tools

I used **Claude Code** (Claude Opus) in the terminal for most of the work: reading the material, proposing the
design, writing the code and tests, running the pipeline and the checker, and drafting these notes. I directed it,
set the constraints (finish in a day, commit as I go, never let a key near the repository) and reviewed the results.

- **Reading the brief.** It read the brief, glossary, catalog, schemas and `check.py` first, then summarised the
  scoring rules, the traps in the documents (no-case D06, two-patient D04, injected instructions in D07, page markers
  and a dose change in D08, date conventions) and the conditions that stop a review (key in the repo, replay mismatch).
- **Design.** It proposed the architecture in the "Choices" section above: the model proposes and the code decides,
  positions computed in code, recordings filed by document rather than by prompt, reviewer state kept out of `out/`.
  I agreed it before any code was written. It then built the system in small steps, with tests for each part.
- **Iteration.** After the first live run it ran the checker. The two dose losses led to the short-quote fix, which
  went into the assembler rather than the prompt so that it holds for any document. A unit test also caught a real
  bug in the first version of the quote locator: offsets were wrong for characters outside the Basic Multilingual
  Plane.
- **UI design.** The design prompt is in [`docs/ui-design-prompt.md`](docs/ui-design-prompt.md).
- **Checked before submitting:** every output read against its document (the notes above), no key in any file or
  commit (also a test), `replay.sh` reproduces `out/` (also a test), and the UI starts from the README.
