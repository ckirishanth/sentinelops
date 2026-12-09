package com.krishlabs.sentinelops.tool;

import com.krishlabs.sentinelops.domain.Order;
import com.krishlabs.sentinelops.dto.order.OrderSnapshot;
import com.krishlabs.sentinelops.repository.OrderRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderToolsTest {

    @Mock
    private OrderRepository orderRepository;

    @InjectMocks
    private OrderTools orderTools;

    @Test
    void getOrderByNumber_normalizesIdAndReturnsFoundSnapshot() {
        Order order = new Order();
        order.setOrderNumber("ORD-1001");
        order.setCustomerEmail("anna@example.de");
        order.setTotalAmount(new BigDecimal("49.99"));
        order.setCurrency("EUR");
        order.setPaymentStatus(Order.PaymentStatus.PAID);
        order.setShippingStatus(Order.ShippingStatus.DELIVERED);
        order.setOrderedAt(Instant.parse("2026-12-01T10:00:00Z"));

        when(orderRepository.findByOrderNumber("ORD-1001")).thenReturn(Optional.of(order));

        OrderSnapshot snapshot = orderTools.getOrderByNumber("  ord-1001 ");

        assertThat(snapshot.found()).isTrue();
        assertThat(snapshot.orderNumber()).isEqualTo("ORD-1001");
        assertThat(snapshot.totalAmountEur()).isEqualByComparingTo("49.99");
        assertThat(snapshot.paymentStatus()).isEqualTo("PAID");
        assertThat(snapshot.shippingStatus()).isEqualTo("DELIVERED");
    }

    @Test
    void getOrderByNumber_returnsNotFoundSnapshotForMissingOrder() {
        when(orderRepository.findByOrderNumber("ORD-9999")).thenReturn(Optional.empty());

        OrderSnapshot snapshot = orderTools.getOrderByNumber("ord-9999");

        assertThat(snapshot.found()).isFalse();
        assertThat(snapshot.orderNumber()).isEqualTo("ORD-9999");
        assertThat(snapshot.paymentStatus()).isEqualTo("NOT_FOUND");
        assertThat(snapshot.shippingStatus()).isEqualTo("NOT_FOUND");
        assertThat(snapshot.totalAmountEur()).isEqualByComparingTo("0.00");
    }

    @Test
    void getOrderByNumber_handlesNullAndBlankSafely() {
        assertThat(orderTools.getOrderByNumber(null).found()).isFalse();
        assertThat(orderTools.getOrderByNumber("   ").found()).isFalse();
        verifyNoInteractions(orderRepository);
    }
}
