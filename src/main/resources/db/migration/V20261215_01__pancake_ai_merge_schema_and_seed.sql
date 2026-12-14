-- Pancake AI Merge Schema Migration (Chat + LLM Assistant + M3 Extraction + Draft Orders)
-- Compatible with MySQL 8.0 and H2 MODE=MySQL
-- Pure schema & RBAC permission metadata (no demo operational records seeded)

-- 1. Enrich conversations table for merged Pancake AI Workspace (Inbox + LLM + M3)
ALTER TABLE conversations ADD COLUMN unread_count INT NOT NULL DEFAULT 0;
ALTER TABLE conversations ADD COLUMN last_message_preview VARCHAR(500);
ALTER TABLE conversations ADD COLUMN ai_summary VARCHAR(2000);
ALTER TABLE conversations ADD COLUMN ai_last_intent VARCHAR(50);
ALTER TABLE conversations ADD COLUMN ai_suggested_reply VARCHAR(2000);
ALTER TABLE conversations ADD COLUMN last_extracted_json VARCHAR(4000);

-- 2. Enrich conversation_messages for AI suggestion tracking and Webhook sync
ALTER TABLE conversation_messages ADD COLUMN external_message_id VARCHAR(120);
ALTER TABLE conversation_messages ADD COLUMN is_ai_suggested BOOLEAN NOT NULL DEFAULT FALSE;

-- 3. Enrich draft_orders and draft_order_items for price/variant snapshot and cancel workflow
ALTER TABLE draft_orders ADD COLUMN total_amount_vnd INT;
ALTER TABLE draft_orders ADD COLUMN cancel_reason VARCHAR(500);
ALTER TABLE draft_orders ADD COLUMN cancelled_by VARCHAR(50);
ALTER TABLE draft_orders ADD COLUMN cancelled_at TIMESTAMP(6);

ALTER TABLE draft_order_items ADD COLUMN variant_id CHAR(36);
ALTER TABLE draft_order_items ADD COLUMN unit_price_vnd INT;
ALTER TABLE draft_order_items
    ADD CONSTRAINT fk_order_items_variant FOREIGN KEY (variant_id) REFERENCES product_variants (id) ON DELETE SET NULL;

-- 4. Align RBAC permission description with M3-only + Pancake AI architecture
UPDATE permissions
SET description = 'Chạy trích xuất M3 Hybrid NER, chuẩn hóa LLM và trợ lý hội thoại Pancake AI',
    updated_by  = 'system'
WHERE code = 'PERM_ORDER_EXTRACT';
