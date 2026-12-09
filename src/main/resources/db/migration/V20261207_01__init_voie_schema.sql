-- VOIE Schema Initialization (compatible with MySQL 8 and H2 MODE=MySQL)

CREATE TABLE accounts
(
    id         CHAR(36)     PRIMARY KEY,
    username   VARCHAR(50)  NOT NULL UNIQUE,
    password   VARCHAR(100) NOT NULL,
    status     VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_by VARCHAR(50),
    updated_by VARCHAR(50)
);

CREATE TABLE roles
(
    id          CHAR(36)     PRIMARY KEY,
    code        VARCHAR(50)  NOT NULL UNIQUE,
    name        VARCHAR(50)  NOT NULL UNIQUE,
    description VARCHAR(255),
    is_default  BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at  TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at  TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_by  VARCHAR(50),
    updated_by  VARCHAR(50)
);

CREATE TABLE account_roles
(
    account_id CHAR(36) NOT NULL,
    role_id    CHAR(36) NOT NULL,
    PRIMARY KEY (account_id, role_id),
    CONSTRAINT fk_account_roles_account FOREIGN KEY (account_id) REFERENCES accounts (id) ON DELETE CASCADE,
    CONSTRAINT fk_account_roles_role FOREIGN KEY (role_id) REFERENCES roles (id) ON DELETE CASCADE
);

CREATE TABLE permissions
(
    id          CHAR(36)     PRIMARY KEY,
    code        VARCHAR(100) NOT NULL UNIQUE,
    name        VARCHAR(100) NOT NULL UNIQUE,
    resource    VARCHAR(50)  NOT NULL,
    action      VARCHAR(20)  NOT NULL,
    description VARCHAR(255),
    created_at  TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at  TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_by  VARCHAR(50),
    updated_by  VARCHAR(50)
);

CREATE TABLE role_permissions
(
    role_id       CHAR(36) NOT NULL,
    permission_id CHAR(36) NOT NULL,
    PRIMARY KEY (role_id, permission_id),
    CONSTRAINT fk_role_permissions_role FOREIGN KEY (role_id) REFERENCES roles (id) ON DELETE CASCADE,
    CONSTRAINT fk_role_permissions_permission FOREIGN KEY (permission_id) REFERENCES permissions (id) ON DELETE CASCADE
);

CREATE TABLE user_profiles
(
    id           CHAR(36)     PRIMARY KEY,
    account_id   CHAR(36)     NOT NULL UNIQUE,
    first_name   VARCHAR(50),
    last_name    VARCHAR(50),
    email        VARCHAR(100) NOT NULL UNIQUE,
    phone_number VARCHAR(15),
    address      VARCHAR(255),
    created_at   TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at   TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_by   VARCHAR(50),
    updated_by   VARCHAR(50),
    CONSTRAINT fk_user_profiles_account FOREIGN KEY (account_id) REFERENCES accounts (id) ON DELETE CASCADE
);

CREATE TABLE categories
(
    id            CHAR(36)     PRIMARY KEY,
    category_code VARCHAR(20)  NOT NULL UNIQUE,
    category_name VARCHAR(100) NOT NULL,
    aliases_json  VARCHAR(2000),
    created_at    TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at    TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_by    VARCHAR(50),
    updated_by    VARCHAR(50)
);

CREATE TABLE products
(
    id           CHAR(36)     PRIMARY KEY,
    sku          VARCHAR(20)  NOT NULL UNIQUE,
    category_id  CHAR(36)     NOT NULL,
    name         VARCHAR(150) NOT NULL,
    aliases_json VARCHAR(2000),
    is_active    BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at   TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at   TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_by   VARCHAR(50),
    updated_by   VARCHAR(50),
    CONSTRAINT fk_products_category FOREIGN KEY (category_id) REFERENCES categories (id)
);

CREATE INDEX idx_products_category ON products (category_id);

CREATE TABLE catalog_colors
(
    id               CHAR(36)     PRIMARY KEY,
    code             VARCHAR(30)  NOT NULL UNIQUE,
    name             VARCHAR(100) NOT NULL,
    aliases_json     VARCHAR(2000),
    is_ambiguous     BOOLEAN      NOT NULL DEFAULT FALSE,
    ambiguous_reason VARCHAR(255),
    created_at       TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at       TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_by       VARCHAR(50),
    updated_by       VARCHAR(50)
);

CREATE TABLE catalog_sizes
(
    id               CHAR(36)     PRIMARY KEY,
    code             VARCHAR(30)  NOT NULL UNIQUE,
    aliases_json     VARCHAR(1000),
    is_ambiguous     BOOLEAN      NOT NULL DEFAULT FALSE,
    ambiguous_reason VARCHAR(255),
    created_at       TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at       TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_by       VARCHAR(50),
    updated_by       VARCHAR(50)
);

CREATE TABLE draft_orders
(
    id                  CHAR(36)      PRIMARY KEY,
    order_code          VARCHAR(32)   NOT NULL UNIQUE,
    raw_message         VARCHAR(4000) NOT NULL,
    customer_name       VARCHAR(100),
    phone               VARCHAR(30),
    shipping_address    VARCHAR(500),
    delivery_time       VARCHAR(120),
    price_note          VARCHAR(100),
    order_note          VARCHAR(1000),
    status              VARCHAR(30)   NOT NULL DEFAULT 'PENDING_REVIEW',
    extraction_engine   VARCHAR(50),
    needs_manual_review BOOLEAN       NOT NULL DEFAULT TRUE,
    reviewed_by         VARCHAR(50),
    reviewed_at         TIMESTAMP(6),
    version             BIGINT        NOT NULL DEFAULT 0,
    created_at          TIMESTAMP(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at          TIMESTAMP(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_by          VARCHAR(50),
    updated_by          VARCHAR(50)
);

CREATE INDEX idx_draft_orders_status ON draft_orders (status);
CREATE INDEX idx_draft_orders_created_at ON draft_orders (created_at);

CREATE TABLE draft_order_items
(
    id               CHAR(36)     PRIMARY KEY,
    draft_order_id   CHAR(36)     NOT NULL,
    sku              VARCHAR(20),
    category_code    VARCHAR(20),
    raw_product_text VARCHAR(255) NOT NULL,
    quantity         INT,
    quantity_status  VARCHAR(30)  NOT NULL,
    color            VARCHAR(50),
    size             VARCHAR(20),
    sku_status       VARCHAR(30)  NOT NULL,
    created_at       TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at       TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_by       VARCHAR(50),
    updated_by       VARCHAR(50),
    CONSTRAINT fk_order_items_order FOREIGN KEY (draft_order_id) REFERENCES draft_orders (id) ON DELETE CASCADE
);

CREATE INDEX idx_order_items_order_id ON draft_order_items (draft_order_id);

CREATE TABLE order_evidence_spans
(
    id             CHAR(36)     PRIMARY KEY,
    draft_order_id CHAR(36)     NOT NULL,
    label          VARCHAR(30)  NOT NULL,
    start_offset   INT          NOT NULL,
    end_offset     INT          NOT NULL,
    span_text      VARCHAR(500) NOT NULL,
    confidence     DOUBLE PRECISION,
    created_at     TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at     TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_by     VARCHAR(50),
    updated_by     VARCHAR(50),
    CONSTRAINT fk_evidence_spans_order FOREIGN KEY (draft_order_id) REFERENCES draft_orders (id) ON DELETE CASCADE
);

CREATE INDEX idx_evidence_spans_order_id ON order_evidence_spans (draft_order_id);
