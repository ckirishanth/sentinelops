CREATE TABLE orders (
                        id              BIGSERIAL PRIMARY KEY,
                        version         BIGINT NOT NULL DEFAULT 0,
                        order_number    VARCHAR(32) NOT NULL UNIQUE,
                        customer_email  VARCHAR(255) NOT NULL,
                        total_amount    NUMERIC(10, 2) NOT NULL,
                        currency        VARCHAR(3) NOT NULL DEFAULT 'EUR',
                        payment_status  VARCHAR(32) NOT NULL, -- PAID, DUPLICATE_CHARGE, FAILED, REFUNDED
                        shipping_status VARCHAR(32) NOT NULL, -- PROCESSING, SHIPPED, DELIVERED, DELAYED
                        ordered_at      TIMESTAMP WITH TIME ZONE NOT NULL,
                        created_at      TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
                        updated_at      TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_orders_customer_email ON orders(customer_email);
CREATE INDEX idx_orders_payment_status ON orders(payment_status);

CREATE TABLE support_tickets (
                                 id                      BIGSERIAL PRIMARY KEY,
                                 version                 BIGINT NOT NULL DEFAULT 0,
                                 order_number            VARCHAR(32) NOT NULL,
                                 shipment_number         VARCHAR(32),
                                 customer_message        TEXT NOT NULL,
                                 category                VARCHAR(64) NOT NULL,
                                 severity                VARCHAR(16) NOT NULL,
                                 approval_status         VARCHAR(32) NOT NULL, -- AUTO_APPROVED, PENDING_HUMAN_APPROVAL, APPROVED, REJECTED, CLOSED
                                 proposed_refund_amount  NUMERIC(10, 2) NOT NULL,
                                 ai_summary              TEXT NOT NULL,
                                 policy_citation         VARCHAR(255),
                                 reviewed_by             VARCHAR(100),
                                 reviewed_at             TIMESTAMP WITH TIME ZONE,
                                 created_at              TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
                                 updated_at              TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_support_tickets_order_number ON support_tickets(order_number);
CREATE INDEX idx_support_tickets_approval_status ON support_tickets(approval_status);

-- Enforces at most ONE non-rejected financial claim per (order, parcel/order-level)
-- even after a ticket is approved, while allowing separate split-parcel claims
CREATE UNIQUE INDEX uq_support_tickets_refund_claim
    ON support_tickets(order_number, COALESCE(shipment_number, 'ORDER_LEVEL'))
    WHERE category IN ('REFUND_REQUEST', 'DUPLICATE_CHARGE')
        AND approval_status != 'REJECTED';

INSERT INTO orders (order_number, customer_email, total_amount, currency, payment_status, shipping_status, ordered_at)
VALUES
    ('ORD-1001', 'anna.mueller@example.de', 49.99,  'EUR', 'PAID',             'DELIVERED',  NOW() - INTERVAL '5 days'),
    ('ORD-1002', 'lukas.weber@example.de',  240.00, 'EUR', 'DUPLICATE_CHARGE', 'SHIPPED',    NOW() - INTERVAL '2 days'),
    ('ORD-1003', 'sara.klein@example.de',   89.00,  'EUR', 'FAILED',           'PROCESSING', NOW() - INTERVAL '1 day'),
    ('ORD-1004', 'jonas.becker@example.de', 150.00, 'EUR', 'PAID',             'DELIVERED',  NOW() - INTERVAL '45 days');