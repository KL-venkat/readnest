package com.readnest.admin.dto;

import java.util.List;

public record PageImportResultResponse(
        int validCount,
        int importedCount,
        boolean replacedExistingPages,
        List<PageImportErrorResponse> errors
) {
}
