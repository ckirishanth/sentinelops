package com.krishlabs.sentinelops.dto.order;

import java.math.BigDecimal;
import java.time.Instant;

public record OrderSnapshot(
        boolean found,
        String orderNumber,
        String customerEmail,
        BigDecimal totalAmountEur,
        String paymentStatus,
        String shippingStatus,
        Instant orderedAt
) {}
