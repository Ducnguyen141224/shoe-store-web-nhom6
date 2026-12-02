-- Real-time customer-to-store support chat conversations and messages.
CREATE TABLE IF NOT EXISTS support_conversations (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  customer_id BIGINT UNSIGNED NOT NULL,
  last_message_preview VARCHAR(240) NULL,
  last_sender_role VARCHAR(16) NULL,
  last_message_at DATETIME(6) NULL,
  unread_for_admin INT NOT NULL DEFAULT 0,
  unread_for_customer INT NOT NULL DEFAULT 0,
  created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  UNIQUE KEY uq_support_conv_customer (customer_id),
  KEY ix_support_conv_last_msg (last_message_at, id),
  KEY ix_support_conv_admin_unread (unread_for_admin, last_message_at),
  CONSTRAINT fk_support_conv_customer FOREIGN KEY (customer_id) REFERENCES users(id) ON DELETE CASCADE,
  CONSTRAINT ck_support_conv_sender_role CHECK (last_sender_role IS NULL OR last_sender_role IN ('CUSTOMER', 'ADMIN')),
  CONSTRAINT ck_support_conv_unread CHECK (unread_for_admin >= 0 AND unread_for_customer >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS support_messages (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  conversation_id BIGINT UNSIGNED NOT NULL,
  sender_id BIGINT UNSIGNED NOT NULL,
  sender_role VARCHAR(16) NOT NULL,
  content VARCHAR(2000) NOT NULL,
  product_id BIGINT UNSIGNED NULL,
  product_name VARCHAR(200) NULL,
  product_slug VARCHAR(180) NULL,
  product_price DECIMAL(19,0) NULL,
  product_image_url VARCHAR(500) NULL,
  created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  read_at DATETIME(6) NULL,
  KEY ix_support_msg_conv_id (conversation_id, id),
  KEY ix_support_msg_conv_unread (conversation_id, sender_role, read_at),
  CONSTRAINT fk_support_msg_conversation FOREIGN KEY (conversation_id) REFERENCES support_conversations(id) ON DELETE CASCADE,
  CONSTRAINT fk_support_msg_sender FOREIGN KEY (sender_id) REFERENCES users(id) ON DELETE RESTRICT,
  CONSTRAINT fk_support_msg_product FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE SET NULL,
  CONSTRAINT ck_support_msg_sender_role CHECK (sender_role IN ('CUSTOMER', 'ADMIN'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
