-- Run once in HeidiSQL against the existing SOLEVA database before starting
-- the backend version that requires registration OTP. Does not touch users.
USE soleva;
CREATE TABLE IF NOT EXISTS registration_challenges (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  full_name VARCHAR(160) NOT NULL,
  email VARCHAR(254) NOT NULL,
  normalized_email VARCHAR(254) NOT NULL,
  phone VARCHAR(30) NOT NULL,
  password_hash VARCHAR(255) NOT NULL,
  encrypted_code LONGTEXT NOT NULL,
  expires_at DATETIME(6) NOT NULL,
  last_sent_at DATETIME(6) NOT NULL,
  send_window_started_at DATETIME(6) NOT NULL,
  send_count INT UNSIGNED NOT NULL DEFAULT 1,
  attempts INT UNSIGNED NOT NULL DEFAULT 0,
  created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (id),
  UNIQUE KEY uq_registration_email (normalized_email)
) ENGINE=InnoDB;
