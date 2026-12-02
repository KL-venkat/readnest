import { apiClient } from "./client";
import type { BookFilters, BookPage, BookSummary, PageResponse } from "../types/api";

export interface LibraryRequest {
  lang: string;
  level?: string;
  genre?: string;
  q?: string;
  page?: number;
  size?: number;
}

export async function getLibrary(request: LibraryRequest): Promise<PageResponse<BookSummary>> {
  const { data } = await apiClient.get<PageResponse<BookSummary>>("/api/books", { params: request });
  return data;
}

export async function getBook(bookId: string, language?: string): Promise<BookSummary> {
  const { data } = await apiClient.get<BookSummary>(`/api/books/${encodeURIComponent(bookId)}`, {
    params: language ? { lang: language } : undefined,
  });
  return data;
}

export async function getBookEditions(bookId: string): Promise<BookSummary[]> {
  const { data } = await apiClient.get<BookSummary[]>(
    `/api/books/${encodeURIComponent(bookId)}/editions`,
  );
  return data;
}

export async function getBookPage(
  bookId: string,
  editionId: string,
  pageNumber: number,
): Promise<BookPage> {
  const { data } = await apiClient.get<BookPage>(
    `/api/books/${encodeURIComponent(bookId)}/editions/${encodeURIComponent(editionId)}/pages/${pageNumber}`,
  );
  return data;
}

export async function getBookFilters(language: string): Promise<BookFilters> {
  const { data } = await apiClient.get<BookFilters>("/api/books/filters", { params: { lang: language } });
  return data;
}
