/**
 * 羽翼守望者 · 前端自检
 * =====================================================================
 * 前后端分离最容易出的问题不是"代码写错"，而是"有一处路径/引用没跟着搬家"，
 * 这种问题在页面上往往表现成"某个按钮点了没反应"，很难靠肉眼找。
 * 这个脚本把所有能静态验证的东西一次查完：
 *
 *   1. 每个 HTML 引用的本地 css/js/image 是否真的存在
 *   2. 每个 HTML 内链的 .html 目标是否存在
 *   3. 是否每个页面都加载了 config/api-base.js 与 app/api.js
 *   4. 是否还有 fetch('/api/...') 直接调用（应该全部走 QIMO_API）
 *   5. 是否还残留 '/html/...' 这类根路径引用（分离后部署在子路径会失效）
 *   6. 所有 js/*.js 与 app/*.js 语法是否可解析
 *   7. 是否残留 Windows 反斜杠路径
 *
 * 用法：node tools/verify.mjs [frontendRoot]
 */
import { existsSync, readFileSync, readdirSync, statSync } from 'node:fs'
import { spawnSync } from 'node:child_process'
import { join, resolve } from 'node:path'
import { fileURLToPath } from 'node:url'
import vm from 'node:vm'

const ROOT = resolve(process.argv[2] ?? fileURLToPath(new URL('..', import.meta.url)))

let failures = 0
let checks = 0
function ok(label) {
  checks++
  console.log('  ok   ' + label)
}
function fail(label, detail) {
  checks++
  failures++
  console.log('  FAIL ' + label + (detail ? ' :: ' + detail : ''))
}
function check(label, condition, detail) {
  if (condition) ok(label)
  else fail(label, detail)
}
function section(title) {
  console.log('')
  console.log('# ' + title)
}

function walk(dir, filter, out = []) {
  for (const name of readdirSync(dir)) {
    if (name === 'node_modules' || name === 'tools' || name === 'dist') continue
    const full = join(dir, name)
    if (statSync(full).isDirectory()) walk(full, filter, out)
    else if (filter(full)) out.push(full)
  }
  return out
}

const rel = (file) => file.slice(ROOT.length + 1).replace(/\\/g, '/')
const htmlFiles = walk(ROOT, (f) => f.toLowerCase().endsWith('.html'))
const jsFiles = walk(ROOT, (f) => /\.(js|mjs)$/i.test(f))

section('工程结构')
check('index.html 存在（首页）', existsSync(join(ROOT, 'index.html')))
if (existsSync(join(ROOT, 'index.html'))) {
  const home = readFileSync(join(ROOT, 'index.html'), 'utf8')
  check('index.html 是 Vue 应用入口', home.includes('id="app"') && home.includes('/src/main.js'))
  check('index.html 不是旧兼容跳转页', !home.includes('location.replace'))
}
check('public 旧静态资源目录存在', existsSync(join(ROOT, 'public')))
check('旧版 HTML/CSS/JS/图片已归档到 public', ['html', 'css', 'js', 'image', 'app', 'config'].every((name) => existsSync(join(ROOT, 'public', name)) && !existsSync(join(ROOT, name))))
check('main.html 兼容跳板存在', existsSync(join(ROOT, 'public', 'main.html')))
if (existsSync(join(ROOT, 'public', 'main.html'))) {
  const stub = readFileSync(join(ROOT, 'public', 'main.html'), 'utf8')
  check('main.html 是跳板（带 hash 转发）', stub.includes("location.replace('index.html'"))
}
check('public/config/api-base.js 存在', existsSync(join(ROOT, 'public', 'config', 'api-base.js')))
check('public/app/api.js 存在', existsSync(join(ROOT, 'public', 'app', 'api.js')))
check('server.mjs 存在', existsSync(join(ROOT, 'server.mjs')))
check('Vue 入口与路由存在', existsSync(join(ROOT, 'src', 'main.js')) && existsSync(join(ROOT, 'src', 'router.js')))
check('Vue 用户页已迁移', ['BirdCatalogPage.vue', 'ProfilePage.vue', 'DiaryPage.vue', 'LeaderboardPage.vue', 'CommunityPage.vue']
  .every((name) => existsSync(join(ROOT, 'src', 'pages', name))))
check('鸟类搜索详情抽屉存在', existsSync(join(ROOT, 'src', 'components', 'BirdDetailDrawer.vue')))
check('AI 鸟类识别面板存在', existsSync(join(ROOT, 'src', 'components', 'BirdIdentifyPanel.vue')))
const drawerSource = readFileSync(join(ROOT, 'src', 'components', 'BirdDetailDrawer.vue'), 'utf8')
check('详情抽屉使用可重复观察记录接口',
  drawerSource.includes('/api/social/observation')
  && drawerSource.includes('observationForm'))
check('观察记录支持清单与照片',
  drawerSource.includes('sessionId: props.sessionId')
  && drawerSource.includes('/api/media/observation'))
check('收藏功能保持独立', drawerSource.includes('/api/social/favorite'))
check('RBAC 管理与无权访问页存在', ['AdminRbacPage.vue', 'ForbiddenPage.vue']
  .every((name) => existsSync(join(ROOT, 'src', 'pages', name))))
check('物种审核页面存在', existsSync(join(ROOT, 'src', 'pages', 'AdminCatalogPage.vue')))
const routerSource = readFileSync(join(ROOT, 'src', 'router.js'), 'utf8')
check('首页进入鸟类搜索', routerSource.includes("path: '/', redirect: '/birds'"))
check('个人中心与社区页面已合并', routerSource.includes("path: '/me'")
  && routerSource.includes("path: '/community'"))
check('旧个人、日记和排行榜地址保留重定向',
  routerSource.includes("path: '/profile', redirect: '/me'")
  && routerSource.includes("path: '/diary', redirect: '/community?tab=diary'")
  && routerSource.includes("path: '/leaderboard', redirect: '/community?tab=leaderboard'"))
check('旧鸟类详情地址重定向到搜索页', routerSource.includes("path: '/birds/:slug'")
  && routerSource.includes("query: { species: to.params.slug }"))
check('RBAC 路由带权限元数据', routerSource.includes("path: '/admin/rbac'")
  && routerSource.includes("permission: 'admin.rbac.manage'"))
const rbacPageSource = readFileSync(join(ROOT, 'src', 'pages', 'AdminRbacPage.vue'), 'utf8')
check('RBAC 管理支持动态角色与权限',
  rbacPageSource.includes('createRoleRequest')
  && rbacPageSource.includes('createPermissionRequest')
  && rbacPageSource.includes('role.builtIn'))
check('RBAC 支持权限包与权限依赖',
  rbacPageSource.includes('permissionPackages')
  && rbacPageSource.includes('permissionDependencies'))
check('RBAC 支持部门与数据范围',
  rbacPageSource.includes('DEPT_AND_CHILD')
  && rbacPageSource.includes('departmentIds'))
check('RBAC 支持角色生命周期与复制',
  rbacPageSource.includes('toggleSelectedRoleStatus')
  && rbacPageSource.includes('saveCopyRole'))
check('RBAC 展示授权审计记录',
  rbacPageSource.includes('fetchRbacAuditLogs')
  && rbacPageSource.toLowerCase().includes('authorization audit'))
check('物种审核路由带数据管理权限', routerSource.includes("path: '/admin/catalog'")
  && routerSource.includes("permission: 'bird.catalog.manage'"))
const catalogSource = readFileSync(join(ROOT, 'src', 'pages', 'BirdCatalogPage.vue'), 'utf8')
check('图鉴使用鸟类搜索 API', catalogSource.includes("api.get(`/api/birds?${params}`)"))
check('图鉴从查询参数恢复筛选状态', catalogSource.includes('hydrateFromRoute()'))
check('搜索页接入拍照识别', catalogSource.includes('BirdIdentifyPanel')
  && catalogSource.includes('openIdentify'))
const apiSource = readFileSync(join(ROOT, 'src', 'api.js'), 'utf8')
check('API 客户端支持 multipart 上传', apiSource.includes('upload: (path, formData)')
  && apiSource.includes('options.body instanceof FormData'))
const serverSource = readFileSync(join(ROOT, 'server.mjs'), 'utf8')
check('预览服务器代理上传图片目录', serverSource.includes("requestUrl.startsWith('/uploads/')"))
const profileSource = readFileSync(join(ROOT, 'src', 'pages', 'ProfilePage.vue'), 'utf8')
check('个人页使用观察记录接口并保留收藏',
  profileSource.includes("api.get('/api/social/observations')")
  && profileSource.includes("api.get('/api/social/favorites')"))
check('个人页支持创建观鸟清单', profileSource.includes("api.post('/api/social/session'")
  && profileSource.includes("api.get('/api/social/sessions')"))
const identifySource = readFileSync(join(ROOT, 'src', 'components', 'BirdIdentifyPanel.vue'), 'utf8')
check('AI 候选支持人工确认反馈', identifySource.includes('/api/ai/feedback')
  && identifySource.includes("result: 'CORRECT'"))
check('AI 识别展示科级结果与知识事实',
  identifySource.includes('familyCandidates')
  && identifySource.includes('knowledgeFacts')
  && identifySource.includes('referenceImages'))
const catalogPageSource = readFileSync(
  join(ROOT, 'src', 'pages', 'BirdCatalogPage.vue'), 'utf8')
const detailDrawerSource = readFileSync(
  join(ROOT, 'src', 'components', 'BirdDetailDrawer.vue'), 'utf8')
check('鸟类卡片支持流动图集预览和展开全部',
  catalogPageSource.includes('BirdAlbumSection')
  && catalogPageSource.includes('bird-gallery-flow')
  && catalogPageSource.includes('展开全部')
  && catalogPageSource.includes('bird.photoCount'))
check('鸟类卡片支持图集灯箱',
  catalogPageSource.includes('BirdPhotoLightbox')
  && existsSync(join(ROOT, 'src', 'components', 'BirdPhotoLightbox.vue')))
check('鸟类详情抽屉展示完整图集',
  detailDrawerSource.includes('BirdAlbumSection')
  && detailDrawerSource.includes('open-album-photo'))
check('观察照片可投稿到公开图集',
  detailDrawerSource.includes('publishToGallery')
  && detailDrawerSource.includes('同时投稿'))
const adminCatalogSource = readFileSync(
  join(ROOT, 'src', 'pages', 'AdminCatalogPage.vue'), 'utf8')
check('物种审核页支持 AI 类别目录同步',
  adminCatalogSource.includes('/api/ai/catalog/sync')
  && adminCatalogSource.includes('aiCatalog.total'))
check('物种审核页展示 AI 服务健康状态',
  adminCatalogSource.includes('/api/ai/status')
  && adminCatalogSource.includes('aiHealth.image')
  && adminCatalogSource.includes('aiHealth.chat'))
check('物种审核页支持未收录类别审核',
  adminCatalogSource.includes('/api/admin/catalog/ai-classes')
  && adminCatalogSource.includes("reviewAiClass(item, 'import')")
  && adminCatalogSource.includes("reviewAiClass(item, 'ignore')")
  && adminCatalogSource.includes("reviewAiClass(item, 'restore')"))
check('管理页支持图集审核、封面和删除',
  adminCatalogSource.includes('/api/admin/catalog/photos')
  && adminCatalogSource.includes("reviewPhoto(item, 'approve')")
  && adminCatalogSource.includes("reviewPhoto(item, 'reject')")
  && adminCatalogSource.includes("reviewPhoto(item, 'cover')")
  && adminCatalogSource.includes("reviewPhoto(item, 'delete')"))
check('Vue 应用接入鸟类知识问答',
  readFileSync(join(ROOT, 'src', 'App.vue'), 'utf8').includes('BirdChatPanel')
  && existsSync(join(ROOT, 'src', 'components', 'BirdChatPanel.vue'))
  && readFileSync(join(ROOT, 'src', 'components', 'BirdChatPanel.vue'), 'utf8')
    .includes('/api/ai/chat'))
check('AI 识图候选支持带着物种上下文询问',
  identifySource.includes('ai-birds:ask')
  && identifySource.includes('askCandidate'))
const sessionSource = readFileSync(join(ROOT, 'src', 'stores', 'session.js'), 'utf8')
check('会话暴露权限判断', sessionSource.includes('hasPermission(permissionCode)'))
const vueApiSource = readFileSync(join(ROOT, 'src', 'api.js'), 'utf8')
const tokenStorageSource = readFileSync(
  join(ROOT, 'src', 'auth', 'tokenStorage.js'), 'utf8')
check('Vue API 使用 Bearer Token',
  vueApiSource.includes('Authorization') && vueApiSource.includes('Bearer'))
check('Vue API 支持 401 自动续签',
  vueApiSource.includes('/api/auth/refresh') && vueApiSource.includes('refreshInFlight'))
check('令牌使用 sessionStorage 存储',
  tokenStorageSource.includes('sessionStorage') && tokenStorageSource.includes('refresh-token'))
check('登录弹窗支持邮箱验证码与图形验证码',
  readFileSync(join(ROOT, 'src', 'components', 'AuthModal.vue'), 'utf8').includes('AuthCaptcha')
  && existsSync(join(ROOT, 'src', 'components', 'AuthCaptcha.vue')))
const packageJson = JSON.parse(readFileSync(join(ROOT, 'package.json'), 'utf8'))
check('Vue / Pinia / Vue Router 依赖已配置', ['vue', 'pinia', 'vue-router'].every((name) => packageJson.dependencies?.[name]))
check('Vite 开发和生产构建脚本已配置', Boolean(packageJson.scripts?.dev && packageJson.scripts?.build))
check('AI 端到端测试脚本已配置',
  packageJson.scripts?.['smoke:ai'] === 'node tools/smoke-ai.mjs'
  && existsSync(join(ROOT, 'tools', 'smoke-ai.mjs')))
check('AI 环境自检脚本已配置',
  existsSync(resolve(ROOT, '..', 'scripts', 'check-bird-ai.ps1')))
check('没有残留 static/ 目录', !existsSync(join(ROOT, 'static')))
console.log('  -- 共 ' + htmlFiles.length + ' 个 HTML，' + jsFiles.length + ' 个 JS 文件')

section('HTML 引用完整性')
const missingAssets = []
const missingPages = []
const rootPathRefs = []
const backslashRefs = []
const missingApiLayer = []
const apiLiteralFetches = []

for (const file of htmlFiles) {
  const text = readFileSync(file, 'utf8')
  const dir = file.slice(0, file.lastIndexOf('\\') >= 0 ? file.lastIndexOf('\\') : file.lastIndexOf('/'))

  // 反斜杠路径
  for (const match of text.matchAll(/(?:href|src)="([^"]*\\[^"]*)"/g)) {
    backslashRefs.push(rel(file) + ' -> ' + match[1])
  }

  // 根路径引用（排除外链、锚点、以及我们自己的 /api 字面量检查）
  for (const match of text.matchAll(/(?:href|src)="(\/(?:html|css|js|image|app|config)\/[^"]*)"/g)) {
    rootPathRefs.push(rel(file) + ' -> ' + match[1])
  }

  // 直接 fetch('/api/...')
  const lines = text.split('\n')
  lines.forEach((line, index) => {
    if (/fetch\(\s*['"`]\/api\//.test(line)) {
      apiLiteralFetches.push(rel(file) + ':' + (index + 1))
    }
  })

  // 本地资源是否存在
  const head = text.slice(0, text.indexOf('</head>') + 8)
  for (const match of head.matchAll(/(?:href|src)="([^"]+)"/g)) {
    const value = match[1]
    if (/^(?:[a-z][a-z\d+\-.]*:)?\/\//i.test(value) || value.startsWith('data:')) continue
    if (value.startsWith('/') || value.startsWith('#')) continue
    const target = resolve(dir, value.split('#')[0].split('?')[0])
    if (!existsSync(target)) missingAssets.push(rel(file) + ' -> ' + value)
  }

  // 内链页面是否存在
  for (const match of text.matchAll(/href="([^"#?]+\.html)(?:[#?][^"]*)?"/g)) {
    const value = match[1]
    if (/^https?:/i.test(value)) continue
    const resolvedTarget = resolve(dir, value)
    // Files under public/ are served from the site root, beside the Vue index.html.
    const target = resolvedTarget === join(ROOT, 'public', 'index.html')
      ? join(ROOT, 'index.html')
      : resolvedTarget
    if (!existsSync(target)) missingPages.push(rel(file) + ' -> ' + value)
  }

  // API 层是否加载（main.html 只是兼容跳板，不做接口调用，不要求它加载）
  const relativeFile = rel(file)
  const isAppShell = relativeFile === 'public/main.html' || relativeFile === 'index.html'
  if (!isAppShell && (!text.includes('config/api-base.js') || !text.includes('app/api.js'))) {
    missingApiLayer.push(rel(file))
  }
}

check('没有 Windows 反斜杠路径', backslashRefs.length === 0, backslashRefs.slice(0, 5).join(' | '))
const invalidRootPathRefs = rootPathRefs.filter((reference) => reference !== 'index.html -> /css/main.css')
check('没有 /html|css|js|image 根路径引用（首页主题 CSS 除外）', invalidRootPathRefs.length === 0, invalidRootPathRefs.slice(0, 5).join(' | '))
check('所有 HTML 头部引用的资源都存在', missingAssets.length === 0, missingAssets.slice(0, 8).join(' | '))
check('所有内部 .html 链接都有对应文件', missingPages.length === 0, missingPages.slice(0, 8).join(' | '))
check('所有页面都加载了 API 配置层', missingApiLayer.length === 0, missingApiLayer.slice(0, 8).join(' | '))
check('没有 fetch(\'/api/...\') 残留', apiLiteralFetches.length === 0, apiLiteralFetches.slice(0, 8).join(' | '))

section('JS 语法')
// ESM imports are checked by Node; Vue templates are checked by the Vite build.
const browserScripts = jsFiles.filter((f) => !/server\.mjs$/i.test(f) && !f.includes('tools'))
let syntaxFailures = 0
for (const file of browserScripts) {
  const result = spawnSync(process.execPath, ['--check', file], { encoding: 'utf8' })
  if (result.status !== 0) {
    syntaxFailures++
    fail(rel(file), result.stderr.trim())
  }
}
if (syntaxFailures === 0) ok(browserScripts.length + ' 个浏览器端 JS 文件语法均可解析')
if (!browserScripts.some((f) => /server\.mjs$/i.test(f)) && existsSync(join(ROOT, 'server.mjs'))) {
  ok('server.mjs 存在（ESM 语法由 node --check 验证，见 README）')
}

section('API 层自检（把 app/api.js 放进沙箱跑一遍）')
const nativeFetchStub = () =>
  Promise.resolve({ ok: true, status: 200, headers: { get: () => 'application/json' }, json: () => Promise.resolve({}) })
const sandboxWindow = {
  localStorage: { getItem: () => null, setItem: () => {}, removeItem: () => {} },
  console: { log: () => {} },
  fetch: nativeFetchStub
}
sandboxWindow.window = sandboxWindow
const context = vm.createContext(sandboxWindow)

try {
  vm.runInContext(readFileSync(join(ROOT, 'public', 'config', 'api-base.js'), 'utf8'), context, { filename: 'public/config/api-base.js' })
  vm.runInContext(readFileSync(join(ROOT, 'public', 'app', 'api.js'), 'utf8'), context, { filename: 'public/app/api.js' })

  const api = sandboxWindow.QIMO_API
  check('QIMO_CONFIG 已注入', sandboxWindow.QIMO_CONFIG !== undefined)
  check('QIMO_API 已注入', api !== undefined)
  check(
    'credentials 默认 include（跨源也要带 Cookie）',
    sandboxWindow.QIMO_CONFIG && sandboxWindow.QIMO_CONFIG.credentials === 'include',
    String(sandboxWindow.QIMO_CONFIG && sandboxWindow.QIMO_CONFIG.credentials)
  )
  check('同源时 url() 原样返回', api.url('/api/health') === '/api/health', api.url('/api/health'))
  check('fetch 被包装（拦截器已装）', sandboxWindow.fetch !== nativeFetchStub)

  // 跨源配置下 url() 是否拼接正确
  sandboxWindow.QIMO_CONFIG.apiBase = 'http://localhost:8080'
  check(
    '跨源时 url() 拼完整地址',
    api.url('/api/health') === 'http://localhost:8080/api/health',
    api.url('/api/health')
  )
  check('跨源时末尾不带双斜杠', api.url('api/health') === 'http://localhost:8080/api/health', api.url('api/health'))
} catch (error) {
  fail('API 层沙箱执行', error.message)
}

console.log('')
console.log(failures === 0 ? '全部通过（' + checks + ' 项）' : failures + '/' + checks + ' 项失败')
process.exit(failures === 0 ? 0 : 1)
