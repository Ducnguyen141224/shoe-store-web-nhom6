UPDATE exchange_requests er
JOIN users u ON u.id = er.processed_by
JOIN roles r ON r.id = u.role_id
SET er.processed_by = (
    SELECT admin_pick.id FROM (
        SELECT MIN(u2.id) AS id
        FROM users u2
        JOIN roles r2 ON r2.id = u2.role_id
        WHERE r2.code = 'ADMIN' AND u2.normalized_email <> 'staff@soleva.test'
    ) admin_pick
)
WHERE r.code = 'STAFF' OR u.normalized_email = 'staff@soleva.test';

UPDATE after_sales_requests ar
JOIN users u ON u.id = ar.processed_by
JOIN roles r ON r.id = u.role_id
SET ar.processed_by = (
    SELECT admin_pick.id FROM (
        SELECT MIN(u2.id) AS id
        FROM users u2
        JOIN roles r2 ON r2.id = u2.role_id
        WHERE r2.code = 'ADMIN' AND u2.normalized_email <> 'staff@soleva.test'
    ) admin_pick
)
WHERE r.code = 'STAFF' OR u.normalized_email = 'staff@soleva.test';

UPDATE exchange_events ee
JOIN exchange_requests er ON er.id = ee.exchange_id
JOIN users u ON u.id = ee.actor_id
JOIN roles r ON r.id = u.role_id
SET ee.actor_id = COALESCE((
    SELECT admin_pick.id FROM (
        SELECT MIN(u2.id) AS id
        FROM users u2
        JOIN roles r2 ON r2.id = u2.role_id
        WHERE r2.code = 'ADMIN' AND u2.normalized_email <> 'staff@soleva.test'
    ) admin_pick
), er.user_id)
WHERE r.code = 'STAFF' OR u.normalized_email = 'staff@soleva.test';

UPDATE after_sales_events ae
JOIN after_sales_requests ar ON ar.id = ae.request_id
JOIN users u ON u.id = ae.actor_id
JOIN roles r ON r.id = u.role_id
SET ae.actor_id = COALESCE((
    SELECT admin_pick.id FROM (
        SELECT MIN(u2.id) AS id
        FROM users u2
        JOIN roles r2 ON r2.id = u2.role_id
        WHERE r2.code = 'ADMIN' AND u2.normalized_email <> 'staff@soleva.test'
    ) admin_pick
), ar.user_id)
WHERE r.code = 'STAFF' OR u.normalized_email = 'staff@soleva.test';

DELETE e FROM user_interaction_events e
JOIN users u ON u.id = e.user_id
JOIN roles r ON r.id = u.role_id
WHERE r.code = 'STAFF' OR u.normalized_email = 'staff@soleva.test';

DELETE c FROM assistant_conversations c
JOIN users u ON u.id = c.user_id
JOIN roles r ON r.id = u.role_id
WHERE r.code = 'STAFF' OR u.normalized_email = 'staff@soleva.test';

DELETE d FROM assistant_order_drafts d
JOIN users u ON u.id = d.user_id
JOIN roles r ON r.id = u.role_id
WHERE r.code = 'STAFF' OR u.normalized_email = 'staff@soleva.test';

DELETE a FROM assistant_chat_accounts a
JOIN users u ON u.id = a.user_id
JOIN roles r ON r.id = u.role_id
WHERE r.code = 'STAFF' OR u.normalized_email = 'staff@soleva.test';

DELETE h FROM assistant_history_outbox h
JOIN users u ON u.id = h.user_id
JOIN roles r ON r.id = u.role_id
WHERE r.code = 'STAFF' OR u.normalized_email = 'staff@soleva.test';

UPDATE users u
JOIN roles r ON r.id = u.role_id
JOIN roles cust ON cust.code = 'CUSTOMER'
SET u.role_id = cust.id,
    u.status = 'LOCKED',
    u.security_version = u.security_version + 1,
    u.version = u.version + 1
WHERE r.code = 'STAFF'
  AND (
      EXISTS (SELECT 1 FROM orders o WHERE o.user_id = u.id)
      OR EXISTS (SELECT 1 FROM order_requests oq WHERE oq.user_id = u.id)
      OR EXISTS (SELECT 1 FROM coupon_redemptions cr WHERE cr.user_id = u.id)
      OR EXISTS (SELECT 1 FROM reviews rv WHERE rv.user_id = u.id)
      OR EXISTS (SELECT 1 FROM exchange_requests ex WHERE ex.user_id = u.id)
      OR EXISTS (SELECT 1 FROM after_sales_requests asr WHERE asr.user_id = u.id)
  );

DELETE u FROM users u
JOIN roles r ON r.id = u.role_id
WHERE (r.code = 'STAFF' OR u.normalized_email = 'staff@soleva.test')
  AND NOT EXISTS (SELECT 1 FROM orders o WHERE o.user_id = u.id)
  AND NOT EXISTS (SELECT 1 FROM order_requests oq WHERE oq.user_id = u.id)
  AND NOT EXISTS (SELECT 1 FROM coupon_redemptions cr WHERE cr.user_id = u.id)
  AND NOT EXISTS (SELECT 1 FROM reviews rv WHERE rv.user_id = u.id)
  AND NOT EXISTS (SELECT 1 FROM exchange_requests ex WHERE ex.user_id = u.id)
  AND NOT EXISTS (SELECT 1 FROM after_sales_requests asr WHERE asr.user_id = u.id);

DELETE FROM roles WHERE code = 'STAFF';
