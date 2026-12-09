package com.krishlabs.sentinelops.dto.ai;

import com.fasterxml.jackson.annotation.JsonIgnore;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

public record TriageAnalysis(
        String orderNumber,
        String shipmentNumber,
        Category category,
        Severity severity,
        BigDecimal requestedAmountEur,
        String summary,
        List<String> recommendedActions
) {
    public TriageAnalysis {
        orderNumber = clean(orderNumber);
        shipmentNumber = clean(shipmentNumber);
        summary = clean(summary);
        requestedAmountEur = requestedAmountEur != null ? requestedAmountEur : BigDecimal.ZERO;
        recommendedActions = recommendedActions != null
                ? recommendedActions.stream()
                        .filter(Objects::nonNull)
                        .map(String::trim)
                        .filter(action -> !action.isEmpty())
                        .toList()
                : List.of();
    }

    private static String clean(String value) {
        return (value == null || value.isBlank() || "null".equalsIgnoreCase(value.trim()))
                ? null : value.trim();
    }

    @JsonIgnore
    public boolean isFinancialClaim() {
        return category == Category.REFUND_REQUEST || category == Category.DUPLICATE_CHARGE;
    }

    public enum Category { DUPLICATE_CHARGE, REFUND_REQUEST, SHIPPING_DELAY, PAYMENT_FAILURE, GENERAL_INQUIRY }
    public enum Severity { LOW, MEDIUM, HIGH, CRITICAL }
}