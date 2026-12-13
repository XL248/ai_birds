<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import { Bird, Camera, LoaderCircle, Send, Settings, Smartphone, Trash2, X } from 'lucide-vue-next'
import { api } from '../api.js'
import { useSessionStore } from '../stores/session.js'

const session = useSessionStore()
const avatarChar = computed(() => (session.user?.username || 'G').slice(0, 1).toUpperCase())

const open = ref(false)
const maximized = ref(false)
const showAvatarSetting = ref(false)
const editingSide = ref('ai')
const avatarDraft = ref({ kind: 'emoji', ch: '', x: 50, y: 50, s: 100, v: 0 })
const avatarSaving = ref(false)
const avatarError = ref('')
const avatarApplying = ref(false)
const avatarFileInput = ref(null)
const avatarCrop = ref(null)
const cropDragging = ref(false)
const CROP_STAGE = 220
const CROP_MAX_ZOOM = 3

/* ===== 悬浮入口球（FAB）：尺寸、持久化键与位置状态 ===== */
const FAB_SIZE = 96
const FAB_STORE = 'ai-birds.chat-fab'
const fabX = ref(0)
const fabY = ref(0)
const dragging = ref(false)

/* ===== 头像（对照 birdAI 的 /api/avatar） ===== */
const defaultSlot = { kind: 'emoji', ch: '', x: 50, y: 50, s: 100, v: 0 }
const avatars = ref({
  ai: { ...defaultSlot, ch: '🦜' },
  me: { ...defaultSlot, ch: '我' }
})

function sideOf(role) {
  return role === 'user' ? 'me' : 'ai'
}

function slotOf(role) {
  return avatars.value[sideOf(role)] || defaultSlot
}

function avatarImgBySide(side) {
  const slot = avatars.value[side] || defaultSlot
  return `/api/ai/avatar/img?side=${side}&v=${slot.v}`
}

function avatarImgUrl(role) {
  return avatarImgBySide(sideOf(role))
}

function avatarTransform(role) {
  const slot = slotOf(role)
  return `translate(${slot.x - 50}%, ${slot.y - 50}%) scale(${slot.s / 100})`
}

const draftTransform = computed(() => {
  const slot = avatarDraft.value
  return `translate(${slot.x - 50}%, ${slot.y - 50}%) scale(${slot.s / 100})`
})

function openAvatarSetting() {
  editingSide.value = 'ai'
  avatarDraft.value = { ...avatars.value.ai }
  avatarError.value = ''
  releaseCrop()
  showAvatarSetting.value = true
}

function switchSide(side) {
  editingSide.value = side
  avatarDraft.value = { ...avatars.value[side] }
  avatarError.value = ''
  releaseCrop()
}

async function saveAvatar() {
  const side = editingSide.value
  const payload = {
    ai: { ...avatars.value.ai },
    me: { ...avatars.value.me }
  }
  payload[side] = { ...avatarDraft.value }
  avatarSaving.value = true
  avatarError.value = ''
  try {
    const result = await api.put('/api/ai/avatar', payload)
    if (result?.data) avatars.value = result.data
    showAvatarSetting.value = false
  } catch (cause) {
    avatarError.value = cause?.message || '保存头像失败'
  } finally {
    avatarSaving.value = false
  }
}

const cropImageStyle = computed(() => {
  const crop = avatarCrop.value
  return crop ? { transform: `translate(${crop.x}px, ${crop.y}px) scale(${crop.zoom})` } : {}
})

const cropZoomPercent = computed({
  get: () => Math.round((avatarCrop.value?.zoom || 1) * 100),
  set: (value) => {
    if (!avatarCrop.value) return
    avatarCrop.value.zoom = Number(value) / 100
    clampCrop()
  }
})

/* 图片始终盖满圆形取景框：缩放 100% 时正好铺满，拖动/滚轮都在可视区内调整 */
function clampCrop() {
  const crop = avatarCrop.value
  if (!crop) return
  const zoom = Math.min(CROP_MAX_ZOOM, Math.max(1, Number(crop.zoom) || 1))
  const base = Math.max(CROP_STAGE / crop.width, CROP_STAGE / crop.height)
  const limitX = Math.max(0, (crop.width * base * zoom - CROP_STAGE) / 2)
  const limitY = Math.max(0, (crop.height * base * zoom - CROP_STAGE) / 2)
  crop.zoom = zoom
  crop.x = Math.min(limitX, Math.max(-limitX, Number(crop.x) || 0))
  crop.y = Math.min(limitY, Math.max(-limitY, Number(crop.y) || 0))
}

function releaseCrop() {
  if (avatarCrop.value?.revoke) URL.revokeObjectURL(avatarCrop.value.revoke)
  avatarCrop.value = null
  cropDragging.value = false
  cropDragOrigin = null
}

function startCrop(src, revoke) {
  avatarError.value = ''
  const image = new Image()
  image.onload = () => {
    releaseCrop()
    avatarCrop.value = {
      el: image,
      src,
      revoke,
      width: image.naturalWidth || CROP_STAGE,
      height: image.naturalHeight || CROP_STAGE,
      zoom: 1,
      x: 0,
      y: 0
    }
    clampCrop()
  }
  image.onerror = () => {
    if (revoke) URL.revokeObjectURL(revoke)
    avatarError.value = '这张图片浏览器读不了，换一张 JPG / PNG 试试'
  }
  image.src = src
}

function pickAvatarFile(event) {
  const file = event.target?.files?.[0]
  if (event.target) event.target.value = ''
  if (!file) return
  if (!file.type.startsWith('image/')) {
    avatarError.value = '请选择图片文件'
    return
  }
  const src = URL.createObjectURL(file)
  startCrop(src, src)
}

/* 重新调整已有头像：把当前存下来的图重新放进取景框 */
function openCropFromCurrent() {
  startCrop(avatarImgBySide(editingSide.value), null)
}

let cropDragOrigin = null

function startCropDrag(event) {
  if (!avatarCrop.value) return
  cropDragging.value = true
  cropDragOrigin = { px: event.clientX, py: event.clientY, x: avatarCrop.value.x, y: avatarCrop.value.y }
  if (event.currentTarget?.setPointerCapture) event.currentTarget.setPointerCapture(event.pointerId)
}

function moveCropDrag(event) {
  if (!cropDragging.value || !cropDragOrigin || !avatarCrop.value) return
  avatarCrop.value.x = cropDragOrigin.x + (event.clientX - cropDragOrigin.px)
  avatarCrop.value.y = cropDragOrigin.y + (event.clientY - cropDragOrigin.py)
  clampCrop()
}

function endCropDrag() {
  cropDragging.value = false
  cropDragOrigin = null
}

function onCropWheel(event) {
  if (!avatarCrop.value) return
  avatarCrop.value.zoom += event.deltaY > 0 ? -0.08 : 0.08
  clampCrop()
}

function resetCrop() {
  if (!avatarCrop.value) return
  avatarCrop.value.zoom = 1
  avatarCrop.value.x = 0
  avatarCrop.value.y = 0
  clampCrop()
}

function closeCrop() {
  releaseCrop()
  avatarError.value = ''
}

/* 把取景框里的画面原样导出 512×512，服务端只负责落盘 */
async function applyCrop() {
  const crop = avatarCrop.value
  if (!crop) return
  const side = editingSide.value
  avatarApplying.value = true
  avatarError.value = ''
  try {
    const canvas = document.createElement('canvas')
    canvas.width = 512
    canvas.height = 512
    const ctx = canvas.getContext('2d')
    if (!ctx) throw new Error('当前浏览器不支持画布裁剪')
    ctx.fillStyle = '#ffffff'
    ctx.fillRect(0, 0, 512, 512)
    const base = Math.max(CROP_STAGE / crop.width, CROP_STAGE / crop.height)
    const scale = base * crop.zoom
    const drawW = crop.width * scale
    const drawH = crop.height * scale
    const ratio = 512 / CROP_STAGE
    const dx = (512 - drawW) / 2 + crop.x * ratio
    const dy = (512 - drawH) / 2 + crop.y * ratio
    ctx.drawImage(crop.el, dx, dy, drawW, drawH)
    const blob = await new Promise((resolve, reject) => {
      canvas.toBlob((data) => (data ? resolve(data) : reject(new Error('导出图片失败'))), 'image/jpeg', 0.92)
    })
    const form = new FormData()
    form.append('side', side)
    form.append('file', blob, side + '.jpg')
    const result = await api.upload('/api/ai/avatar/upload', form)
    if (result?.data) {
      // 图片已按取景框裁好，位置与缩放归零；顺带 PUT 一次，兼容未重启的旧后端
      const payload = { ai: { ...result.data.ai }, me: { ...result.data.me } }
      payload[side] = { ...payload[side], x: 50, y: 50, s: 100 }
      const normalized = await api.put('/api/ai/avatar', payload)
      avatars.value = normalized?.data || result.data
      avatarDraft.value = { ...avatars.value[side] }
    }
    closeCrop()
  } catch (cause) {
    avatarError.value = cause?.message || '保存头像失败'
  } finally {
    avatarApplying.value = false
  }
}

async function loadAvatars() {
  try {
    const result = await api.get('/api/ai/avatar')
    if (result?.data?.ai) avatars.value = result.data
  } catch {
    /* 头像接口不可用时保留 emoji 兜底 */
  }
}
const question = ref('')
const sending = ref(false)
const error = ref('')
const messages = ref([])
const context = ref({ commonName: '', scientificName: '' })
const messageList = ref(null)

const examples = ['介绍一下喜鹊', '夜鹭一般住在哪里', '麻雀吃什么', '如何区分白鹭和苍鹭']

/* ===== 拍照识别 ===== */
const pendingImage = ref(null)
const pendingUrl = ref('')
const fileInput = ref(null)

function pickImage() {
  fileInput.value?.click()
}

const dragActive = ref(false)

function onPickImage(event) {
  const file = event.target?.files?.[0]
  event.target.value = ''
  handleFile(file)
}

function handleFile(file) {
  if (!file) return
  if (!['image/jpeg', 'image/png', 'image/webp'].includes(file.type)) {
    error.value = '只支持 JPG / PNG / WebP'
    return
  }
  if (file.size > 10 * 1024 * 1024) {
    error.value = '图片不能超过 10MB'
    return
  }
  clearPending()
  pendingImage.value = file
  pendingUrl.value = URL.createObjectURL(file)
  error.value = ''
}

function onDragOver(event) {
  if (!Array.from(event.dataTransfer?.types || []).includes('Files')) return
  event.preventDefault()
  if (!open.value) open.value = true
  dragActive.value = true
}

function onDragLeave(event) {
  if (event.currentTarget && event.relatedTarget && event.currentTarget.contains(event.relatedTarget)) return
  dragActive.value = false
}

function onDropImage(event) {
  event.preventDefault()
  dragActive.value = false
  const file = event.dataTransfer?.files?.[0]
  if (!file) return
  if (!open.value) open.value = true
  handleFile(file)
  sendImage()
}

function clearPending() {
  if (pendingUrl.value) URL.revokeObjectURL(pendingUrl.value)
  pendingImage.value = null
  pendingUrl.value = ''
}

async function sendImage() {
  if (!pendingImage.value || sending.value) return
  error.value = ''
  const file = pendingImage.value
  const url = pendingUrl.value
  const name = file.name
  pendingImage.value = null
  pendingUrl.value = ''
  messages.value.push({ role: 'user', text: '识别这张照片', image: url, imageName: name })
  sending.value = true
  await scrollToBottom()
  try {
    const form = new FormData()
    form.append('file', file)
    const result = await api.upload('/api/ai/identify', form)
    const overview = describeIdentify(result)
    const statusText = result?.status === 'ok'
      ? `${result.latencyMs}ms`
      : (result?.status === 'multi' ? '多个可能' : '不太确定')
    messages.value.push({
      role: 'assistant',
      text: overview.text,
      candidates: overview.candidates,
      status: overview.status,
      meta: `识图 · ${statusText}`
    })
  } catch (cause) {
    messages.value.push({ role: 'assistant', text: cause?.message || '识别失败，稍后再试一次。' })
  } finally {
    sending.value = false
    await scrollToBottom()
  }
}

function describeIdentify(result) {
  const all = (result.candidates || []).slice(0, 5);
  const matched = all.filter((c) => c.matched);
  const status = result?.status || 'unknown';
  const pct = (c) => ((c.confidence || 0) * 100).toFixed(1);
  if (!matched.length) {
    return { text: '这张照片恋恋没认出来。能靠近一点、拍清楚头部和侧面吗？', candidates: [], status };
  }
  const top = matched[0];
  // 只有 status=ok 才当成"答案"报；multi / unknown 一律降级成"可能"，避免把低分候选说死。
  if (status === 'ok') {
    const lines = [
      `**${top.commonName}** · 匹配度 ${pct(top)}%`,
      `学名 ${top.scientificName}`
    ];
    if (result.knowledgeFacts && result.knowledgeFacts.length) {
      lines.push(result.knowledgeFacts[0]);
    }
    return { text: lines.join('\n'), candidates: all, status };
  }
  const hints = matched.slice(0, 2).map((c) => `${c.commonName}（${pct(c)}%）`).join('、');
  if (status === 'multi') {
    return {
      text: `照片里可能有几只鸟，恋恋只能说可能是 ${hints}。\n告诉恋恋你想问哪一只，或者裁剪到单只再试一次？`,
      candidates: matched, status
    };
  }
  return {
    text: `这张照片恋恋不确定，只能说「有点像」${hints}。\n能靠近一点、拍清楚头部和侧面吗？`,
    candidates: matched, status
  };
}

function clampFab(x, y) {
  const maxX = Math.max(0, window.innerWidth - FAB_SIZE)
  const maxY = Math.max(0, window.innerHeight - FAB_SIZE)
  return [Math.min(Math.max(0, x), maxX), Math.min(Math.max(0, y), maxY)]
}

function restoreFab() {
  let x = window.innerWidth - FAB_SIZE - 24
  let y = window.innerHeight - FAB_SIZE - 24
  try {
    const saved = JSON.parse(localStorage.getItem(FAB_STORE) || 'null')
    if (saved && Number.isFinite(saved.x) && Number.isFinite(saved.y)) {
      x = saved.x
      y = saved.y
    }
  } catch (e) { /* 忽略损坏的本地记录 */ }
  const [cx, cy] = clampFab(x, y)
  fabX.value = cx
  fabY.value = cy
}

function startDrag(event) {
  if (event.button !== undefined && event.button !== 0) return
  const point = event.touches ? event.touches[0] : event
  const originX = point.clientX
  const originY = point.clientY
  const baseX = fabX.value
  const baseY = fabY.value
  let moved = false

  const move = (e) => {
    const p = e.touches ? e.touches[0] : e
    const dx = p.clientX - originX
    const dy = p.clientY - originY
    if (!moved && Math.hypot(dx, dy) > 5) {
      moved = true
      dragging.value = true
    }
    if (!moved) return
    if (e.cancelable) e.preventDefault()
    const [nx, ny] = clampFab(baseX + dx, baseY + dy)
    fabX.value = nx
    fabY.value = ny
  }

  const end = () => {
    window.removeEventListener('mousemove', move)
    window.removeEventListener('mouseup', end)
    window.removeEventListener('touchmove', move)
    window.removeEventListener('touchend', end)
    dragging.value = false
    if (moved) {
      try {
        localStorage.setItem(FAB_STORE, JSON.stringify({ x: fabX.value, y: fabY.value }))
      } catch (e) { /* 隐私模式忽略 */ }
    } else {
      open.value = true
    }
  }

  window.addEventListener('mousemove', move, { passive: false })
  window.addEventListener('mouseup', end)
  window.addEventListener('touchmove', move, { passive: false })
  window.addEventListener('touchend', end)
}

function keepFabInView() {
  const [nx, ny] = clampFab(fabX.value, fabY.value)
  fabX.value = nx
  fabY.value = ny
}

function receiveAsk(event) {
  const detail = event.detail || {}
  open.value = true
  context.value = {
    commonName: detail.commonName || '',
    scientificName: detail.scientificName || ''
  }
  question.value = detail.question
    || (detail.commonName ? `介绍一下${detail.commonName}` : '')
  error.value = ''
}

function escapeHtml(text) {
  return String(text == null ? '' : text)
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
}

function renderText(text) {
  return escapeHtml(String(text || ''))
    .replace(/\*\*(.+?)\*\*/g, '<strong>$1</strong>')
    .replace(/\n/g, '<br>')
}

async function send(text = question.value) {
  const value = String(text || '').trim()
  if (!value || sending.value) return
  error.value = ''
  messages.value.push({ role: 'user', text: value })
  question.value = ''
  sending.value = true
  await scrollToBottom()
  try {
    const result = await api.post('/api/ai/chat', {
      question: value,
      commonName: context.value.commonName,
      scientificName: context.value.scientificName
    })
    messages.value.push({
      role: 'assistant',
      text: result.reply,
      meta: `${result.mode} · ${result.latencyMs}ms`
    })
    const firstBird = result.birds?.[0]
    if (firstBird) {
      context.value = {
        commonName: firstBird.commonName || context.value.commonName,
        scientificName: firstBird.scientificName || context.value.scientificName
      }
    }
  } catch (sendError) {
    error.value = sendError.message || '鸟类对话失败，请稍后重试。'
  } finally {
    sending.value = false
    await scrollToBottom()
  }
}

function clearConversation() {
  messages.value = []
  error.value = ''
  context.value = { commonName: '', scientificName: '' }
}

async function scrollToBottom() {
  await nextTick()
  if (messageList.value) messageList.value.scrollTop = messageList.value.scrollHeight
}

onMounted(() => {
  restoreFab()
  loadAvatars()
  window.addEventListener('ai-birds:ask', receiveAsk)
  window.addEventListener('resize', keepFabInView)
})
onBeforeUnmount(() => {
  window.removeEventListener('ai-birds:ask', receiveAsk)
  window.removeEventListener('resize', keepFabInView)
})
</script>

<template>
  <div
    v-if="!open"
    class="bird-chat-fab"
    :class="{ dragging }"
    :style="{ left: fabX + 'px', top: fabY + 'px' }"
    role="button"
    tabindex="0"
    aria-label="问AI · 恋恋"
    @mousedown="startDrag"
    @touchstart="startDrag"
    @dragover="onDragOver"
    @dragleave="onDragLeave"
    @drop="onDropImage"
    @keydown.enter="open = true"
    @keydown.space.prevent="open = true"
  >
    <span class="fab-bubble">问AI</span>
    <img class="fab-art" src="/image/koshi.png" alt="" draggable="false" />
  </div>

  <section
    v-else
    class="bird-chat-panel"
    :class="{ maximized }"
    aria-label="鸟类知识问答"
    @dragover="onDragOver"
    @dragleave="onDragLeave"
    @drop="onDropImage"
  >
    <!-- 背景层：全屏用风景动图，小窗用蘑菇彩蛋 -->
    <div class="chat-bg" aria-hidden="true">
      <template v-if="maximized">
        <div class="chat-bg__full"></div>
        <div class="chat-bg__veil"></div>
      </template>
      <div v-else class="chat-bg__mush">
        <span class="chat-bg__bubble">又是菇…</span>
        <img src="/image/splash-orb.webp" alt="" loading="lazy" decoding="async" />
      </div>
    </div>

    <header>
      <div>
        <span><Bird :size="17" /></span>
        <div><strong>问问恋恋</strong><small>本地鸟类知识问答</small></div>
      </div>
      <div class="bird-chat-actions">
        <button type="button" title="头像设置" @click="openAvatarSetting"><Settings :size="15" /></button>
        <button type="button" :title="maximized ? '还原小窗' : '手机视窗'" @click="maximized = !maximized">
          <Smartphone :size="15" />
        </button>
        <button type="button" title="清空对话" @click="clearConversation"><Trash2 :size="15" /></button>
        <button type="button" aria-label="关闭对话" @click="open = false"><X :size="17" /></button>
      </div>
    </header>

    <div v-if="showAvatarSetting" class="avatar-setting">
      <div class="avatar-setting-head">
        <strong>头像设置</strong>
        <button type="button" aria-label="关闭设置" @click="showAvatarSetting = false"><X :size="14" /></button>
      </div>
      <div class="avatar-tabs">
        <button type="button" :class="{ active: editingSide === 'ai' }" @click="switchSide('ai')">恋恋</button>
        <button type="button" :class="{ active: editingSide === 'me' }" @click="switchSide('me')">我</button>
      </div>
      <div class="avatar-preview">
        <span class="preview-circle">
          <img v-if="avatarDraft.kind === 'image'" :src="avatarImgBySide(editingSide)"
               :style="{ transform: draftTransform }" alt="" />
          <span v-else class="preview-emoji" :style="{ transform: draftTransform }">{{ avatarDraft.ch || '?' }}</span>
        </span>
      </div>
      <div class="avatar-type">
        <label><input v-model="avatarDraft.kind" type="radio" value="image" /> 图片</label>
        <label><input v-model="avatarDraft.kind" type="radio" value="emoji" /> emoji</label>
      </div>
      <template v-if="avatarDraft.kind === 'image'">
        <label class="avatar-upload">
          <span>上传图片（在圆形取景框里拖动、滚轮缩放）</span>
          <input ref="avatarFileInput" type="file" accept="image/*" :disabled="avatarApplying" @change="pickAvatarFile" />
        </label>
        <button v-if="!avatarCrop" type="button" class="avatar-repick" @click="openCropFromCurrent">调整当前图片</button>
        <div v-if="avatarCrop" class="avatar-crop-wrap">
          <div class="avatar-crop" :class="{ dragging: cropDragging }"
               @pointerdown="startCropDrag" @pointermove="moveCropDrag"
               @pointerup="endCropDrag" @pointercancel="endCropDrag" @wheel.prevent="onCropWheel">
            <img :src="avatarCrop.src" :style="cropImageStyle" alt="" draggable="false" />
          </div>
          <label class="avatar-field"><span>缩放 {{ cropZoomPercent }}%（可用滚轮或拖动滑块）</span>
            <input v-model.number="cropZoomPercent" type="range" min="100" max="300" /></label>
          <div class="avatar-crop-actions">
            <button type="button" @click="resetCrop">重置</button>
            <button type="button" :disabled="avatarApplying" @click="closeCrop">取消</button>
            <button type="button" class="primary" :disabled="avatarApplying" @click="applyCrop">
              {{ avatarApplying ? '上传中…' : '应用并保存' }}
            </button>
          </div>
        </div>
      </template>
      <label v-else class="avatar-field">
        <span>字符</span>
        <input v-model="avatarDraft.ch" maxlength="4" />
      </label>
      <p v-if="avatarError" class="avatar-error">{{ avatarError }}</p>
      <button type="button" class="avatar-save" :disabled="avatarSaving" @click="saveAvatar">
        {{ avatarSaving ? '保存中…' : '保存' }}
      </button>
    </div>

    <div v-if="dragActive" class="chat-dropzone">
      <Camera :size="26" />
      <strong>松手，恋恋来看看这是谁</strong>
      <span>支持 JPG / PNG / WebP，10MB 以内</span>
    </div>

    <div ref="messageList" class="bird-chat-messages">
      <article v-if="!messages.length" class="bird-chat-welcome">
        <p class="welcome-lead">恋恋是这座鸟类图鉴的向导。</p>
        <p>说个鸟名，或直接发一张照片 —— 恋恋会告诉你它叫什么、吃什么、住在哪、怎么一眼认出来。</p>
        <div>
          <button v-for="example in examples" :key="example" type="button" @click="send(example)">{{ example }}</button>
        </div>
      </article>
      <article v-for="(item, index) in messages" :key="index" :class="['bird-chat-message', item.role]">
        <span class="msg-avatar" :class="item.role">
          <img v-if="slotOf(item.role).kind === 'image'" :src="avatarImgUrl(item.role)"
               :style="{ transform: avatarTransform(item.role) }" alt="" draggable="false" />
          <span v-else class="msg-emoji" :style="{ transform: avatarTransform(item.role) }">{{ slotOf(item.role).ch }}</span>
        </span>
        <div>
          <img v-if="item.image" :src="item.image" class="msg-photo" alt="" />
          <p v-html="renderText(item.text)"></p>
          <div v-if="item.candidates && item.candidates.length" class="msg-cands">
            <p v-if="item.status && item.status !== 'ok'" class="cand-hint">以下是模型给出的可能，仅供参考</p>
            <div v-for="(c, ci) in item.candidates" :key="ci" class="cand-row" :class="{ dim: !c.matched }">
              <span class="cand-name">{{ c.commonName }}</span>
              <span class="cand-bar"><i :style="{ width: Math.round((c.confidence || 0) * 100) + '%' }"></i></span>
              <b class="cand-pct">{{ Math.round((c.confidence || 0) * 100) }}%</b>
            </div>
          </div>
          <small v-if="item.meta">{{ item.meta }}</small>
        </div>
      </article>
      <article v-if="sending" class="bird-chat-message assistant pending">
        <span class="msg-avatar assistant">
          <img v-if="slotOf('assistant').kind === 'image'" :src="avatarImgUrl('assistant')"
               :style="{ transform: avatarTransform('assistant') }" alt="" draggable="false" />
          <span v-else class="msg-emoji" :style="{ transform: avatarTransform('assistant') }">{{ slotOf('assistant').ch }}</span>
        </span>
        <div><LoaderCircle class="spin" :size="15" /> 正在思考，CPU 模式可能需要 10–40 秒…</div>
      </article>
    </div>

    <div v-if="context.commonName" class="bird-chat-context">
      当前话题：{{ context.commonName }}
      <button type="button" @click="context = { commonName: '', scientificName: '' }">×</button>
    </div>
    <p v-if="error" class="bird-chat-error">{{ error }}</p>
    <div v-if="pendingUrl" class="chat-pending">
      <img :src="pendingUrl" alt="" />
      <span>要识别这张吗？</span>
      <button type="button" class="pending-send" :disabled="sending" @click="sendImage">识别</button>
      <button type="button" class="pending-cancel" @click="clearPending"><X :size="13" /></button>
    </div>

    <form class="bird-chat-form" @submit.prevent="send()">
      <button
        type="button"
        class="chat-camera"
        title="上传照片识别"
        aria-label="上传照片识别"
        :disabled="sending"
        @click="pickImage"
      >
        <Camera :size="18" />
        <span>图片</span>
      </button>
      <textarea v-model="question" maxlength="500" rows="2" placeholder="问问恋恋关于鸟类的事情…" @keydown.enter.exact.prevent="send()"></textarea>
      <button type="submit" class="chat-send" :disabled="sending || !question.trim()" aria-label="发送">
        <Send :size="17" />
        <span>发送</span>
      </button>
      <input ref="fileInput" type="file" accept="image/jpeg,image/png,image/webp" hidden @change="onPickImage" />
    </form>
  </section>
</template>

<style scoped>
.bird-chat-fab { position: fixed; z-index: 2400; width: 96px; height: 96px; cursor: grab; user-select: none; -webkit-user-select: none; touch-action: none; filter: drop-shadow(0 10px 22px rgba(8,30,18,.26)); }
.bird-chat-fab.dragging { cursor: grabbing; }
.bird-chat-fab .fab-art { display: block; width: 100%; height: 100%; object-fit: contain; pointer-events: none; -webkit-user-drag: none; }
.bird-chat-fab .fab-bubble { position: absolute; left: 50%; bottom: calc(100% + 2px); transform: translateX(-50%); padding: 4px 10px; border: 1px solid #9db7a5; border-radius: 12px; background: #fff; color: var(--forest); font-size: 12px; font-weight: 800; letter-spacing: .02em; white-space: nowrap; pointer-events: none; box-shadow: 0 4px 12px rgba(8,30,18,.14); }
.bird-chat-fab .fab-bubble::after { content: ""; position: absolute; left: 50%; margin-left: -4px; bottom: -5px; width: 8px; height: 8px; border-right: 1px solid #9db7a5; border-bottom: 1px solid #9db7a5; background: #fff; transform: rotate(45deg); }
.bird-chat-panel > * { position: relative; z-index: 1; }
.bird-chat-panel > .chat-bg { position: absolute; z-index: 0; }

.bird-chat-panel { position: fixed; overflow: hidden; z-index: 2400; right: 24px; bottom: 24px; width: min(390px, calc(100vw - 32px)); height: min(590px, calc(100vh - 48px)); display: grid; grid-template-rows: auto minmax(0, 1fr) auto auto auto; border: 1px solid #cfdcd3; background: #f8faf8; box-shadow: 0 24px 70px rgba(8,30,18,.28); }
.bird-chat-panel.maximized {
  top: 50%; left: 50%; right: auto; bottom: auto;
  width: min(1240px, 74vw);
  height: min(920px, 88vh);
  transform: translate(-50%, -50%);
  border-radius: 20px;
  box-shadow: 0 32px 90px rgba(8,30,18,.34);
}
.bird-chat-panel.maximized .bird-chat-messages { padding: 16px 15px; }
.bird-chat-panel.maximized .bird-chat-message { grid-template-columns: 32px minmax(0, 1fr); gap: 9px; }
.bird-chat-panel.maximized .bird-chat-message.user { grid-template-columns: minmax(0, 1fr) 32px; }
.bird-chat-panel.maximized .bird-chat-message > .msg-avatar { width: 32px; height: 32px; }
.bird-chat-panel.maximized .bird-chat-message > div {
  max-width: min(560px, 62%);
  padding: 12px 14px;
  font-size: 13px;
  line-height: 1.75;
  border-radius: 14px;
}
.bird-chat-panel.maximized .bird-chat-message small { font-size: 10px; }

/* 背景层 */
.chat-bg { position: absolute; inset: 0; overflow: hidden; pointer-events: none; }

.chat-bg__full {
  position: absolute;
  inset: 0;
  background: url('/image/chat-bg-full.gif') center / cover no-repeat;
  /* 大屏不做虚化：原图铺满整个面板 */
  opacity: 1;
  /* 动图本身帧率不高（6 帧），不额外加滤镜，省一层合成开销 */
}

.chat-bg__veil {
  position: absolute;
  inset: 0;
  /* 只留极淡的边角过渡，保证顶部标题与底部输入区不打架 */
  background: linear-gradient(180deg, rgba(248, 250, 248, .38) 0%, rgba(248, 250, 248, 0) 26%, rgba(248, 250, 248, 0) 72%, rgba(248, 250, 248, .55) 100%);
}

.chat-bg__mush {
  position: absolute;
  right: 4px;
  bottom: 78px;
  width: 104px;
  opacity: .92;
  animation: chatMushBob 4.6s ease-in-out infinite;
}

.chat-bg__mush img { display: block; width: 100%; height: auto; }

.chat-bg__bubble {
  position: absolute;
  left: -32%;
  top: -4%;
  padding: 4px 8px;
  border-radius: 10px;
  border: 1px solid #dbe7df;
  background: rgba(255, 255, 255, .95);
  color: #2c6b4e;
  font-size: 10px;
  font-weight: 700;
  white-space: nowrap;
  box-shadow: 0 6px 14px rgba(18, 44, 34, .12);
}

.chat-bg__bubble::after {
  content: '';
  position: absolute;
  right: 8px;
  bottom: -5px;
  width: 8px;
  height: 8px;
  background: rgba(255, 255, 255, .95);
  border-right: 1px solid #dbe7df;
  border-bottom: 1px solid #dbe7df;
  transform: rotate(45deg);
}

@keyframes chatMushBob {
  0%, 100% { transform: translateY(0); }
  50% { transform: translateY(-4px); }
}

@media (prefers-reduced-motion: reduce) {
  .chat-bg__mush { animation: none; }
}
.bird-chat-panel > header { display: flex; align-items: center; justify-content: space-between; gap: 12px; padding: 13px 14px; background: #173d2a; color: #fff; }
.bird-chat-panel > header > div { display: flex; align-items: center; gap: 9px; }
.bird-chat-panel > header > div > span { width: 31px; height: 31px; display: grid; place-items: center; border-radius: 50%; background: rgba(255,255,255,.12); }
.bird-chat-panel header strong, .bird-chat-panel header small { display: block; }
.bird-chat-panel header strong { font-size: 12px; }
.bird-chat-panel header small { margin-top: 2px; color: #b9cabd; font-size: 8px; }
.bird-chat-actions { display: flex; gap: 4px; }
.bird-chat-actions button { width: 28px; height: 28px; display: grid; place-items: center; border: 0; background: rgba(255,255,255,.1); color: #fff; cursor: pointer; }
.bird-chat-messages { min-height: 0; overflow-y: auto; padding: 13px; }
.bird-chat-welcome { padding: 15px; border: 1px solid #dce6df; background: #fff; color: #617469; font-size: 10px; line-height: 1.7; }
.bird-chat-welcome p { margin: 0; }
.bird-chat-welcome .welcome-lead { margin-bottom: 6px; color: var(--forest); font-size: 12px; font-weight: 800; }
.avatar-setting { position: absolute; inset: 52px 0 0 0; z-index: 6; display: grid; gap: 9px; align-content: start; padding: 14px; overflow-y: auto; background: #fff; }
.avatar-setting-head { display: flex; align-items: center; justify-content: space-between; }
.avatar-setting-head strong { font-size: 12px; color: #1c4632; }
.avatar-setting-head button { border: 0; background: none; cursor: pointer; color: #617469; }
.avatar-tabs { display: flex; gap: 6px; }
.avatar-tabs button { flex: 1; padding: 6px; border: 1px solid #cfdbd2; background: #f4f8f5; color: #486453; font-size: 11px; cursor: pointer; }
.avatar-tabs button.active { border-color: #1c4632; background: #1c4632; color: #fff; }
.avatar-preview { display: grid; place-items: center; padding: 6px 0; }
.preview-circle { width: 84px; height: 84px; display: grid; place-items: center; overflow: hidden; border-radius: 50%; background: #eef6f0; }
.preview-circle img { width: 100%; height: 100%; object-fit: cover; }
.preview-emoji { font-size: 40px; line-height: 1; }
.avatar-type { display: flex; gap: 14px; font-size: 11px; color: #486453; }
.avatar-type label { display: flex; align-items: center; gap: 4px; cursor: pointer; }
.avatar-field { display: grid; gap: 3px; font-size: 10px; color: #617469; }
.avatar-upload { display: grid; gap: 4px; font-size: 10px; color: #617469; }
.avatar-upload input[type=file] { font-size: 10px; }
.avatar-field input[type=text], .avatar-field input:not([type]) { padding: 5px 7px; border: 1px solid #cfdbd2; font-size: 11px; }
.avatar-repick { padding: 6px; border: 1px solid #cfdbd2; background: #f4f8f5; color: #486453; font-size: 11px; cursor: pointer; }
.avatar-crop-wrap { display: grid; gap: 6px; }
.avatar-crop { position: relative; width: 220px; height: 220px; margin: 0 auto; border-radius: 50%; overflow: hidden; background: #eef6f0; cursor: grab; touch-action: none; }
.avatar-crop.dragging { cursor: grabbing; }
.avatar-crop img { width: 100%; height: 100%; object-fit: cover; pointer-events: none; user-select: none; }
.avatar-crop-actions { display: flex; gap: 6px; }
.avatar-crop-actions button { flex: 1; padding: 6px; border: 1px solid #cfdbd2; background: #f4f8f5; color: #486453; font-size: 11px; cursor: pointer; }
.avatar-crop-actions button.primary { border-color: #1c4632; background: #1c4632; color: #fff; font-weight: 700; }
.avatar-crop-actions button:disabled { cursor: progress; opacity: .6; }
.avatar-error { margin: 0; font-size: 10px; color: #b3261e; }
.avatar-save { position: sticky; bottom: 0; margin-top: 4px; padding: 9px; border: 0; background: #1c4632; color: #fff; font-size: 11px; font-weight: 700; cursor: pointer; box-shadow: 0 -8px 12px #fff; }
.avatar-save:disabled { opacity: .6; cursor: default; }
.bird-chat-welcome > div { display: flex; flex-wrap: wrap; gap: 5px; margin-top: 10px; }
.bird-chat-welcome button { padding: 5px 7px; border: 1px solid #cfdbd2; background: #f4f8f5; color: #486453; font-size: 8px; cursor: pointer; }
.bird-chat-message { display: grid; grid-template-columns: 25px minmax(0, 1fr); gap: 7px; align-items: start; margin-bottom: 10px; }
.bird-chat-message > .msg-avatar {
  width: 28px; height: 28px; display: grid; place-items: center; overflow: hidden;
  border-radius: 50%; background: #e3eee7; color: var(--forest);
  font-size: 11px; font-weight: 700; flex: 0 0 28px;
  box-shadow: 0 1px 3px rgba(12, 42, 26, .12);
}
.bird-chat-message > .msg-avatar img { width: 100%; height: 100%; object-fit: cover; border-radius: 50%; }
.bird-chat-message > .msg-avatar .msg-emoji { font-size: 15px; line-height: 1; }
.bird-chat-message > .msg-avatar.user { background: #edf0ed; color: #617166; border: 1px solid #dfe5e1; }
.bird-chat-message .cand-hint {
  margin: 0 0 6px;
  font-size: 12px;
  color: #9a663e;
}

.msg-cands { display: grid; gap: 3px; margin-top: 4px; }
.bird-chat-message .cand-row { display: grid; grid-template-columns: 84px 1fr 40px; align-items: center; gap: 6px; font-size: 11px; }
.bird-chat-message .cand-row.dim { opacity: .52; }
.bird-chat-message .cand-name { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.bird-chat-message .cand-bar { height: 5px; border-radius: 3px; background: #e6ece8; overflow: hidden; }
.bird-chat-message .cand-bar i { display: block; height: 100%; background: #2f7d55; }
.bird-chat-message .cand-pct { text-align: right; font-weight: 700; color: #33544a; }
.bird-chat-message > .msg-avatar.assistant { background: #eaf3ec; border: 1px solid #cfe0d4; }
.bird-chat-message > div {
  padding: 9px 11px;
  background: #fff;
  border: 1px solid #dce5df;
  color: #42584b;
  font-size: 10px;
  line-height: 1.7;
  border-radius: 12px;
  max-width: 86%;
  min-width: 0;
  word-break: break-word;
}
.bird-chat-message.user { grid-template-columns: minmax(0, 1fr) 25px; }
.bird-chat-message.user > .msg-avatar { order: 2; }
.bird-chat-message.user > div { background: #e7f2ea; border-color: #cfe1d5; justify-self: end; }
.bird-chat-message p { margin: 0; white-space: pre-wrap; }
.bird-chat-message small { display: block; margin-top: 4px; color: #96a199; font-size: 7px; }
.bird-chat-message.pending > div { display: flex; align-items: center; gap: 6px; color: #788a7f; }
.bird-chat-context { display: flex; align-items: center; gap: 6px; width: fit-content; max-width: 100%; margin: 0 12px; padding: 6px 10px; border: 1px solid #dde6e0; border-radius: 10px; background: #f2f7f3; color: #5a7061; font-size: 8px; }
.bird-chat-panel.maximized .bird-chat-context { margin: 0 15px; }
.bird-chat-context button { margin-left: auto; border: 0; background: transparent; color: #849188; cursor: pointer; }
.bird-chat-error { margin: 0; padding: 8px 13px; background: #fff0ed; color: #a84e3e; font-size: 9px; }
.bird-chat-form { display: grid; grid-template-columns: 52px minmax(0, 1fr) auto; gap: 9px; padding: 11px; border-top: 1px solid #dce5df; background: #fff; align-items: stretch; }

/* 上传图片：做得像按钮，而不是一个小图标 */
.chat-camera {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 3px;
  width: 52px;
  border: 1.5px solid #b7cfc0;
  border-radius: 12px;
  background: linear-gradient(180deg, #f3f9f4, #e7f2ea);
  color: #1c5c40;
  cursor: pointer;
  transition: background .16s ease, border-color .16s ease, color .16s ease, transform .16s ease;
}

.chat-camera:hover:not(:disabled) {
  background: #1c5c40;
  border-color: #1c5c40;
  color: #fff;
  transform: translateY(-1px);
}

.chat-camera span { font-size: 11px; font-weight: 700; letter-spacing: .02em; line-height: 1; }
.chat-camera:disabled { opacity: .5; cursor: not-allowed; }

/* 发送：实体按钮 + 文字，禁用/可用一眼能分 */
.chat-send {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  padding: 0 15px;
  min-width: 88px;
  border-radius: 12px;
  background: linear-gradient(135deg, #1e6a4a, #14503a);
  color: #fff;
  font-size: 13px;
  font-weight: 700;
  letter-spacing: .02em;
  cursor: pointer;
  box-shadow: 0 8px 18px rgba(20, 80, 58, .22);
  transition: transform .16s ease, box-shadow .16s ease, background .16s ease;
}

.chat-send:hover:not(:disabled) { transform: translateY(-1px); box-shadow: 0 12px 22px rgba(20, 80, 58, .28); }

.chat-send:disabled {
  background: #e3ebe6;
  color: #93a89b;
  box-shadow: none;
  cursor: not-allowed;
}
.chat-dropzone { position: absolute; inset: 52px 0 0 0; z-index: 8; display: grid; place-content: center; justify-items: center; gap: 6px; border: 2px dashed #1c4632; background: rgba(238, 247, 241, .96); color: #1c4632; pointer-events: none; }
.chat-dropzone strong { font-size: 12px; }
.chat-dropzone span { font-size: 10px; color: #5c7265; }
.msg-photo { display: block; max-width: 168px; max-height: 168px; margin-bottom: 6px; border: 1px solid #dce5df; object-fit: cover; }
.chat-pending { display: flex; align-items: center; gap: 8px; padding: 8px 10px; border-top: 1px solid #dce5df; background: #f7fbf8; font-size: 10px; color: #486453; }
.chat-pending img { width: 40px; height: 40px; object-fit: cover; border: 1px solid #dce5df; }
.chat-pending .pending-send { padding: 5px 10px; border: 0; background: #1c4632; color: #fff; font-size: 10px; font-weight: 700; cursor: pointer; }
.chat-pending .pending-cancel { margin-left: auto; border: 0; background: none; color: #617469; cursor: pointer; }
.bird-chat-form textarea {
  min-height: 62px;
  resize: none;
  padding: 10px 11px;
  border: 1px solid #cfdbd2;
  border-radius: 12px;
  background: #fbfcfb;
  font: inherit;
  font-size: 12.5px;
  line-height: 1.6;
  color: #24382d;
  transition: border-color .16s ease, box-shadow .16s ease;
}

.bird-chat-form textarea::placeholder { color: #93a79a; }
.bird-chat-form textarea:focus { outline: none; border-color: #1e6a4a; box-shadow: 0 0 0 3px rgba(30, 106, 74, .12); }
.bird-chat-form button { border: 0; font: inherit; }
@media (max-width: 560px) {
  .bird-chat-fab { width: 78px; height: 78px; }
  .bird-chat-panel { right: 8px; bottom: 8px; width: calc(100vw - 16px); height: calc(100vh - 88px); }
}
</style>
