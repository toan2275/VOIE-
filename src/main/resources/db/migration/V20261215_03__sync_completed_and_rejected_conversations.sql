-- Sync existing conversations whose linked draft order has already been CONFIRMED or REJECTED
-- so completed/rejected threads leave the active Pancake queue and move to CLOSED archive.
UPDATE conversations
SET status = 'CLOSED',
    unread_count = 0,
    updated_at = CURRENT_TIMESTAMP(6)
WHERE status <> 'CLOSED'
  AND EXISTS (
      SELECT 1
      FROM draft_orders d
      WHERE d.id = conversations.linked_draft_order_id
        AND d.status IN ('CONFIRMED', 'REJECTED')
  );
