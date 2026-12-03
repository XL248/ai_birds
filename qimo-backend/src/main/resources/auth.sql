CREATE TABLE IF NOT EXISTS auth_session (
  session_id      VARCHAR(36) NOT NULL,
  user_id         INT UNSIGNED NOT NULL,
  client_ip       VARCHAR(45) NULL,
  user_agent      VARCHAR(255) NULL,
  created_at      TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  last_seen_at    TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  expires_at      TIMESTAMP NOT NULL,
  revoked_at      TIMESTAMP NULL,
  PRIMARY KEY (session_id),
  KEY idx_auth_session_user_active (user_id, revoked_at, expires_at),
  CONSTRAINT fk_auth_session_user FOREIGN KEY (user_id)
    REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS auth_security_event (
  id          BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  user_id     INT UNSIGNED NULL,
  event_type  VARCHAR(40) NOT NULL,
  description VARCHAR(255) NOT NULL,
  client_ip   VARCHAR(45) NULL,
  user_agent  VARCHAR(255) NULL,
  created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_auth_security_event_user_time (user_id, created_at),
  CONSTRAINT fk_auth_security_event_user FOREIGN KEY (user_id)
    REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
