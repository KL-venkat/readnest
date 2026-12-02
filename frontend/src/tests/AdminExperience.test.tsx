import { cleanup, fireEvent, render, screen, waitFor } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import {
  importAdminPages,
  previewPageImport,
} from "../api/adminApi";
import ImportPagesDialog from "../pages/admin/ImportPagesDialog";
import i18n from "../i18n";
import type { PageImportResult } from "../types/api";

vi.mock("../api/adminApi", () => ({
  importAdminPages: vi.fn(),
  previewPageImport: vi.fn(),
}));

const successfulPreview: PageImportResult = {
  validCount: 2,
  importedCount: 0,
  replacedExistingPages: false,
  errors: [],
};

function renderDialog() {
  const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return render(
    <QueryClientProvider client={queryClient}>
      <ImportPagesDialog
        bookId="book-1"
        editionId="edition-1"
        onClose={vi.fn()}
        onImported={vi.fn()}
      />
    </QueryClientProvider>,
  );
}

beforeEach(async () => {
  vi.clearAllMocks();
  await i18n.changeLanguage("en");
  await i18n.loadNamespaces("admin");
  vi.mocked(previewPageImport).mockResolvedValue(successfulPreview);
  vi.mocked(importAdminPages).mockResolvedValue({
    ...successfulPreview,
    importedCount: 2,
    replacedExistingPages: true,
  });
});

afterEach(() => cleanup());

describe("admin page import dialog", () => {
  it("previews the file and requires replacement confirmation before importing", async () => {
    renderDialog();

    const content = screen.getByRole("textbox", { name: i18n.t("admin:import.content") });
    fireEvent.change(content, {
      target: { value: "pageNumber,textContent\n1,First page\n2,Second page" },
    });
    fireEvent.click(screen.getByRole("button", { name: i18n.t("admin:import.preview") }));

    expect(await screen.findByText(i18n.t("admin:import.validRows", { count: 2 }))).toBeTruthy();
    expect(previewPageImport).toHaveBeenCalledWith("book-1", "edition-1", {
      format: "CSV",
      content: "pageNumber,textContent\n1,First page\n2,Second page",
      allOrNothing: true,
    });

    const importButton = screen.getByRole("button", { name: i18n.t("admin:import.import") });
    expect(importButton).toHaveProperty("disabled", true);
    fireEvent.click(screen.getByRole("checkbox", { name: i18n.t("admin:import.confirmReplace") }));
    expect(importButton).toHaveProperty("disabled", false);

    fireEvent.click(importButton);
    await waitFor(() => {
      expect(importAdminPages).toHaveBeenCalledWith("book-1", "edition-1", {
        format: "CSV",
        content: "pageNumber,textContent\n1,First page\n2,Second page",
        allOrNothing: true,
      });
    });
    expect(await screen.findByText(i18n.t("admin:import.importedRows", { count: 2 }))).toBeTruthy();
  });
});
