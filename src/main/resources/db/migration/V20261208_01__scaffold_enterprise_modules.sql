-- Enterprise Module Skeleton Tables (compatible with MySQL 8 and H2 MODE=MySQL)

CREATE TABLE channel_configs
(
    id              CHAR(36)     PRIMARY KEY,
    platform        VARCHAR(30)  NOT NULL,
    page_id         VARCHAR(100) NOT NULL UNIQUE,
    page_name       VARCHAR(150) NOT NULL,
    access_token    VARCHAR(500),
    verify_token    VARCHAR(150),
    webhook_enabled BOOLEAN      NOT NULL DEFAULT FALSE,
    status          VARCHAR(30)  NOT NULL DEFAULT 'DISCONNECTED',
    last_sync_at    TIMESTAMP(6),
    created_at      TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_by      VARCHAR(50),
    updated_by      VARCHAR(50)
);

CREATE TABLE product_variants
(
    id             CHAR(36)     PRIMARY KEY,
    product_id     CHAR(36)     NOT NULL,
    variant_sku    VARCHAR(50)  NOT NULL UNIQUE,
    color_code     VARCHAR(30)  NOT NULL,
    size_code      VARCHAR(20)  NOT NULL,
    price_vnd      INT          NOT NULL DEFAULT 0,
    stock_quantity INT          NOT NULL DEFAULT 0,
    image_url      VARCHAR(500),
    is_active      BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at     TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at     TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_by     VARCHAR(50),
    updated_by     VARCHAR(50),
    CONSTRAINT fk_variants_product FOREIGN KEY (product_id) REFERENCES products (id) ON DELETE CASCADE
);

CREATE INDEX idx_variants_product_id ON product_variants (product_id);

CREATE TABLE customers
(
    id              CHAR(36)     PRIMARY KEY,
    customer_code   VARCHAR(32)  NOT NULL UNIQUE,
    full_name       VARCHAR(120),
    phone           VARCHAR(30)  NOT NULL UNIQUE,
    email           VARCHAR(120),
    default_address VARCHAR(500),
    tier            VARCHAR(30)  NOT NULL DEFAULT 'STANDARD',
    total_orders    INT          NOT NULL DEFAULT 0,
    note            VARCHAR(1000),
    created_at      TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_by      VARCHAR(50),
    updated_by      VARCHAR(50)
);

CREATE TABLE conversations
(
    id                    CHAR(36)     PRIMARY KEY,
    channel               VARCHAR(30)  NOT NULL DEFAULT 'PANCAKE',
    external_thread_id    VARCHAR(120) UNIQUE,
    customer_id           CHAR(36),
    customer_name         VARCHAR(120) NOT NULL,
    status                VARCHAR(30)  NOT NULL DEFAULT 'OPEN',
    assigned_to           VARCHAR(50),
    linked_draft_order_id CHAR(36),
    last_message_at       TIMESTAMP(6),
    created_at            TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at            TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_by            VARCHAR(50),
    updated_by            VARCHAR(50),
    CONSTRAINT fk_conversations_customer FOREIGN KEY (customer_id) REFERENCES customers (id) ON DELETE SET NULL,
    CONSTRAINT fk_conversations_order FOREIGN KEY (linked_draft_order_id) REFERENCES draft_orders (id) ON DELETE SET NULL
);

CREATE INDEX idx_conversations_status ON conversations (status);

CREATE TABLE conversation_messages
(
    id              CHAR(36)      PRIMARY KEY,
    conversation_id CHAR(36)      NOT NULL,
    sender_type     VARCHAR(20)   NOT NULL,
    sender_name     VARCHAR(100),
    message_text    VARCHAR(4000) NOT NULL,
    intent          VARCHAR(40),
    sent_at         TIMESTAMP(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_at      TIMESTAMP(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      TIMESTAMP(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_by      VARCHAR(50),
    updated_by      VARCHAR(50),
    CONSTRAINT fk_conv_messages_conv FOREIGN KEY (conversation_id) REFERENCES conversations (id) ON DELETE CASCADE
);

CREATE INDEX idx_conv_messages_conv_id ON conversation_messages (conversation_id);

CREATE TABLE audit_logs
(
    id             CHAR(36)      PRIMARY KEY,
    actor_username VARCHAR(50)   NOT NULL,
    module_name    VARCHAR(50)   NOT NULL,
    action_name    VARCHAR(50)   NOT NULL,
    entity_type    VARCHAR(60)   NOT NULL,
    entity_id      VARCHAR(64),
    summary        VARCHAR(500)  NOT NULL,
    before_json    VARCHAR(4000),
    after_json     VARCHAR(4000),
    created_at     TIMESTAMP(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at     TIMESTAMP(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_by     VARCHAR(50),
    updated_by     VARCHAR(50)
);

CREATE INDEX idx_audit_logs_module ON audit_logs (module_name);
CREATE INDEX idx_audit_logs_actor ON audit_logs (actor_username);

CREATE TABLE hitl_feedbacks
(
    id                  CHAR(36)      PRIMARY KEY,
    draft_order_id      CHAR(36),
    raw_text            VARCHAR(4000) NOT NULL,
    engine_used         VARCHAR(50),
    predicted_json      VARCHAR(4000),
    corrected_json      VARCHAR(4000),
    corrected_fields    VARCHAR(500),
    reviewed_by         VARCHAR(50),
    exported_to_dataset BOOLEAN       NOT NULL DEFAULT FALSE,
    created_at          TIMESTAMP(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at          TIMESTAMP(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_by          VARCHAR(50),
    updated_by          VARCHAR(50),
    CONSTRAINT fk_hitl_feedback_order FOREIGN KEY (draft_order_id) REFERENCES draft_orders (id) ON DELETE SET NULL
);
