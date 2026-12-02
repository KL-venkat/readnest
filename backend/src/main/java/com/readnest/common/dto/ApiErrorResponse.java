// Purpose: define the stable shape of API error responses.
package com.readnest.common.dto;

import java.time.Instant;
import java.util.Map;

public record ApiErrorResponse(
        Instant timestamp,
        String code,
        String message,
        String path,
        Map<String, String> details
) {
}
