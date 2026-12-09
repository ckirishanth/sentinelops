package com.krishlabs.sentinelops.repository;

import com.krishlabs.sentinelops.domain.SupportTicket;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.Optional;

public interface SupportTicketRepository extends JpaRepository<SupportTicket, Long> {

    @Query("""
            SELECT t FROM SupportTicket t
            WHERE t.orderNumber = :orderNumber
              AND COALESCE(t.shipmentNumber, 'ORDER_LEVEL') = :claimScope
              AND t.category IN :categories
              AND t.approvalStatus <> :excludedStatus
            """)
    Optional<SupportTicket> findExistingFinancialClaim(
            @Param("orderNumber") String orderNumber,
            @Param("claimScope") String claimScope,
            @Param("categories") Collection<String> categories,
            @Param("excludedStatus") SupportTicket.ApprovalStatus excludedStatus
    );
}
