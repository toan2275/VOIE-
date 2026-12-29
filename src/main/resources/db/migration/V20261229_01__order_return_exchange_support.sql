-- Support post-order return/exchange tracking and preserve previous order context across reopened conversation rounds
ALTER TABLE draft_orders ADD COLUMN order_type VARCHAR(30) NOT NULL DEFAULT 'STANDARD';
ALTER TABLE draft_orders ADD COLUMN exchange_from_order_id CHAR(36) NULL;
ALTER TABLE draft_orders ADD COLUMN exchange_from_order_code VARCHAR(32) NULL;
ALTER TABLE draft_orders ADD COLUMN return_reason VARCHAR(500) NULL;
CREATE INDEX idx_draft_orders_exchange_from ON draft_orders (exchange_from_order_id);

ALTER TABLE conversations ADD COLUMN previous_draft_order_id CHAR(36) NULL;
CREATE INDEX idx_conversations_previous_order ON conversations (previous_draft_order_id);

