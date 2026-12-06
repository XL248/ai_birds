CREATE TABLE IF NOT EXISTS sys_permission_package (
  id          INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  code        VARCHAR(50)  NOT NULL,
  name        VARCHAR(100) NOT NULL,
  description VARCHAR(500) NOT NULL DEFAULT '',
  status      VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
  sort_order  INT          NOT NULL DEFAULT 0,
  created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_permission_package_code (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS sys_permission_package_item (
  package_id    INT UNSIGNED NOT NULL,
  permission_id INT UNSIGNED NOT NULL,
  PRIMARY KEY (package_id, permission_id),
  CONSTRAINT fk_package_item_package FOREIGN KEY (package_id)
    REFERENCES sys_permission_package(id) ON DELETE CASCADE,
  CONSTRAINT fk_package_item_permission FOREIGN KEY (permission_id)
    REFERENCES sys_permission(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS sys_permission_dependency (
  permission_id          INT UNSIGNED NOT NULL,
  required_permission_id INT UNSIGNED NOT NULL,
  PRIMARY KEY (permission_id, required_permission_id),
  CONSTRAINT fk_permission_dependency_permission FOREIGN KEY (permission_id)
    REFERENCES sys_permission(id) ON DELETE CASCADE,
  CONSTRAINT fk_permission_dependency_required FOREIGN KEY (required_permission_id)
    REFERENCES sys_permission(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS sys_department (
  id          INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  parent_id   INT UNSIGNED NULL,
  code        VARCHAR(50)  NOT NULL,
  name        VARCHAR(100) NOT NULL,
  leader_user_id INT UNSIGNED NULL,
  status      VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
  is_default  TINYINT(1)   NOT NULL DEFAULT 0,
  sort_order  INT          NOT NULL DEFAULT 0,
  created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_department_code (code),
  KEY idx_department_parent (parent_id),
  CONSTRAINT fk_department_parent FOREIGN KEY (parent_id)
    REFERENCES sys_department(id) ON DELETE SET NULL,
  CONSTRAINT fk_department_leader FOREIGN KEY (leader_user_id)
    REFERENCES users(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS sys_user_department (
  user_id       INT UNSIGNED NOT NULL,
  department_id INT UNSIGNED NOT NULL,
  created_at    TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (user_id, department_id),
  KEY idx_user_department_department (department_id),
  CONSTRAINT fk_user_department_user FOREIGN KEY (user_id)
    REFERENCES users(id) ON DELETE CASCADE,
  CONSTRAINT fk_user_department_department FOREIGN KEY (department_id)
    REFERENCES sys_department(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS sys_role_data_scope_dept (
  role_id       INT UNSIGNED NOT NULL,
  department_id INT UNSIGNED NOT NULL,
  PRIMARY KEY (role_id, department_id),
  CONSTRAINT fk_role_data_scope_role FOREIGN KEY (role_id)
    REFERENCES sys_role(id) ON DELETE CASCADE,
  CONSTRAINT fk_role_data_scope_department FOREIGN KEY (department_id)
    REFERENCES sys_department(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS sys_auth_audit_log (
  id            BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  operator_id   INT UNSIGNED NULL,
  operator_name VARCHAR(100) NULL,
  target_type   VARCHAR(30) NOT NULL,
  target_id     INT UNSIGNED NULL,
  action        VARCHAR(60) NOT NULL,
  before_value  TEXT NULL,
  after_value   TEXT NULL,
  client_ip     VARCHAR(64) NULL,
  created_at    TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_auth_audit_target (target_type, target_id),
  KEY idx_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT IGNORE INTO sys_department (
  parent_id, code, name, status, is_default, sort_order
) VALUES (
  NULL, 'BIRDWATCHERS', '观鸟社区', 'ACTIVE', 1, 10
);

INSERT IGNORE INTO sys_user_department (user_id, department_id)
SELECT u.id, d.id
FROM users u
JOIN sys_department d ON d.code = 'BIRDWATCHERS'
WHERE NOT EXISTS (
  SELECT 1 FROM sys_user_department existing WHERE existing.user_id = u.id
);

UPDATE sys_role SET data_scope = 'SELF' WHERE code = 'USER';
UPDATE sys_role SET data_scope = 'DEPT_AND_CHILD' WHERE code = 'ADMIN';
UPDATE sys_role SET data_scope = 'ALL' WHERE code = 'SUPER_ADMIN';

INSERT IGNORE INTO sys_permission_package (
  code, name, description, sort_order
) VALUES
  ('USER_BASIC', '用户基础包', '个人资料、观察和收藏的基础权限', 10),
  ('FIELD_OBSERVER', '野外观察包', '观察记录、收藏、评论和日记权限', 20),
  ('AI_IDENTIFIER', 'AI 识别包', '拍照识别和人工确认权限', 30),
  ('CATALOG_REVIEWER', '物种审核包', '后台入口和物种资料维护权限', 40),
  ('RBAC_MANAGER', '权限管理包', '后台入口和角色权限维护权限', 50);

INSERT IGNORE INTO sys_permission_package_item (package_id, permission_id)
SELECT pp.id, p.id
FROM sys_permission_package pp
JOIN sys_permission p ON p.code IN (
  'user.profile.read', 'user.profile.update', 'user.password.update'
) WHERE pp.code = 'USER_BASIC';

INSERT IGNORE INTO sys_permission_package_item (package_id, permission_id)
SELECT pp.id, p.id
FROM sys_permission_package pp
JOIN sys_permission p ON p.code IN (
  'social.checkin.read', 'social.checkin', 'social.favorite.read',
  'social.favorite', 'social.comment.create', 'social.diary.create',
  'social.achievements.read'
) WHERE pp.code = 'FIELD_OBSERVER';

INSERT IGNORE INTO sys_permission_package_item (package_id, permission_id)
SELECT pp.id, p.id
FROM sys_permission_package pp
JOIN sys_permission p ON p.code IN ('ai.identify', 'ai.chat')
WHERE pp.code = 'AI_IDENTIFIER';

INSERT IGNORE INTO sys_permission_package_item (package_id, permission_id)
SELECT pp.id, p.id
FROM sys_permission_package pp
JOIN sys_permission p ON p.code IN ('admin.console.access', 'bird.catalog.manage')
WHERE pp.code = 'CATALOG_REVIEWER';

INSERT IGNORE INTO sys_permission_package_item (package_id, permission_id)
SELECT pp.id, p.id
FROM sys_permission_package pp
JOIN sys_permission p ON p.code IN ('admin.console.access', 'admin.rbac.manage')
WHERE pp.code = 'RBAC_MANAGER';

INSERT IGNORE INTO sys_permission_dependency (permission_id, required_permission_id)
SELECT p.id, required.id
FROM sys_permission p
JOIN sys_permission required ON required.code = 'admin.console.access'
WHERE p.code IN ('admin.rbac.manage', 'bird.catalog.manage');

INSERT IGNORE INTO sys_permission_dependency (permission_id, required_permission_id)
SELECT p.id, required.id
FROM sys_permission p
JOIN sys_permission required ON required.code = 'user.profile.read'
WHERE p.code IN ('user.profile.update', 'user.password.update');

INSERT IGNORE INTO sys_permission_dependency (permission_id, required_permission_id)
SELECT p.id, required.id
FROM sys_permission p
JOIN sys_permission required ON required.code = 'social.checkin.read'
WHERE p.code = 'social.checkin';

INSERT IGNORE INTO sys_permission_dependency (permission_id, required_permission_id)
SELECT p.id, required.id
FROM sys_permission p
JOIN sys_permission required ON required.code = 'social.favorite.read'
WHERE p.code = 'social.favorite';
