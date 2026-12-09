package com.krishlabs.sentinelops.tool;

import com.krishlabs.sentinelops.dto.order.OrderSnapshot;
import com.krishlabs.sentinelops.repository.OrderRepository;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

@Slf4j
@AllArgsConstructor
@Service
public class OrderTools {
    private final OrderRepository orderRepository;

    @Tool(description = "Look up an order by its orderNumber (e.g. ORD-1002) to verify its payment status, shipping status, and total EUR amount.")
    public OrderSnapshot getOrderByNumber(@ToolParam(description = "The exact order ID such as ORD-1001") String orderId) {
        if (orderId == null || orderId.isBlank()) {
            log.info("AI Tool invoked -> getOrderByNumber with blank orderId");
            return new OrderSnapshot(false, null, null, BigDecimal.ZERO, "NOT_FOUND", "NOT_FOUND", null);
        }

        String normalizedOrderId = orderId.trim().toUpperCase();
        log.info("AI Tool invoked -> getOrderByNumber(orderNumber={})", normalizedOrderId);

        OrderSnapshot snapshot = orderRepository
                .findByOrderNumber(normalizedOrderId)
                .map(o -> new OrderSnapshot(
                        true,
                        o.getOrderNumber(),
                        o.getCustomerEmail(),
                        o.getTotalAmount(),
                        o.getPaymentStatus().name(),
                        o.getShippingStatus().name(),
                        o.getOrderedAt()
                ))
                .orElse(new OrderSnapshot(
                        false, normalizedOrderId, null,
                        BigDecimal.ZERO, "NOT_FOUND", "NOT_FOUND", null
                ));

        log.info("AI Tool result -> orderNumber={}, found={}", normalizedOrderId, snapshot.found());
        return snapshot;
    }
}
