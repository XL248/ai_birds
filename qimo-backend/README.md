# 后端工程说明

羽翼守望者（qimo）的**后端**，Spring Boot 3.2.5 + MyBatis-Plus 3.5.5 + MySQL。

分离改造之后，这个进程**只提供 JSON 接口**，不再伺服任何页面、样式、脚本和图片。

---

## 1. 改造前后对比

| | 改造前 | 改造后 |
|---|---|---|
| 页面 | Spring Boot 从 `src/main/resources/static` 一起发出去 | 由前端工程（仓库里的 `qimo-frontend/`）独立提供 |
| 接口 | `/api/**`（本来就有） | `/api/**`（不变） |
| 跨源 | 不存在这个问题（同源） | 新增 `config/CorsConfig.java`，来源可配 |
| 启动行为 | 起完自动 `Desktop.browse("http://localhost:8080/main.html")` | 去掉，只在控制台打印接口地址 |
| 根路径 `/` | 静态首页 | 302 到 `/api/health` |
| HTTP 端口 | 8080 | 8080（不变） |
| 排行榜 | **永远返回空数组（未实现的桩）** | 已实现：按打卡→收藏→答题分排序，取前 100 |
| 排行榜字段名 | `checkinCount`（前端读不到） | `checkin_count`（与前端及其余接口一致） |
| 登录鉴权 | Servlet Session | JWT Access Token + Refresh Token + 数据库会话撤销 |

**Controller 的接口签名、Service 的其余逻辑、Mapper、Entity、建表脚本都没有改**——原本就已经是
标准的 `@RestController` + `/api` 前缀结构，这一层不需要动。改的只有上面这几处。

---

## 2. 目录结构

```
qimo-backend/
├── pom.xml
└── src/main/
    ├── java/com/eco/bird/
    │   ├── qidong.java                     启动类（已去掉自动开浏览器）
    │   ├── config/
    │   │   ├── CorsConfig.java             ★ 新增：跨源配置
    │   │   ├── WebMvcConfiguration.java    ★ 新增：/ -> /api/health
    │   │   ├── SecurityConfig.java         JWT 无状态认证、URL 与方法权限点校验
    │   │   ├── AuthProperties.java         JWT、验证码、限流和 SMTP 发件人配置
    │   │   └── MyBatisPlusConfig.java      created_at / updated_at 自动填充
    │   ├── controller/
    │   │   ├── HealthController.java       ★ 新增：/api/health
    │   │   ├── AuthController.java         /api/auth/**
    │   │   ├── UserController.java         /api/user/**
    │   │   └── SocialController.java       /api/social/**
    │   ├── rbac/                            角色、权限、关联表和权限管理 API
    │   ├── security/                        Session -> Spring Security 权限过滤器
    │   ├── dto/
    │   │   ├── LeaderboardDTO.java         ★ 改写：字段名对齐前端（下划线）
    │   │   └── 其余 DTO                     原样保留
    │   ├── service/
    │   │   ├── SocialService.java          ★ 改写：补完 getLeaderboard()
    │   │   └── UserService / impl          原样保留
    │   ├── entity/ mapper/                 原样保留
    └── resources/
        ├── application.properties          已改写（含 CORS、会话、建表开关）
        ├── init.sql                        业务表脚本
        └── rbac.sql                        RBAC 表与种子数据（启动时幂等执行）
```

★ = 本次改造新增或改写的文件。

> **注意**：`src/main/resources/static/` 已经不存在了。不要往回拷前端产物——那等于把两边又粘
> 回去。单机部署请照 README 第 6 节做反向代理。

---

## 3. 跑起来

前置：**JDK 17**（不是 8）+ MySQL + Maven。

```powershell
# 1. 首次创建数据库和表（需要 MySQL 管理账号）
mysql -u root -p < src/main/resources/init.sql

# 2. 在当前 PowerShell 会话设置应用要使用的 MySQL 凭据
$env:DB_USERNAME = "root"
$env:DB_PASSWORD = "<你的 MySQL 密码>"

# 3. 起后端
mvn spring-boot:run

# 或者打成 jar 再跑
mvn -DskipTests package
java -jar target/bird-watcher-1.0-SNAPSHOT.jar
```

首次启动会自动创建 RBAC 表，并在账号不存在时创建超级管理员：

```text
用户名：admin
密码：Admin123456
```

生产环境必须通过 `APP_BOOTSTRAP_ADMIN_USERNAME`、`APP_BOOTSTRAP_ADMIN_PASSWORD`
修改，或在创建管理员后设置 `APP_BOOTSTRAP_ADMIN_ENABLED=false`。

启动后用不依赖数据库的探针验证进程仍在运行：

```powershell
curl http://localhost:8080/api/health
# {"success":true,"service":"qimo-backend","apiPrefix":"/api","time":"..."}
```

数据库凭据通过 `DB_USERNAME` / `DB_PASSWORD` 提供，未设置时用户名默认为 `root`、密码为空。
数据库相关接口仍需要有效凭据以及已建好的表；数据库不可用时，健康检查仍可访问，方便先确认
Web 服务已启动。要让启动时自动执行建表脚本，可在启动前设置 `$env:DB_INIT_MODE = "always"`。

> **JDK 版本是这次踩到的一个坑**：这台机器上 `JAVA_HOME` 指向 `jdk1.8.0_202`，
> 而 Spring Boot 3.x 要求 17+。用 8 编译会直接失败。请确认：
> ```powershell
> $env:JAVA_HOME = "$env:ProgramFiles\Java\jdk-17"
> java -version   # 应显示 17
> ```

---

## 4. 接口清单

所有接口前缀 `/api`。登录态使用 `Authorization: Bearer <access-token>`。
标 🔒 的接口需要先登录，Access Token 过期时由前端使用 Refresh Token 自动续签。

### 健康检查

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/health` | 存活探针，不碰数据库，无需登录 |

### 账号 `/api/auth`

| 方法 | 路径 | 请求体 | 说明 |
|---|---|---|---|
| POST | `/api/auth/captcha/challenge` | `{purpose}` | 获取 SVG 图形验证码 |
| POST | `/api/auth/email-code` | `{email, purpose, captchaChallengeId, captchaAnswer}` | 通过 SMTP 发送注册或登录验证码 |
| POST | `/api/auth/register` | `{username, password, email, emailCode}` | 邮箱验证码注册并签发令牌 |
| POST | `/api/auth/login` | `{loginType, username, password}` 或 `{loginType, email, emailCode}` | 密码或邮箱验证码登录 |
| POST | `/api/auth/refresh` | `{refreshToken}` | 刷新 Access Token |
| POST | `/api/auth/logout` | — | 撤销当前登录会话 |
| GET | `/api/auth/me` | — | 返回当前用户和最新 RBAC 权限 |

### 鸟类搜索 `/api/birds`

图鉴以常见目、科和代表物种为建设范围，默认按代表物种、
常见程度、目和科排序。所有查询都支持 URL 复现。

| 方法 | 路径 | 参数 | 说明 |
|---|---|---|---|
| GET | `/api/birds` | `q` | 中文名、学名、拼音、别名、目或科 |
| GET | `/api/birds` | `order` | 目编码，例如 `PASSERIFORMES` |
| GET | `/api/birds` | `family` | 科主键 |
| GET | `/api/birds` | `habitat` | 栖息地编码，例如 `WETLAND` |
| GET | `/api/birds` | `protection` | 保护级别 |
| GET | `/api/birds` | `residency` | 留鸟、候鸟、旅鸟等 |
| GET | `/api/birds` | `representative` | `true` 时仅返回代表物种 |
| GET | `/api/birds/{slug}` | — | 物种详情 |

组合示例：

```http
GET /api/birds?order=PELECANIFORMES&habitat=WETLAND&size=18
```

响应中的 `facets` 同时返回目、科、栖息地、保护级别和居留类型计数，
前端据此显示筛选数量，不需要再请求单独的分类树。

### RBAC 管理 `/api/admin`

所有 `/api/admin/**` 统一要求 `admin.console.access` 权限，不再绑定固定角色名。
具体接口再校验对应权限点。前端入口为 `/admin/rbac`，仅拥有
`admin.rbac.manage` 的账号可见。

| 方法 | 路径 | 权限 | 说明 |
|---|---|---|---|
| GET | `/api/admin/access` | `admin.console.access` | 校验管理员后台访问能力 |
| GET | `/api/admin/rbac/overview` | `admin.rbac.manage` | 读取角色、权限、权限包、依赖、部门、用户和审计 |
| GET | `/api/admin/rbac/audit` | `admin.rbac.manage` | 查询最近授权变更 |
| POST/PUT/DELETE | `/api/admin/rbac/roles/**` | `admin.rbac.manage` | 维护自定义角色 |
| POST/PUT/DELETE | `/api/admin/rbac/permissions/**` | `admin.rbac.manage` | 维护权限元数据 |
| POST | `/api/admin/rbac/roles/{roleId}/copy` | `admin.rbac.manage` | 复制角色、权限和可选成员 |
| PUT | `/api/admin/rbac/roles/{roleId}/status` | `admin.rbac.manage` | 启用或停用角色 |
| PUT | `/api/admin/rbac/roles/{roleId}/data-scope` | `admin.rbac.manage` | 设置角色数据范围 |
| PUT | `/api/admin/rbac/roles/{roleId}/permissions` | `admin.rbac.manage` | 替换角色权限 |
| PUT | `/api/admin/rbac/users/{userId}/roles` | `admin.rbac.manage` | 替换用户角色 |
| PUT | `/api/admin/rbac/users/{userId}/departments` | `admin.rbac.manage` | 替换用户部门 |
| PUT | `/api/admin/rbac/users/{userId}/status` | `admin.rbac.manage` | 启用或停用账号 |
| POST/PUT/DELETE | `/api/admin/rbac/departments/**` | `admin.rbac.manage` | 维护部门树和成员 |

角色表通过 `root_role` 标记根角色，通过 `default_role` 标记注册时的默认角色。
根角色自动拥有全部权限；权限表通过 `built_in` 保护系统权限代码。
内置角色和根角色不能删除，自定义角色可在无用户占用时删除。
系统始终保留至少一个拥有 `admin.rbac.manage` 的用户，但不再限定该用户必须使用
`SUPER_ADMIN` 角色，因此可以创建新的安全管理员角色。

高级 RBAC 还会自动补齐权限依赖，例如授予“管理角色权限”时会同时补齐“进入管理后台”。
数据范围支持 `SELF`、`DEPT_ONLY`、`DEPT_AND_CHILD`、`DEPT_CUSTOM` 和 `ALL`。
授权缓存带版本号，角色、权限、用户授权或部门变化后会立即失效。

### 用户 `/api/user`

| 方法 | 路径 | 请求体 | 说明 |
|---|---|---|---|
| GET | 🔒 `/api/user/profile` | — | `{success, profile:{username,nickname,bio,created_at,...}}` |
| PUT | 🔒 `/api/user/profile` | `{nickname, bio}` | 昵称 ≤32，简介 ≤500 |
| PUT | 🔒 `/api/user/password` | `{oldPassword, newPassword}` | 新密码 ≥6 位 |

### 社交 `/api/social`

| 方法 | 路径 | 请求体 / 参数 | 说明 |
|---|---|---|---|
| POST | 🔒 `/api/social/observation` | `{sessionId?, speciesId, observedAt, location, quantity, note, photoUrl?}` | 新增观察；同一鸟种可多次记录 |
| POST | 🔒 `/api/social/session` | `{startedAt, location, weather, notes}` | 新建一次观鸟清单 |
| GET | 🔒 `/api/social/sessions` | — | 我的观鸟清单及鸟种/观察次数 |
| GET | 🔒 `/api/social/observations` | — | `{observations:[...], total, speciesCount}` |
| DELETE | 🔒 `/api/social/observation/{id}` | — | 删除本人的一条观察记录 |
| GET | `/api/social/bird-status?speciesId=&birdName=` | — | `{observed, observationCount, favorited}` |
| POST/DELETE/GET | `/api/social/checkin(s)` | 兼容接口 | 保留给旧静态页，内部改用观察记录 |
| POST | 🔒 `/api/social/favorite` | `{birdName}` | 收藏 |
| DELETE | 🔒 `/api/social/favorite` | `{birdName}` | 取消收藏 |
| GET | 🔒 `/api/social/favorites` | — | `{birds:[...]}` |
| GET | `/api/social/comments?birdName=` | — | `{comments:[...]}` |
| POST | 🔒 `/api/social/comment` | `{birdName, content}` | 内容 ≤500 字 |
| POST | 🔒 `/api/social/diary` | `{title, content, location, birdName}` | 标题必填 ≤128 |
| GET | `/api/social/diaries?page=1` | — | 每页 10 条，返回 `totalPages` |
| GET | `/api/social/diary/{id}` | — | 单篇 |
| GET | `/api/social/leaderboard` | — | 排行榜，按「观察鸟种数 → 收藏数 → 答题最高分」降序，最多 100 名 |
| GET | `/api/social/achievements` | — | 徽章；未登录返回空数组而不是 401 |

> 注意取消收藏的 `DELETE` 请求也带 JSON body。这是原设计，前端 `QIMO_API.del(path, body)`
> 已经配合好了；用 `curl` 手测时记得加 `-X DELETE -H "Content-Type: application/json" -d '{...}'`。

### 对外 JSON 的字段名约定

这个项目对外的字段是**下划线**风格：`created_at`、`bird_name`、`earned_at`、`checkin_count`…… 前端
就是按下划线读的。Java 侧是驼峰，所以任何新加的 DTO 都要显式对齐，否则前端拿到的字段是
`undefined`，页面上表现成"有数据但显示空白"。当前用 `@JsonProperty` 对齐的字段：

| DTO | Java 字段 | 对外 JSON | 前端读取处 |
|---|---|---|---|
| `LeaderboardDTO` | `checkinCount` | `checkin_count` | `html/user/leaderboard.html` |
| `LeaderboardDTO` | `favCount` | `fav_count` | 同上 |

`quizHighScore` 保持驼峰（前端目前不使用它）。

---

## 4.5 本次一并修掉的两个原有 bug

这两个都**不是前后端分离引入的**，是原项目里就存在的，恋恋跑端到端校验时撞出来的：

### bug 1：排行榜是个空实现

```java
// 原代码
public List<LeaderboardDTO> getLeaderboard() {
    // 简单起见，这里返回空，实际实现可用原生 SQL
    return new ArrayList<>();      // ← 永远是空
}
```

有 10 条打卡记录在库里，接口照样返回 `[]`，排行榜页面永远显示"还没有数据"。
现已实现（内存归并，理由写在 `SocialService` 的注释里）。

### bug 2：排行榜字段名与前端对不上

`LeaderboardDTO` 的 `checkinCount` / `favCount` 序列化成驼峰，而前端读的是
`u.checkin_count` / `u.fav_count`。**即使 bug 1 修好了，页面上那一列仍是空白。**
已用 `@JsonProperty` 对齐。

另外顺带发现：`comments` 表**没有** `ON DELETE CASCADE`（其它关联表都有）。所以删除一个
"评论过的用户"会因外键约束失败——`users` 的删除必须先把该用户的评论删掉。这是个设计不一致，
想改的话执行：

```sql
ALTER TABLE comments
  DROP FOREIGN KEY comments_ibfk_1,
  ADD CONSTRAINT fk_comments_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE;
```

（外键名以 `SHOW CREATE TABLE comments` 的实际输出为准。）

---

## 4.8 AI 鸟类识别

AI 模型作为独立 Python sidecar 运行，Spring Boot 只提供鉴权、校验和统一 API。
图片模型默认端口为 `8100`，避开可能被其他软件占用的 `8000`。

启动 sidecar：

```powershell
.\scripts\start-ai.ps1
```

目录与解释器都按相对位置推导：`scripts/start-ai.ps1` 从仓库根往上找 `..\birdAI`，
Python 依次尝试 `imageAI\.venv`、`BIRDAI_IMAGE_PYTHON`，再退到 PATH 里的解释器。
换机器只要把 birdAI 放到仓库同级，或者设置环境变量 `BIRDAI_ROOT`。

Python 推理环境至少需要：

```powershell
pip install onnxruntime numpy Pillow
```

Spring Boot 配置：

```properties
app.ai.enabled=true
app.ai.image-base-url=http://127.0.0.1:8000
app.ai.connect-timeout-ms=2000
app.ai.read-timeout-ms=60000
app.ai.max-file-size=10485760
app.ai.reference-image-dir=../../birdAI/imageAI/deliverables/images
app.ai.catalog-sync-on-startup=true
app.ai.chat-enabled=true
app.ai.chat-base-url=http://127.0.0.1:8001
app.ai.chat-connect-timeout-ms=3000
app.ai.chat-read-timeout-ms=180000
app.ai.chat-max-question-length=500
app.ai.chat-rate-max-requests=6
app.ai.chat-rate-window-seconds=60
app.ai.chat-rate-min-interval-seconds=2
```

接口：

| 方法 | 路径 | 权限 | 说明 |
|---|---|---|---|
| POST | `/api/ai/identify` | `ai.identify` | multipart 字段 `file`，最多 10 MB |
| GET | `/api/ai/status` | `admin.console.access` | 管理员检查 sidecar 和模型状态 |
| GET | `/api/ai/catalog/stats` | `admin.console.access` | AI 类别目录匹配统计 |
| POST | `/api/ai/catalog/sync` | `bird.catalog.manage` | 从 sidecar 同步 1362 类目录 |
| POST | `/api/ai/chat` | `ai.chat` | Qwen + LoRA 鸟类知识问答 |
| POST | `/api/ai/feedback` | `ai.identify` | 保存用户对 AI 候选的人工确认 |

### 媒体与数据审核

| 方法 | 路径 | 权限 | 说明 |
|---|---|---|---|
| POST | `/api/media/observation` | `social.checkin` | 上传观察照片，返回 `/uploads/...` |
| GET | `/api/admin/catalog/species` | `bird.catalog.manage` | 审核物种主图和 AI 模型映射 |
| POST | `/api/admin/catalog/species/{id}/image` | `bird.catalog.manage` | 替换物种主图 |
| GET | `/api/admin/catalog/ai-classes` | `bird.catalog.manage` | 分页查询未收录和已审核的 AI 类别 |
| POST | `/api/admin/catalog/ai-classes/{id}/import` | `bird.catalog.manage` | 将 AI 类别收录为图鉴物种 |
| POST | `/api/admin/catalog/ai-classes/{id}/ignore` | `bird.catalog.manage` | 忽略未收录类别 |
| POST | `/api/admin/catalog/ai-classes/{id}/restore` | `bird.catalog.manage` | 恢复已忽略类别 |
| GET | `/api/birds/{slug}/photos` | 公开 | 分页读取物种公开图集 |
| POST | `/api/birds/{speciesId}/photos` | `social.checkin` | 上传官方照片或提交社区投稿 |
| DELETE | `/api/birds/{speciesId}/photos/{photoId}` | 登录用户 | 删除本人照片，管理员可删除任意照片 |
| GET | `/api/admin/catalog/photos` | `bird.catalog.manage` | 查询图集审核列表和统计 |
| POST | `/api/admin/catalog/photos/{id}/approve` | `bird.catalog.manage` | 审核通过并公开 |
| POST | `/api/admin/catalog/photos/{id}/reject` | `bird.catalog.manage` | 驳回照片 |
| POST | `/api/admin/catalog/photos/{id}/cover` | `bird.catalog.manage` | 设为物种封面 |
| DELETE | `/api/admin/catalog/photos/{id}` | `bird.catalog.manage` | 管理员删除照片 |

上传图片会重新编码为 JPEG，以移除 EXIF 元数据。默认保存到
`qimo-backend/uploads/`，可通过 `APP_UPLOAD_DIR` 修改。

识别结果返回最多 3 个物种候选、3 个科级候选、知识事实和参考图片。
并按学名匹配本地 `bird_species`。
匹配成功时携带完整 `BirdItem`，前端可以直接打开现有详情抽屉；
未匹配时仍展示 AI 的中文名、学名、目科和置信度，但标记为“图鉴暂未收录”。

当前模型主目录有 1362 个类别，内置图鉴有 87 个代表物种。
启动时会把 sidecar 类别同步到 `ai_class_catalog`，并自动匹配已有物种；
sidecar 离线不会阻止后端启动，可从管理员页面手动点击“同步 AI 类别”。

AI sidecar 仅监听 `127.0.0.1`，不向公网暴露；原始图片不落库。

对话服务独立运行在 `8101`，由 Spring Boot 代理。它支持物种名称和学名上下文，
每个用户保留最近讨论的鸟类；CPU 推理通过单并发槽避免拖垮机器，超时时间为 180 秒。
对话还按用户执行滑动窗口限流：默认 60 秒最多 6 次、两次提问间隔至少 2 秒。
超过限制时返回 HTTP `429`、`Retry-After` 和可读中文提示。

`ai_class_catalog` 保存 `PENDING / IGNORED / MATCHED / IMPORTED` 审核状态。
管理员把未收录类别加入图鉴时，后端自动补齐缺失的目和科、生成唯一 slug，
随后重新匹配 `matched_species_id`。忽略操作可恢复，不会直接删除 AI 类别。

### 鸟类图集

`bird_photo` 支持 `OFFICIAL / OBSERVATION / COMMUNITY` 三种来源，以及
`PENDING / APPROVED / REJECTED` 审核状态。现有 `bird_species.image_url`
会在启动时回填为官方照片，同时继续作为无图集封面时的兜底。

搜索接口只批量返回 `photoCount` 和最多 4 张 `previewPhotos`；完整照片由
`/api/birds/{slug}/photos` 分页读取。上传文件会生成展示图和 `_thumb.jpg`
缩略图。观察记录请求增加 `publishToGallery`，为 `true` 时自动创建待审核观察图集照片。

---

## 5. 跨源配置（分离后新增的部分）

`config/CorsConfig.java` 从配置里读允许的来源：

```properties
app.cors.allowed-origins=http://localhost:5173,http://127.0.0.1:5173
app.cors.allowed-origin-patterns=http://localhost:*,http://127.0.0.1:*
```

为什么**必须写精确来源、不能用 `*`**：本项目登录态靠 Cookie，需要
`Access-Control-Allow-Credentials: true`，而规范禁止它和通配符来源同时出现，浏览器会直接拒绝。
所以来源列表要跟着前端实际地址走。

`allowedMethod` 覆盖了 GET/POST/PUT/DELETE/OPTIONS；预检结果缓存 1 小时（`app.cors.max-age`），
避免每个请求都先飞一次 OPTIONS。

### 跨源 Cookie 的两条硬性要求

如果前端和后端真的不同域（不是走反向代理），光配 CORS 还不够，Cookie 也要能跨站：

```properties
server.servlet.session.cookie.same-site=none
server.servlet.session.cookie.secure=true
```

**`SameSite=None` 必须配 HTTPS**，HTTP 下浏览器会直接丢掉这个 Cookie，表现就是
"登录接口返回成功，但下一个请求又说未登录"。所以真跨源部署请准备 HTTPS。

前端 `5173` + 后端 `8080` 这种**本机**组合，浏览器把 `localhost:5173` 和 `localhost:8080`
当作不同来源，所以上面这套一样要配齐；或者干脆用前端自带的 `server.mjs` 走代理，同源就没这些问题。

---

## 6. 部署

### 单机部署（推荐）

后端只管跑 `java -jar`，Nginx 同时提供前端静态文件并把 `/api` 转给后端：

```nginx
server {
    listen 80;
    server_name bird.example.com;
    root /var/www/qimo-frontend;
    index index.html;

    location / { try_files $uri $uri/ /index.html; }

    location /api/ {
        proxy_pass http://127.0.0.1:8080;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-Proto $scheme;
        proxy_cookie_path / /;
    }

    location /uploads/ {
        proxy_pass http://127.0.0.1:8080;
    }
}
```

这种部署前后端同源，`config/api-base.js` 留空即可，Cookie 也不需要 `SameSite=None`。

### 前后端分开部署

前端丢静态服务器/CDN，后端开放 8080，然后照第 5 节把 CORS 和 Cookie 配齐。

### 打包

```powershell
mvn -DskipTests package
# target\bird-watcher-1.0-SNAPSHOT.jar
```

`pom.xml` 里的 `spring-boot-maven-plugin` 会把依赖一起打进可执行 jar，没有改动。

---

## 7. 数据库

`init.sql` 建业务表：`users`、`sessions`、`checkins`、`favorites`、`comments`、
`diary`、`achievements`（以及一个应用账号 `bird_app`）。应用启动时还会根据
`rbac.sql` 与 `rbac_advanced.sql` 幂等创建基础 RBAC、权限包、权限依赖、
部门树、用户部门、角色数据范围与授权审计表，并根据 `bird_catalog.sql` 创建
`bird_order`、`bird_family`、`bird_species`、`bird_habitat` 和
`bird_species_habitat`，以及可重复记录日期、地点、数量和备注的
`bird_observations`。观鸟清单使用 `birding_sessions`，AI 请求与人工
确认使用 `ai_identification_request` / `ai_identification_feedback`，
模型类别目录使用 `ai_class_catalog`。
当前种子数据覆盖 16 个常见目、34 个常见科和
87 个代表物种。

默认不会在应用启动时执行建表脚本，避免数据库认证失败或暂时不可用时让整个 API 进程退出。
需要自动执行时设置 `DB_INIT_MODE=always`。相关配置为：

```properties
spring.sql.init.mode=${DB_INIT_MODE:never}
spring.sql.init.schema-locations=classpath:init.sql
spring.sql.init.continue-on-error=true
```

脚本里的建表语句使用 `CREATE TABLE IF NOT EXISTS`，可以重复执行。数据库认证和连通性需通过
`DB_USERNAME`、`DB_PASSWORD` 配置；`continue-on-error` 不能忽略无法建立数据库连接的错误。

---

## 8. 登录态和密钥配置

- Access Token 默认 15 分钟，Refresh Token 默认 7 天。
- JWT 只保存用户 ID、用户名和会话 ID，角色权限每次从数据库恢复。
- Refresh Token 对应 `auth_session` 记录，退出、改密或停用账号后立即失效。
- 图形验证码和邮箱验证码均为一次性使用；登录连续失败达到阈值后要求人机验证。
- JWT 密钥和 SMTP 授权码只从环境变量读取，示例见 `qimo-backend/.env.example`。
- `APP_JWT_SECRET` 少于 32 字节或仍为占位值时，后端会拒绝启动。
- QQ 邮箱 SMTP 使用 `smtp.qq.com:465`、SSL，密码填写邮箱授权码。

