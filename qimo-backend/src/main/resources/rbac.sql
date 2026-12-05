-- RBAC baseline. The application runs this idempotently at startup.
CREATE TABLE IF NOT EXISTS sys_role (
  id          INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  code        VARCHAR(50)  NOT NULL,
  name        VARCHAR(100) NOT NULL,
  description VARCHAR(500) DEFAULT '',
  built_in    TINYINT(1)   NOT NULL DEFAULT 0,
  root_role   TINYINT(1)   NOT NULL DEFAULT 0,
  default_role TINYINT(1)  NOT NULL DEFAULT 0,
  status      VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
  data_scope  VARCHAR(30)  NOT NULL DEFAULT 'SELF',
  created_at  TIMESTAMP    DEFAULT CURRENT_TIMESTAMP,
  updated_at  TIMESTAMP    DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_sys_role_code (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS sys_permission (
  id          INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  code        VARCHAR(100) NOT NULL,
  name        VARCHAR(100) NOT NULL,
  module      VARCHAR(100) NOT NULL,
  description VARCHAR(500) DEFAULT '',
  sort_order  INT          NOT NULL DEFAULT 0,
  built_in    TINYINT(1)   NOT NULL DEFAULT 0,
  status      VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
  risk_level  VARCHAR(20)  NOT NULL DEFAULT 'LOW',
  created_at  TIMESTAMP    DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_sys_permission_code (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS sys_user_role (
  user_id    INT UNSIGNED NOT NULL,
  role_id    INT UNSIGNED NOT NULL,
  created_at TIMESTAMP    DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (user_id, role_id),
  CONSTRAINT fk_sys_user_role_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
  CONSTRAINT fk_sys_user_role_role FOREIGN KEY (role_id) REFERENCES sys_role(id) ON DELETE CASCADE,
  KEY idx_sys_user_role_role (role_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS sys_role_permission (
  role_id       INT UNSIGNED NOT NULL,
  permission_id INT UNSIGNED NOT NULL,
  created_at    TIMESTAMP    DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (role_id, permission_id),
  CONSTRAINT fk_sys_role_permission_role FOREIGN KEY (role_id) REFERENCES sys_role(id) ON DELETE CASCADE,
  CONSTRAINT fk_sys_role_permission_permission FOREIGN KEY (permission_id) REFERENCES sys_permission(id) ON DELETE CASCADE,
  KEY idx_sys_role_permission_permission (permission_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO sys_role (code, name, description, built_in) VALUES
  ('USER', '普通用户', '浏览图鉴、记录观鸟并参与社区互动', 1),
  ('ADMIN', '管理员', '查看用户与业务数据，进入管理后台', 1),
  ('SUPER_ADMIN', '超级管理员', '拥有全部权限并负责角色与权限分配', 1)
ON DUPLICATE KEY UPDATE
  name = VALUES(name),
  description = VALUES(description),
  built_in = VALUES(built_in);

INSERT INTO sys_permission (code, name, module, description, sort_order) VALUES
  ('user.profile.read', '查看个人档案', '用户中心', '查看当前用户的个人资料', 10),
  ('user.profile.update', '修改个人资料', '用户中心', '修改公开昵称和个人简介', 20),
  ('user.password.update', '修改密码', '用户中心', '修改当前账号密码', 30),
  ('social.checkin.read', '查看观察记录', '观鸟记录', '查看自己的鸟类观察记录', 40),
  ('social.checkin', '管理观察记录', '观鸟记录', '保存或删除鸟类观察记录', 50),
  ('social.favorite.read', '查看收藏', '观鸟记录', '查看自己的收藏物种', 60),
  ('social.favorite', '管理收藏', '观鸟记录', '收藏或取消收藏鸟类', 70),
  ('social.comment.create', '发布观察评论', '社区互动', '在鸟类详情页发布评论', 80),
  ('social.diary.create', '发布观鸟日记', '社区互动', '发布公开观鸟日记', 90),
  ('social.achievements.read', '查看成就', '社区互动', '查看个人成就徽章', 100),
  ('ai.identify', '使用 AI 鸟类识别', '智能识别', '上传图片识别鸟类候选', 105),
  ('ai.chat', '使用鸟类知识问答', '智能识别', '询问鸟类知识并继续上下文对话', 106),
  ('bird.catalog.manage', '管理鸟类图鉴', '数据管理', '审核物种图片和模型映射', 107),
  ('admin.console.access', '进入管理后台', '系统管理', '校验管理员后台访问权限', 110),
  ('admin.user.read', '查看用户授权', '权限管理', '查看用户及其角色', 120),
  ('admin.rbac.manage', '管理角色权限', '权限管理', '分配用户角色和角色权限', 130)
ON DUPLICATE KEY UPDATE
  name = VALUES(name),
  module = VALUES(module),
  description = VALUES(description),
  sort_order = VALUES(sort_order);

INSERT IGNORE INTO sys_role_permission (role_id, permission_id)
SELECT r.id, p.id
FROM sys_role r
JOIN sys_permission p ON p.code IN (
  'user.profile.read',
  'user.profile.update',
  'user.password.update',
  'social.checkin.read',
  'social.checkin',
  'social.favorite.read',
  'social.favorite',
  'social.comment.create',
  'social.diary.create',
  'social.achievements.read',
  'ai.identify',
  'ai.chat'
)
WHERE r.code = 'USER';

INSERT IGNORE INTO sys_role_permission (role_id, permission_id)
SELECT r.id, p.id
FROM sys_role r
JOIN sys_permission p ON p.code <> 'admin.rbac.manage'
WHERE r.code = 'ADMIN';

INSERT IGNORE INTO sys_role_permission (role_id, permission_id)
SELECT r.id, p.id
FROM sys_role r
CROSS JOIN sys_permission p
WHERE r.code = 'SUPER_ADMIN';

-- Existing accounts get a baseline role only when they have no role at all.
INSERT IGNORE INTO sys_user_role (user_id, role_id)
SELECT u.id, r.id
FROM users u
JOIN sys_role r ON r.code = 'USER'
WHERE NOT EXISTS (
  SELECT 1 FROM sys_user_role ur WHERE ur.user_id = u.id
);

-- Promote the conventional admin account when it already exists.
INSERT IGNORE INTO sys_user_role (user_id, role_id)
SELECT u.id, r.id
FROM users u
JOIN sys_role r ON r.code = 'SUPER_ADMIN'
WHERE u.username = 'admin';
