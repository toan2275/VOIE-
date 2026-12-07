-- Sale Posts & AI Comment Auto-Reply Schema (compatible with MySQL 8 and H2 MODE=MySQL)

CREATE TABLE sale_posts
(
    id                        CHAR(36)      PRIMARY KEY,
    post_code                 VARCHAR(32)   NOT NULL UNIQUE,
    external_post_id          VARCHAR(100)  UNIQUE,
    platform                  VARCHAR(30)   NOT NULL DEFAULT 'INTERNAL',
    product_id                CHAR(36),
    title                     VARCHAR(200)  NOT NULL,
    content                   VARCHAR(4000) NOT NULL,
    price_vnd                 INT,
    auto_reply_enabled        BOOLEAN       NOT NULL DEFAULT TRUE,
    auto_create_order_enabled BOOLEAN       NOT NULL DEFAULT TRUE,
    status                    VARCHAR(20)   NOT NULL DEFAULT 'PUBLISHED',
    created_at                TIMESTAMP(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at                TIMESTAMP(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_by                VARCHAR(50),
    updated_by                VARCHAR(50),
    CONSTRAINT fk_sale_posts_product FOREIGN KEY (product_id) REFERENCES products (id) ON DELETE SET NULL
);

CREATE INDEX idx_sale_posts_status ON sale_posts (status);
CREATE INDEX idx_sale_posts_product_id ON sale_posts (product_id);

CREATE TABLE post_comments
(
    id                     CHAR(36)      PRIMARY KEY,
    sale_post_id           CHAR(36)      NOT NULL,
    parent_comment_id      CHAR(36),
    draft_order_id         CHAR(36),
    external_comment_id    VARCHAR(100)  UNIQUE,
    platform               VARCHAR(30)   NOT NULL DEFAULT 'INTERNAL',
    author_name            VARCHAR(100)  NOT NULL,
    author_external_id     VARCHAR(100),
    comment_text           VARCHAR(4000) NOT NULL,
    intent                 VARCHAR(40)   NOT NULL,
    reply_status           VARCHAR(30)   NOT NULL DEFAULT 'PENDING',
    ai_reply_text          VARCHAR(2000),
    ai_provider_used       VARCHAR(40),
    ai_confidence_note     VARCHAR(500),
    extracted_summary_json VARCHAR(4000),
    fb_reply_comment_id    VARCHAR(100),
    replied_at             TIMESTAMP(6),
    created_at             TIMESTAMP(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at             TIMESTAMP(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_by             VARCHAR(50),
    updated_by             VARCHAR(50),
    CONSTRAINT fk_post_comments_post FOREIGN KEY (sale_post_id) REFERENCES sale_posts (id) ON DELETE CASCADE,
    CONSTRAINT fk_post_comments_parent FOREIGN KEY (parent_comment_id) REFERENCES post_comments (id) ON DELETE CASCADE,
    CONSTRAINT fk_post_comments_draft_order FOREIGN KEY (draft_order_id) REFERENCES draft_orders (id) ON DELETE SET NULL
);

CREATE INDEX idx_post_comments_post_id ON post_comments (sale_post_id);
CREATE INDEX idx_post_comments_parent_id ON post_comments (parent_comment_id);
CREATE INDEX idx_post_comments_draft_order_id ON post_comments (draft_order_id);
CREATE INDEX idx_post_comments_reply_status ON post_comments (reply_status);

-- Permissions for Sale Posts & AI Comment Auto-Reply
INSERT INTO permissions (id, code, name, resource, action, description, created_by, updated_by)
VALUES ('11000000-0000-0000-0000-000000000009', 'PERM_POST_READ', 'Post Read', 'POST', 'READ', 'Xem danh sách bài đăng bán áo và bình luận AI trả lời', 'system', 'system'),
       ('11000000-0000-0000-0000-000000000010', 'PERM_POST_WRITE', 'Post Write', 'POST', 'WRITE', 'Tạo, cập nhật bài đăng bán áo và bật tắt auto-reply', 'system', 'system'),
       ('11000000-0000-0000-0000-000000000011', 'PERM_COMMENT_WRITE', 'Comment Write', 'COMMENT', 'WRITE', 'Duyệt, chỉnh sửa hoặc tái tạo câu trả lời AI cho bình luận', 'system', 'system');

-- ADMIN gets all 3 new permissions
INSERT INTO role_permissions (role_id, permission_id)
VALUES ('10000000-0000-0000-0000-000000000001', '11000000-0000-0000-0000-000000000009'),
       ('10000000-0000-0000-0000-000000000001', '11000000-0000-0000-0000-000000000010'),
       ('10000000-0000-0000-0000-000000000001', '11000000-0000-0000-0000-000000000011');

-- USER (staff operator) gets read + comment reply management permissions
INSERT INTO role_permissions (role_id, permission_id)
VALUES ('10000000-0000-0000-0000-000000000002', '11000000-0000-0000-0000-000000000009'),
       ('10000000-0000-0000-0000-000000000002', '11000000-0000-0000-0000-000000000011');

-- Sample Shirt Sale Posts linked to seeded VOIE SKUs
INSERT INTO sale_posts (id, post_code, external_post_id, platform, product_id, title, content, price_vnd,
                        auto_reply_enabled, auto_create_order_enabled, status, created_by, updated_by)
VALUES ('60000000-0000-0000-0000-000000000001', 'POST-AT01', 'fb_post_voie_at01', 'MULTI_CHANNEL',
        '30000000-0000-0000-0000-000000000001',
        'Áo thun cổ tròn basic Cotton 100% — 159k/áo',
        'Chất liệu cotton 2 chiều 250gsm thoáng mát, không xù lông. Đủ màu: Đen, Trắng, Xám, Be, Xanh navy. Size: S, M, L, XL, XXL. Giá 159k/cái, freeship toàn quốc khi mua từ 2 áo.',
        159000, TRUE, TRUE, 'PUBLISHED', 'system', 'system'),
       ('60000000-0000-0000-0000-000000000002', 'POST-HD01', NULL, 'INTERNAL',
        '30000000-0000-0000-0000-000000000011',
        'Áo hoodie nỉ bông có mũ form rộng — 320k/áo',
        'Nỉ bông dày dặn giữ ấm tốt, mũ 2 lớp đứng form. Màu sẵn: Đen, Xám, Be, Xanh rêu, Nâu. Size: M, L, XL, XXL. Giá 320k, nhận ship nội thành trong ngày và COD toàn quốc.',
        320000, TRUE, TRUE, 'PUBLISHED', 'system', 'system'),
       ('60000000-0000-0000-0000-000000000003', 'POST-SM01', NULL, 'INTERNAL',
        '30000000-0000-0000-0000-000000000005',
        'Áo sơ mi tay dài công sở ít nhăn — 269k/áo',
        'Vải kate lụa mềm mịn, form đứng lịch sự đi làm hay đi học đều hợp. Màu: Trắng, Đen, Xanh dương, Xanh navy. Size: S, M, L, XL. Giá 269k/áo.',
        269000, TRUE, TRUE, 'PUBLISHED', 'system', 'system');
