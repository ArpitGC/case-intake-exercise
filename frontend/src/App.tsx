import { useCallback, useEffect, useState } from "react";
import type { Catalog, DocumentDetail, DocumentSummary, DuplicateGroup } from "./lib/types";
import { api } from "./lib/api";
import { DocumentList } from "./components/DocumentList";
import { ReviewScreen } from "./components/ReviewScreen";
import { DuplicatesView } from "./components/DuplicatesView";
import { Overview } from "./components/Overview";
import { EmptyState, ErrorState, Loading } from "./components/States";

type Route = { view: "home" } | { view: "document"; id: string } | { view: "duplicates" };

const DUPLICATES_HASH = "#/duplicates";
const DOCUMENT_HASH = "#/documents/";
const HOME_HASH = "#/";

function readRoute(): Route {
  const h = window.location.hash;
  if (h === DUPLICATES_HASH) return { view: "duplicates" };
  if (h.startsWith(DOCUMENT_HASH) && h.length > DOCUMENT_HASH.length)
    return { view: "document", id: decodeURIComponent(h.slice(DOCUMENT_HASH.length)) };
  return { view: "home" };
}

type Load<T> = { state: "loading" } | { state: "error"; message: string } | { state: "ready"; data: T };

export function App() {
  const [base, setBase] = useState<Load<{ catalog: Catalog; documents: DocumentSummary[]; duplicates: DuplicateGroup[] }>>({ state: "loading" });
  const [route, setRoute] = useState<Route>(readRoute);
  const [detail, setDetail] = useState<Load<DocumentDetail> | undefined>();

  const loadBase = useCallback(async () => {
    setBase({ state: "loading" });
    try {
      const [catalog, documents, dupes] = await Promise.all([api.catalog(), api.documents(), api.duplicates()]);
      setBase({ state: "ready", data: { catalog, documents, duplicates: dupes.groups } });
    } catch (e) {
      setBase({ state: "error", message: e instanceof Error ? e.message : String(e) });
    }
  }, []);

  useEffect(() => {
    void loadBase();
    const onHash = () => setRoute(readRoute());
    window.addEventListener("hashchange", onHash);
    return () => window.removeEventListener("hashchange", onHash);
  }, [loadBase]);

  const docId = route.view === "document" ? route.id : undefined;

  const loadDetail = useCallback(async (id: string, quiet = false) => {
    if (!quiet) setDetail({ state: "loading" });
    try {
      setDetail({ state: "ready", data: await api.document(id) });
    } catch (e) {
      setDetail({ state: "error", message: e instanceof Error ? e.message : String(e) });
    }
  }, []);

  useEffect(() => {
    if (docId) void loadDetail(docId);
  }, [docId, loadDetail]);

  /** After a review decision: refresh the document and the progress in the list, without a loading flash. */
  const refresh = useCallback(async () => {
    if (!docId) return;
    const [d, list] = await Promise.all([api.document(docId), api.documents()]);
    setDetail({ state: "ready", data: d });
    setBase((b) => (b.state === "ready" ? { state: "ready", data: { ...b.data, documents: list } } : b));
  }, [docId]);

  const openDocument = (id: string) => (window.location.hash = DOCUMENT_HASH + encodeURIComponent(id));
  const showDuplicates = () => (window.location.hash = DUPLICATES_HASH);

  if (base.state === "loading") return <Shell><Loading label="Loading documents" /></Shell>;
  if (base.state === "error")
    return (
      <Shell>
        <ErrorState title="Cannot reach the API" detail={`${base.message}. Is the backend running on port 8080?`} onRetry={() => void loadBase()} />
      </Shell>
    );

  const { catalog, duplicates } = base.data;
  return (
    <Shell>
      <div className="layout">
        <DocumentList
          documents={base.data.documents}
          selectedId={docId}
          view={route.view}
          duplicateCount={duplicates.length}
          onSelect={openDocument}
          onShowDuplicates={showDuplicates}
          onShowHome={() => (window.location.hash = HOME_HASH)}
        />
        <main className="main">
          {route.view === "home" ? (
            <Overview documents={base.data.documents} duplicates={duplicates} onOpen={openDocument} onShowDuplicates={showDuplicates} />
          ) : route.view === "duplicates" ? (
            <DuplicatesView catalog={catalog} groups={duplicates} onOpen={openDocument} />
          ) : base.data.documents.length === 0 ? (
            <EmptyState icon="∅" title="No documents">
              <p>Run the pipeline to produce outputs, then reload.</p>
            </EmptyState>
          ) : !detail || detail.state === "loading" ? (
            <Loading label={`Loading ${docId ?? "document"}`} />
          ) : detail.state === "error" ? (
            <ErrorState title={`Cannot load ${docId}`} detail={detail.message} onRetry={() => docId && void loadDetail(docId)} />
          ) : (
            <ReviewScreen catalog={catalog} detail={detail.data} onChanged={refresh} />
          )}
        </main>
      </div>
    </Shell>
  );
}

function Shell({ children }: { children: React.ReactNode }) {
  return (
    <div className="app">
      <header className="topbar">
        <a className="brand" href={HOME_HASH} title="Back to overview">
          <span className="brand-mark" aria-hidden="true" />
          Case Intake
        </a>
        <span className="topbar-sub">Reviewer workspace</span>
      </header>
      {children}
    </div>
  );
}
