import { beforeEach, describe, expect, it, vi } from "vitest";
import { apiClient } from "../api/client";
import { getStudentQuizForBook } from "../api/quizApi";

vi.mock("../api/client", () => ({
  apiClient: { get: vi.fn() },
}));

describe("getStudentQuizForBook", () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it("treats a missing quiz as an expected empty result", async () => {
    vi.mocked(apiClient.get).mockImplementation(() => Promise.reject({
      isAxiosError: true,
      response: { status: 404, data: { code: "QUIZ_NOT_FOUND" } },
    }));

    await expect(getStudentQuizForBook("book-1", "assignment-1")).resolves.toBeNull();
  });

  it("does not suppress missing assignment access errors", async () => {
    const error = {
      isAxiosError: true,
      response: { status: 404, data: { code: "QUIZ_ASSIGNMENT_NOT_FOUND" } },
    };
    vi.mocked(apiClient.get).mockImplementation(() => Promise.reject(error));

    await expect(getStudentQuizForBook("book-1", "assignment-1")).rejects.toBe(error);
  });
});
