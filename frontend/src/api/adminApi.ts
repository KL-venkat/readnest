import { apiClient } from "./client";
import type {
  AdminAuditEntry,
  AdminBook,
  AdminBookEdition,
  AdminBookPage,
  AdminLanguage,
  AdminUser,
  EditionStatus,
  PageImportResult,
  PageResponse,
  Role,
} from "../types/api";

export interface AdminUserFilters {
  search?: string;
  role?: Role | "";
  enabled?: boolean | "";
  page: number;
  size: number;
}

export interface AdminBookFilters {
  status?: EditionStatus | "";
  language?: string;
  page: number;
  size: number;
}

export interface AdminBookEditionRequest {
  languageCode: string;
  title: string;
  description: string;
  coverUrl?: string;
  readingLevel?: string;
  pageCount: number;
  license: string;
  sourceUrl: string;
  status: EditionStatus;
}

export interface AdminPageRequest {
  pageNumber: number;
  textContent: string;
  imageUrl?: string;
  audioUrl?: string;
}

export interface PageImportRequest {
  format: "CSV" | "JSON";
  content: string;
  allOrNothing: boolean;
}

export type PageImportFormat = PageImportRequest["format"];

export interface CreateAdminUserRequest {
  email: string;
  displayName: string;
  password: string;
  role: Role;
  preferredLanguageCode: string;
}

export async function getAdminUsers(filters: AdminUserFilters): Promise<PageResponse<AdminUser>> {
  const { data } = await apiClient.get<PageResponse<AdminUser>>("/api/admin/users", {
    params: {
      ...filters,
      role: filters.role || undefined,
      enabled: filters.enabled === "" ? undefined : filters.enabled,
    },
  });
  return data;
}

export async function createAdminUser(request: CreateAdminUserRequest): Promise<AdminUser> {
  const { data } = await apiClient.post<AdminUser>("/api/admin/users", request);
  return data;
}

export async function setAdminUserEnabled(userId: string, enabled: boolean): Promise<AdminUser> {
  const { data } = await apiClient.put<AdminUser>(
    `/api/admin/users/${encodeURIComponent(userId)}/status`,
    { enabled },
  );
  return data;
}

export async function setAdminUserRole(userId: string, role: Role): Promise<AdminUser> {
  const { data } = await apiClient.put<AdminUser>(
    `/api/admin/users/${encodeURIComponent(userId)}/role`,
    { role },
  );
  return data;
}

export async function resetAdminUserPassword(userId: string, password: string): Promise<void> {
  await apiClient.post(`/api/admin/users/${encodeURIComponent(userId)}/password-reset`, { password });
}

export async function getAdminBooks(filters: AdminBookFilters): Promise<PageResponse<AdminBook>> {
  const { data } = await apiClient.get<PageResponse<AdminBook>>("/api/admin/books", {
    params: { ...filters, status: filters.status || undefined, language: filters.language || undefined },
  });
  return data;
}

export async function getAdminBook(bookId: string): Promise<AdminBook> {
  const { data } = await apiClient.get<AdminBook>(`/api/admin/books/${encodeURIComponent(bookId)}`);
  return data;
}

export async function createAdminBook(genreCodes: string[] = []): Promise<AdminBook> {
  const { data } = await apiClient.post<AdminBook>("/api/admin/books", { genreCodes });
  return data;
}

export async function updateAdminBook(bookId: string, genreCodes: string[]): Promise<AdminBook> {
  const { data } = await apiClient.put<AdminBook>(
    `/api/admin/books/${encodeURIComponent(bookId)}`,
    { genreCodes },
  );
  return data;
}

export async function createAdminEdition(
  bookId: string,
  request: AdminBookEditionRequest,
): Promise<AdminBookEdition> {
  const { data } = await apiClient.post<AdminBookEdition>(
    `/api/admin/books/${encodeURIComponent(bookId)}/editions`,
    request,
  );
  return data;
}

export async function updateAdminEdition(
  bookId: string,
  editionId: string,
  request: AdminBookEditionRequest,
): Promise<AdminBookEdition> {
  const { data } = await apiClient.put<AdminBookEdition>(
    `/api/admin/books/${encodeURIComponent(bookId)}/editions/${encodeURIComponent(editionId)}`,
    request,
  );
  return data;
}

export async function uploadAdminCover(
  bookId: string,
  editionId: string,
  file: File,
): Promise<AdminBookEdition> {
  const formData = new FormData();
  formData.append("file", file);
  const { data } = await apiClient.post<AdminBookEdition>(
    `/api/admin/books/${encodeURIComponent(bookId)}/editions/${encodeURIComponent(editionId)}/cover`,
    formData,
    { headers: { "Content-Type": "multipart/form-data" } },
  );
  return data;
}

function pagesUrl(bookId: string, editionId: string): string {
  return `/api/admin/books/${encodeURIComponent(bookId)}/editions/${encodeURIComponent(editionId)}/pages`;
}

export async function getAdminPages(bookId: string, editionId: string): Promise<AdminBookPage[]> {
  const { data } = await apiClient.get<AdminBookPage[]>(pagesUrl(bookId, editionId));
  return data;
}

export async function createAdminPage(
  bookId: string,
  editionId: string,
  request: AdminPageRequest,
): Promise<AdminBookPage> {
  const { data } = await apiClient.post<AdminBookPage>(pagesUrl(bookId, editionId), request);
  return data;
}

export async function updateAdminPage(
  bookId: string,
  editionId: string,
  pageId: string,
  request: AdminPageRequest,
): Promise<AdminBookPage> {
  const { data } = await apiClient.put<AdminBookPage>(
    `${pagesUrl(bookId, editionId)}/${encodeURIComponent(pageId)}`,
    request,
  );
  return data;
}

export async function deleteAdminPage(bookId: string, editionId: string, pageId: string): Promise<void> {
  await apiClient.delete(`${pagesUrl(bookId, editionId)}/${encodeURIComponent(pageId)}`);
}

export async function reorderAdminPages(
  bookId: string,
  editionId: string,
  pageIds: string[],
): Promise<AdminBookPage[]> {
  const { data } = await apiClient.put<AdminBookPage[]>(`${pagesUrl(bookId, editionId)}/reorder`, { pageIds });
  return data;
}

export async function previewPageImport(
  bookId: string,
  editionId: string,
  request: PageImportRequest,
): Promise<PageImportResult> {
  const { data } = await apiClient.post<PageImportResult>(
    `${pagesUrl(bookId, editionId)}/import/preview`,
    request,
  );
  return data;
}

export async function importAdminPages(
  bookId: string,
  editionId: string,
  request: PageImportRequest,
): Promise<PageImportResult> {
  const { data } = await apiClient.post<PageImportResult>(
    `${pagesUrl(bookId, editionId)}/import`,
    request,
  );
  return data;
}

export async function getAdminLanguages(): Promise<AdminLanguage[]> {
  const { data } = await apiClient.get<AdminLanguage[]>("/api/admin/languages");
  return data;
}

export async function updateAdminLanguage(
  code: string,
  enabled: boolean,
  direction: "LTR" | "RTL",
): Promise<AdminLanguage> {
  const { data } = await apiClient.put<AdminLanguage>(
    `/api/admin/languages/${encodeURIComponent(code)}`,
    { enabled, direction },
  );
  return data;
}

export async function getAdminAuditLog(
  search: string,
  page: number,
  size: number,
): Promise<PageResponse<AdminAuditEntry>> {
  const { data } = await apiClient.get<PageResponse<AdminAuditEntry>>("/api/admin/audit-log", {
    params: { search: search || undefined, page, size },
  });
  return data;
}
