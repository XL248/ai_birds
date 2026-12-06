# 羽翼守望者（qimo）

观鸟记录、鸟类图鉴、AI 拍照识别。后端 Spring Boot 3.2.5，前端 Vue 3 + Vite，前后端分离。

---

## 目录结构

```
qimo-backend/     Spring Boot 3.2.5 + JDK 17 + MyBatis-Plus + MySQL 8
qimo-frontend/    Vue 3 + Vite 6 + Pinia + vue-router
scripts/          PowerShell 启动脚本
```

---

## 快速启动

> 脚本全部用**相对路径**推导（项目根、birdAI 位置、JDK、Maven、Python 都是现场探测），
> 换电脑不用改任何脚本里的盘符，配置里也没有写死的绝对路径。换机器要手工处理的只有三件事：
> 填 `application-local.properties` 里的数据库口令、建库导表（见第 2 步）、把图鉴数据从旧库导出。

### 1. 准备本地配置

`qimo-backend/src/main/resources/application-local.properties`（已被 .gitignore 忽略）：

```properties
spring.datasource.url=jdbc:mysql://localhost:3306/bird_atlas?useSSL=false&serverTimezone=Asia/Shanghai&characterEncoding=utf-8&allowPublicKeyRetrieval=true
spring.datasource.username=root
spring.datasource.password=你的密码
app.auth.jwt.secret=至少32字节的随机串
```

### 2. 建库

```sql
CREATE DATABASE IF NOT EXISTS bird_atlas DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```

后端自带 schema（`qimo-backend/src/main/resources/`），按顺序导入即可建出全部表：

```powershell
cd qimo-backend\src\main\resources
foreach ($f in 'init.sql','auth.sql','bird_catalog.sql','rbac.sql','rbac_advanced.sql') {
  Get-Content $f -Raw -Encoding UTF8 | mysql -u root -p --default-character-set=utf8mb4 bird_atlas
}
```

`bird_photo`、`ai_class_catalog` 两张表由后端启动时自动创建，不用手工导。

**图鉴数据要自己带过去**：`bird_species`、`bird_species_article`、`bird_photo`、
`sys_permission`、`sys_role` 这些是运行期积累/导入的内容，换机器时从旧库导出再导入：

```powershell
mysqldump -u root -p --default-character-set=utf8mb4 --databases bird_atlas > bird_atlas-data.sql
# 新机器上
mysql -u root -p --default-character-set=utf8mb4 < bird_atlas-data.sql
```

### 3. 一键启动（AI + 后端 + 前端）

```powershell
cd <项目根>
.\scripts\start-all.ps1
```

依次拉起：识图 :8000 → 对话 :8001 → 后端 :8080 → 前端 :5173。

> **AI 会跟着项目一起起**：后端启动时若发现 8000 / 8001 没在监听，会自动用隐藏窗口执行
> `scripts\start-ai.ps1`（见下方「AI 自动启动」）。也就是说，即使你只用 IDEA 跑 `Qidong`
> 或只跑 `start-backend.ps1`，AI 侧车也会被带起来，无需另外开窗口。

### 4. 一键关闭

```powershell
.\scripts\stop-all.ps1
```

> 只要前后端、不要 AI：`start-backend.ps1` + `start-frontend.ps1`。
> AI 单独控制：`start-ai.ps1` / `stop-ai.ps1`。


## 启动脚本

| 脚本 | 作用 |
|---|---|
| `scripts/check-env.ps1` | 环境自检：JDK / Maven / MySQL / 配置文件 / 前端依赖 |
| `scripts/start-backend.ps1` | 只起后端（自动选 JDK 17+ 和 mvn） |
| `scripts/start-frontend.ps1` | 只起前端（缺 node_modules 会自动装） |
| `scripts/start-all.ps1` | 全部一起起（AI → 后端 → 前端），等 AI 与后端就绪后再开前端 |
| `scripts/ensure-ai.ps1` | 幂等启动 AI 侧车：已在跑就跳过，否则隐藏窗口拉起并等 `/health` 就绪；`start-all.ps1` 与后端自动启动共用 |
| `scripts/start-ai.ps1` | 启动识图 :8000 + 对话 :8001（自动找 birdAI、自动挑装了 onnxruntime / transformers 的 Python） |
| `scripts/stop-ai.ps1` | 关闭两个 AI 服务 |
| `scripts/stop-all.ps1` | 关闭全部（AI + 后端 + 前端） |
| `scripts/start-all-ai.ps1` | 单独拉起识图 + 对话 sidecar（等价于 `start-ai.ps1`） |
| `scripts/start-ai-chat.ps1` | 只起对话 sidecar（可选，端口 8001） |
| `scripts/check-bird-ai.ps1` | AI sidecar 健康检查 |

> 前端是 Vite，`/api/**` 由 Vite 代理到 `http://localhost:8080`，不需要配 CORS。

### AI 自动启动

后端（`com.eco.bird.ai.AiSidecarAutostart`）在启动后异步做三件事：探测 8000/8001 → 没起就隐藏窗口执行
`scripts\start-ai.ps1 -SkipWait` → 轮询端口直到就绪（最长 `app.ai.autostart-wait-seconds`，默认 150 秒）。
全程不阻塞 Spring 启动，失败只记 warn，识图/对话降级为“暂时不可用”。

| 配置项 | 默认 | 说明 |
|---|---|---|
| `app.ai.autostart` / `APP_AI_AUTOSTART` | `true` | 关掉就恢复“AI 需要自己起”的旧行为 |
| `app.ai.autostart-script` / `APP_AI_AUTOSTART_SCRIPT` | 空 | 自定义侧车脚本；留空则从运行目录向上找 `scripts\start-ai.ps1` |
| `app.ai.autostart-wait-seconds` / `APP_AI_AUTOSTART_WAIT_SECONDS` | `150` | 等就绪的最长秒数 |

启动过程中的脚本输出写到 `qimo-backend\ai-autostart.log`，模型日志仍在 `logs\ai-image.*.log` / `logs\ai-chat.*.log`。

---

## 手动启动（不用脚本）

后端：

```powershell
# 在项目根目录执行；JDK 17 已在 PATH 或用 JAVA_HOME 指向即可
$env:JAVA_HOME = "JDK_17_的安装目录"   # 例：$env:ProgramFiles\Java\jdk-17
cd qimo-backend
mvn -B spring-boot:run
```

前端：

```powershell
cd qimo-frontend
npm install
npm run dev
```

---

## 配置

主配置：`qimo-backend/src/main/resources/application.properties`（通用默认值，随仓库走）

本地覆盖：`qimo-backend/src/main/resources/application-local.properties`（.gitignore 已忽略）

启用的 profile 由 `SPRING_PROFILES_ACTIVE` 决定，默认 `local`。

常用可覆盖项：

| 配置键 | 默认 | 说明 |
|---|---|---|
| `DB_URL` | `jdbc:mysql://localhost:3306/bird_atlas?...` | 整个 JDBC URL |
| `DB_USERNAME` | `root` | |
| `DB_PASSWORD` | `123456` | 建议放 local 文件 |
| `APP_JWT_SECRET` | 占位值 | 必须 ≥32 字节且不以 `CHANGE_ME_` 开头 |
| `server.port` | `8080` | |
| `APP_BOOTSTRAP_ADMIN_*` | admin / Admin123456 | 首次启动创建的管理员 |
| `APP_AI_ENABLED` | `true` | sidecar 没起时不影响主流程 |
| `DB_INIT_MODE` | `never` | 建库建表时临时设为 `always` |

---

## 接口速览

统一前缀 `/api`，除公开接口外都需要 `Authorization: Bearer <accessToken>`。

| 分组 | 基础路径 | 说明 |
|---|---|---|
| 健康 | `/api/health` | 公开 |
| 账号 | `/api/auth` | register / login / refresh / logout / email-code / captcha/challenge / me |
| 鸟类图鉴 | `/api/birds` | 列表、详情、照片 |
| AI 识别 | `/api/ai` | `/identify`（multipart）、`/status` |
| 用户 | `/api/user` | profile 读写、改密码 |
| 社交 | `/api/social` | 观察记录、打卡、收藏、评论、日记、排行榜、成就 |
| 媒体 | `/api/media` | 观察图片上传 |
| 后台 RBAC | `/api/admin/rbac` | 角色、权限、部门、用户授权 |
| 后台入口 | `/api/admin` | `/access` 控制台准入 |
| 后台目录 | `/api/admin/catalog` | 鸟类目录维护 |

登录示例：

```powershell
curl -X POST http://localhost:8080/api/auth/login ^
  -H "Content-Type: application/json" ^
  -d "{\"loginType\":\"PASSWORD\",\"username\":\"admin\",\"password\":\"Admin123456\"}"
```

---

## 路径与外部依赖

项目内**不写死绝对路径**，外部位置一律按下面的顺序解析：

| 依赖 | 解析顺序 |
|---|---|
| birdAI（识图 / 对话服务） | `$env:BIRDAI_ROOT` → `..\birdAI` → `birdAI` → `..\..\birdAI`（相对项目根） |
| 识图 Python | `$env:BIRDAI_IMAGE_PYTHON` → `imageAI\.venv` → 已装 `onnxruntime` 的解释器（PATH 与 conda envs 都会扫） |
| 对话 Python | `$env:BIRDAI_CHAT_PYTHON` → `serverAI\.venv` → 已装 `transformers` 的解释器 |
| JDK | `$env:JAVA_HOME` → `java` 所在目录反推 → `$env:ProgramFiles\Java` 等标准位置 |
| Maven | PATH 里的 `mvn` → `~/.m2/wrapper/dists` 里的 `mvn.cmd` |
| AI 参考图目录 | `$env:APP_AI_REFERENCE_IMAGE_DIR` → `../../birdAI/imageAI/deliverables/images`（相对 qimo-backend 运行目录；目录不存在就不挂载该路由） |

birdAI 放在别处时，启动前设一个变量即可，不用改脚本：

```powershell
$env:BIRDAI_ROOT = "<birdAI 路径>"
```

### 改端口

默认值：后端 `8080`、前端 `5173`、识图 `8000`、对话 `8001`。都可用环境变量覆盖，不用改代码：

| 服务 | 变量 |
|---|---|
| 后端 | `SERVER_PORT`（Spring Boot 原生） |
| 前端 dev | `PORT`（vite.config.js 读取） |
| 前端代理目标 | `VITE_PROXY_TARGET` |
| 识图 / 对话 | `BIRDAI_IMAGE_PORT` / `BIRDAI_CHAT_PORT`（`scripts/start-ai.ps1` 读取） |

## 常见报错

| 报错 | 原因 | 处理 |
|---|---|---|
| `APP_JWT_SECRET must be at least 32 bytes...` | 用了占位密钥 | 配 `app.auth.jwt.secret` |
| `Access denied for user 'root'@'localhost'` | 密码不对 | 改 `application-local.properties` |
| `Unknown database 'bird_atlas'` | 库没建 | 执行 `CREATE DATABASE` |
| `Communications link failure` | MySQL 没起 | 启动 MySQL80 服务 |
| `AI class catalog startup sync skipped` | sidecar 没起 | 正常，不影响主流程 |
| 前端 5173 打不开 | 依赖没装 | `npm install` |
| `class file version 65.0 ... up to 61.0` | 用了 JDK 17 跑 JDK 21 编译的产物 | 清 `target/` 用 JDK 17 重编 |

---

## 生产部署

生产环境不落盘明文，全部走环境变量：

```bash
export SPRING_PROFILES_ACTIVE=prod
export DB_URL='jdbc:mysql://db-host:3306/bird_atlas?useSSL=false&serverTimezone=Asia/Shanghai&characterEncoding=utf-8&allowPublicKeyRetrieval=true'
export DB_USERNAME=bird_app
export DB_PASSWORD='强密码'
export APP_JWT_SECRET='至少32字节随机串'
export APP_BOOTSTRAP_ADMIN_ENABLED=false
```

打包与运行：

```bash
mvn -B -f qimo-backend/pom.xml clean package -DskipTests
java -jar qimo-backend/target/bird-watcher-1.0-SNAPSHOT.jar

cd qimo-frontend && npm ci && npm run build
node server.mjs            # 静态服务 + 反向代理，可用 --api 指向别的后端
```

`server.mjs` 支持：

```bash
node server.mjs --port 3000 --api http://192.168.1.8:8080
node server.mjs --no-proxy        # 关代理，直连 qimo.config.json 里的 apiBase
```

---

## 开发约定

- 后端分层：`controller` → `application` → `domain` ← `infrastructure`
- 建表脚本由各 `*SchemaInitializer` 负责，全部幂等，可重复执行
- 新增接口后同步更新本文件「接口速览」
- 本地私有配置一律写 `application-local.properties`，不要提交
