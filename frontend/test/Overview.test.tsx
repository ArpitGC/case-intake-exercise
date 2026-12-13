import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { Overview } from "../src/components/Overview";
import type { DocumentSummary } from "../src/lib/types";

const docs: DocumentSummary[] = [
  { id: "A1", title: "First report", caseCount: 2, flags: [], hasText: true, progress: { reviewed: 4, total: 8 } },
  { id: "B2", title: "Complaint", caseCount: 0, flags: ["no_adverse_event"], hasText: true, progress: { reviewed: 0, total: 0 } },
];

test("overview summarises the queue and opens a document", async () => {
  const onOpen = vi.fn();
  const { container } = render(<Overview documents={docs} duplicates={[]} onOpen={onOpen} onShowDuplicates={() => {}} />);
  expect(container.querySelector(".overview-pct")).toHaveTextContent("50%");
  expect(screen.getByText("No case")).toBeInTheDocument();
  expect(screen.getByText("No adverse event")).toBeInTheDocument();
  await userEvent.click(screen.getByRole("button", { name: "A1" }));
  expect(onOpen).toHaveBeenCalledWith("A1");
});
