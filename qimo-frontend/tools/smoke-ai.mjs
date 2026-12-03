import { readFile } from 'node:fs/promises'
import { basename } from 'node:path'

const base = (process.env.QIMO_SMOKE_BASE || 'http://127.0.0.1:8080').replace(/\/+$/, '')
const username = process.env.QIMO_SMOKE_USERNAME
const password = process.env.QIMO_SMOKE_PASSWORD
const imagePath = process.env.QIMO_SMOKE_IMAGE

if (!username || !password) {
  console.error('请设置 QIMO_SMOKE_USERNAME 和 QIMO_SMOKE_PASSWORD。')
  process.exit(2)
}

async function jsonRequest(path, options = {}) {
  const response = await fetch(base + path, options)
  const type = response.headers.get('content-type') || ''
  const body = type.includes('application/json')
    ? await response.json()
    : await response.text()
  if (!response.ok) {
    throw new Error(`${path} 返回 ${response.status}：${body?.message || body}`)
  }
  return body
}

const startedAt = Date.now()
console.log(`后端：${base}`)

const login = await jsonRequest('/api/auth/login', {
  method: 'POST',
  headers: { 'Content-Type': 'application/json' },
  body: JSON.stringify({
    loginType: 'PASSWORD',
    username,
    password
  })
})
const token = login.token?.accessToken
if (!token) throw new Error('登录响应没有 accessToken')
const headers = { Authorization: `Bearer ${token}` }
console.log(`[通过] 登录用户：${login.user?.username || username}`)

const backendHealth = await jsonRequest('/api/health')
if (backendHealth.success !== true) throw new Error('后端健康检查失败')
console.log('[通过] 后端健康检查')

const status = await jsonRequest('/api/ai/status', { headers })
if (!status.success) throw new Error('AI 状态接口失败')
console.log(`[通过] 图片模型：${status.image?.ready ? '在线' : '离线'}`)
console.log(`[通过] 对话模型：${status.chat?.ready ? '在线' : '离线'}`)
console.log(`[通过] AI 类别：${status.catalog?.total || 0}，待审核：${status.catalog?.pending || 0}`)

if (imagePath) {
  const image = await readFile(imagePath)
  const form = new FormData()
  form.append(
    'file',
    new Blob([image], { type: imageType(imagePath) }),
    basename(imagePath))
  const identification = await jsonRequest('/api/ai/identify', {
    method: 'POST',
    headers,
    body: form
  })
  console.log(`[通过] 图片识别：${identification.candidates?.[0]?.commonName || '无候选'}`)
} else {
  console.log('[跳过] 图片识别未设置 QIMO_SMOKE_IMAGE')
}

if (process.env.QIMO_SMOKE_CHAT === '1') {
  const chat = await jsonRequest('/api/ai/chat', {
    method: 'POST',
    headers: {
      ...headers,
      'Content-Type': 'application/json'
    },
    body: JSON.stringify({ question: '介绍一下喜鹊' })
  })
  console.log(`[通过] 鸟类问答：${String(chat.reply || '').slice(0, 40)}…`)
} else {
  console.log('[跳过] 鸟类问答；设置 QIMO_SMOKE_CHAT=1 可启用')
}

console.log(`AI 端到端检查完成，耗时 ${Date.now() - startedAt}ms`)

function imageType(path) {
  const lower = path.toLowerCase()
  if (lower.endsWith('.png')) return 'image/png'
  if (lower.endsWith('.webp')) return 'image/webp'
  return 'image/jpeg'
}
