-- Isolate each order cycle per conversation round (Compatible with MySQL 8.0 and H2 MODE=MySQL)
ALTER TABLE conversations ADD COLUMN current_order_round INT NOT NULL DEFAULT 1;
ALTER TABLE conversation_messages ADD COLUMN order_round INT NOT NULL DEFAULT 1;

-- 1. Close active conversations still linked to CONFIRMED/REJECTED/CANCELLED orders when no newer customer message arrived after order review
UPDATE conversations
SET status = 'CLOSED',
    unread_count = 0,
    updated_at = CURRENT_TIMESTAMP(6)
WHERE status <> 'CLOSED'
  AND EXISTS (
      SELECT 1
      FROM draft_orders d
      WHERE d.id = conversations.linked_draft_order_id
        AND d.status IN ('CONFIRMED', 'REJECTED', 'CANCELLED')
  )
  AND NOT EXISTS (
      SELECT 1
      FROM conversation_messages m
      JOIN draft_orders d2 ON d2.id = conversations.linked_draft_order_id
      WHERE m.conversation_id = conversations.id
        AND m.sender_type = 'CUSTOMER'
        AND m.sent_at > COALESCE(d2.reviewed_at, d2.cancelled_at, d2.created_at)
  );

-- 2. Move messages sent after a terminal order (CONFIRMED/REJECTED/CANCELLED) into order_round = 2
UPDATE conversation_messages
SET order_round = 2
WHERE EXISTS (
    SELECT 1
    FROM conversations c
    JOIN draft_orders d ON d.id = c.linked_draft_order_id
    WHERE c.id = conversation_messages.conversation_id
      AND d.status IN ('CONFIRMED', 'REJECTED', 'CANCELLED')
      AND conversation_messages.sent_at > COALESCE(d.reviewed_at, d.cancelled_at, d.created_at)
);

-- 3. Advance reopened conversations to round 2 and detach the completed/cancelled prior order
UPDATE conversations
SET current_order_round = 2,
    linked_draft_order_id = NULL,
    ai_summary = NULL,
    ai_last_intent = NULL,
    ai_suggested_reply = NULL,
    last_extracted_json = NULL,
    updated_at = CURRENT_TIMESTAMP(6)
WHERE EXISTS (
    SELECT 1
    FROM draft_orders d
    WHERE d.id = conversations.linked_draft_order_id
      AND d.status IN ('CONFIRMED', 'REJECTED', 'CANCELLED')
)
  AND EXISTS (
    SELECT 1
    FROM conversation_messages m
    WHERE m.conversation_id = conversations.id
      AND m.order_round = 2
);
