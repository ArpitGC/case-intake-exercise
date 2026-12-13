# Case Intake

A small version of pharmacovigilance case intake. A language model reads reports about side effects of
medicines and extracts the fields in the catalog; every value carries the quote it came from and that quote's
position. A reviewer then checks each value against the document in a React screen.

- `backend/`: Java 21 and Spring Boot 3. The extraction pipeline (a command) and the REST API (a server), one jar.
- `frontend/`: React 19 and TypeScript (Vite). The review screen.
- `out/`: the outputs for the eight core documents and the four stretch documents, plus `duplicates.json`.
- `fixtures/`: every recorded model exchange that produced `out/`, with no key in it.
- `NOTES.md`: results, decisions and how AI tools were used.

## Requirements

Java 21, Node 20 or later, and bash (Git Bash on Windows). Maven comes with the wrapper (`backend/mvnw`).

## Start the review UI (no key needed)

```bash
./start.sh
```

This builds the backend, starts the API on http://localhost:8080 from the committed `out/`, and starts the UI on
**http://localhost:5173**. Or start the two yourself:

```bash
cd backend && ./mvnw -DskipTests package && cd .. && java -jar backend/target/case-intake.jar   # API, from the repository root
cd frontend && npm ci && npm run dev                                                          # UI
```

Keyboard: `J`/`↓` next field, `K`/`↑` previous, `A` accept, `R` reject, `E` edit, `U` undo, `?` help.
Click a highlighted quote to select its field.

## Rebuild `out/` from the recordings (no key, no network)

```bash
./replay.sh                          # committed catalog
./replay.sh path/to/other-catalog.json
```

With a changed catalog, every recorded value is checked again against it: a value that no longer passes, or a field
the recordings do not cover (such as a newly added one), comes out `unknown` with a note that says why.

## Run the pipeline against a model

The key comes from the environment only. Never put it in a file.

```bash
export GEMINI_API_KEY=...            # PowerShell: $env:GEMINI_API_KEY="..."
cd backend && ./mvnw -DskipTests package && cd ..
java -jar backend/target/case-intake.jar pipeline --mode=live                 # all documents
java -jar backend/target/case-intake.jar pipeline --mode=live --only=D09      # one new document
```

Options: `--docs=documents,documents/stretch` (folders to read), `--catalog=...`, `--out=out`, `--fixtures=fixtures`,
`--only=ID,ID`. A new document is a `.txt` file dropped into `documents/`. Live mode records each exchange in
`fixtures/<ID>.extract.json`, so `./replay.sh` reproduces the run afterwards.

### Provider and model

Used for the committed outputs: **Google Gemini, `gemini-2.5-flash`**, free tier, temperature 0, JSON response mode.

Switching provider is configuration (`backend/src/main/resources/application.yml`, or environment variables):

| Variable | Default | Meaning |
|---|---|---|
| `LLM_PROVIDER` | `gemini` | `gemini` or `openai-compatible` (OpenAI, Groq, OpenRouter, a local Ollama) |
| `LLM_MODEL` | `gemini-2.5-flash` | model name at that provider |
| `LLM_BASE_URL` | provider default | e.g. `http://localhost:11434/v1` for Ollama |
| `LLM_API_KEY_ENV` | `GEMINI_API_KEY` | the *name* of the variable that holds the key |
| `LLM_RPM` | `8` | requests per minute, to stay under free-tier limits |

## Tests (offline)

```bash
cd backend && ./mvnw test       # unit tests, offline replay of every fixture compared with out/, API tests
cd frontend && npm test         # UI logic and components
cd frontend && npx tsc --noEmit # type check
```

Score the outputs with the checker that came with the exercise:

```bash
python3 tools/check.py --catalog catalog/field_catalog.json --answers answers --out out --docs documents
```

## Layout

```
backend/src/main/java/dev/caseintake/
  catalog/     Catalog model, loader, ValueValidator (type, options, pattern, min, max)
  llm/         LlmClient interface; Gemini and OpenAI-compatible clients; pacing and retry; record and replay
  extraction/  Output model (the schema), QuoteLocator (finds quotes, computes positions)
  pipeline/    PromptBuilder (prompt from the catalog), ExtractionAssembler (validates, grounds), Pipeline,
               DuplicateFinder, PipelineCommand (the CLI)
  api/         REST API over out/ and the documents
  review/      Reviewer decisions, stored apart from out/ in .review-state/
frontend/src/
  lib/         API client, types, value formatting and risk, quote segmentation
  components/  DocumentList, ReviewScreen, DocumentPane, FieldPanel, FieldRow, FieldEditor, DuplicatesView, States
```
