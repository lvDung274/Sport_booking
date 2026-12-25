package com.sportbooking.court.dto;

import java.util.List;
import java.util.Map;

public record BulkResponse(String message, int successCount, int failCount,
        List<Map<String, Object>> success, List<Map<String, Object>> failed) {

    public static BulkResponse of(String message, List<Map<String, Object>> success, List<Map<String, Object>> failed) {
        return new BulkResponse(message, success.size(), failed.size(), success, failed);
    }
}
