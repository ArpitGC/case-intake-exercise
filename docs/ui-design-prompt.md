# UI design prompt

The prompt given to Claude Code (Claude Opus) to design and build the review screen. It was given together with
ASSIGNMENT.md Part 3, the catalog and the output schema.

---

Design a reviewer workstation for pharmacovigilance case intake, in React 19 and TypeScript, plain CSS, no component
library. The user is a safety scientist who checks every value a language model extracted from a side-effect report
before the case leaves the system. They do this all day; optimise for speed and for not missing a wrong value.

**Principles**

1. The document is the evidence. Put it on the left, full height, in a monospaced face so tables and page markers keep
   their alignment. Fields on the right, grouped by the catalog's sections, in catalog order.
2. Risk first. A reviewer must find the risky fields without reading every row. Use one risk scale everywhere:
   conflict > low confidence > medium > not stated > high. Show it three ways so colour is never the only signal:
   a dot (dashed outline for "not stated"), a labelled pill, and a faint tint on conflict and low rows. Above the
   fields, a one-line count per risk level and a "Risky only" switch.
3. `unknown` and `conflict` are not errors and not values. Unknown reads "Not stated" in muted italics. Conflict reads
   "Conflicting values" in the conflict colour and, when opened, shows the candidates from the note.
4. Selecting a field opens it in place (no modal): its quotes with character positions and page, the model's note,
   the catalog guidance, and Accept / Reject / Edit / Undo. Its quotes light up in the document in a warm highlight
   and scroll to the centre. All other quotes of the case stay visible as a quiet underline; clicking one selects its
   field.
5. Everything comes from the catalog: labels, section headings, order, option labels, and the edit control
   (coded: select; coded_multi: toggle chips; date: date input; integer/number: number input with min and max;
   string_list: one item per line; string: text with the catalog pattern). No field id in the UI source.
6. Reviewer edits never overwrite the model value visually: edited values are in the accent colour with a pencil mark,
   and the model's original value is shown in the open row. Rejected values are struck through.
7. Keyboard first: J/K or arrows to move, A accept and advance, R reject and advance, E edit, U undo, ? for help.
   Shortcuts appear on the buttons.
8. States are designed, not defaulted: skeleton while loading, an error panel with the cause and "Try again", a
   deliberate "No reportable case" panel that explains the four minimum elements and shows the pipeline's flags,
   and an image-only document explained as such.
9. A left rail lists the documents with id, subject line, case count ("No case" in grey), flags as chips and a thin
   review-progress bar. A Duplicates entry opens a side-by-side comparison: one row per catalog field, matching values
   marked green, differing values tinted.

**Visual language**

Warm paper background (#f5f4f0), white working surfaces, near-black ink, one indigo accent for interaction.
System UI sans for the interface, 13 to 14 px, semibold section labels in small caps with letter spacing. 8 px spacing
grid, 6 to 10 px radii, hairline borders, one soft shadow for the selected row. Motion is short and purposeful: the
opened row slides in 180 ms, the selected quote pulses once; respect prefers-reduced-motion. Accessible names on every
control, `role="listbox"`/`option` for the fields, visible focus rings.
