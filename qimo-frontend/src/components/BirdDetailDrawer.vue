<script setup>
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import {
  Bird,
  CalendarDays,
  Camera,
  Heart,
  HeartPulse,
  Leaf,
  LoaderCircle,
  MapPin,
  MessageCircle,
  Send,
  Shield,
  X
} from 'lucide-vue-next'
import { api } from '../api.js'
import BirdAlbumSection from './BirdAlbumSection.vue'
import { useSessionStore } from '../stores/session.js'

const props = defineProps({
  bird: { type: Object, default: null },
  loading: Boolean,
  error: { type: String, default: '' },
  sessionId: { type: Number, default: null }
})
const emit = defineEmits(['close', 'open-album-photo'])
const session = useSessionStore()
const status = ref({ observed: false, observationCount: 0, favorited: false })
const comments = ref([])
const articleSections = ref([])
const commentText = ref('')
const showObservationForm = ref(false)
const observationPhotoInput = ref(null)
const observationPhoto = ref(null)
const observationPhotoPreview = ref('')
const observationForm = ref({
  observedAt: todayValue(),
  location: '',
  quantity: 1,
  note: '',
  publishToGallery: false
})
const detailBusy = ref(false)
const actionBusy = ref('')
const actionMessage = ref('')
const actionError = ref('')

const imageStyle = computed(() => props.bird?.imageUrl
  ? { backgroundImage: `url("${props.bird.imageUrl}")` }
  : {})

function onKeydown(event) {
  if (event.key === 'Escape') emit('close')
}

function setBodyLock(locked) {
  document.body.style.overflow = locked ? 'hidden' : ''
}

watch(() => props.bird, (bird) => setBodyLock(Boolean(bird || props.loading)), {
  immediate: true
})
watch(() => props.bird?.commonName, loadCommunityDetails, { immediate: true })
watch(() => props.bird?.slug, loadArticle, { immediate: true })

function escapeHtml(text) {
  return String(text || '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
}

function formatSection(text) {
  if (!text) return ''
  const parts = []
  let listBuffer = []
  const flushList = () => {
    if (listBuffer.length) {
      parts.push(`<ul>${listBuffer.join('')}</ul>`)
      listBuffer = []
    }
  }
  for (const raw of String(text).split('\n')) {
    const line = escapeHtml(raw)
    if (!line.trim()) continue
    const bolded = line.replace(/\*\*(.+?)\*\*/g, '<strong>$1</strong>')
    if (bolded.startsWith('- ')) {
      listBuffer.push(`<li>${bolded.slice(2)}</li>`)
    } else {
      flushList()
      parts.push(`<p>${bolded}</p>`)
    }
  }
  flushList()
  return parts.join('')
}

async function loadArticle() {
  const slug = props.bird?.slug
  if (!slug) {
    articleSections.value = []
    return
  }
  try {
    const result = await api.get(`/api/birds/${encodeURIComponent(slug)}`)
    articleSections.value = Array.isArray(result.article) ? result.article : []
  } catch {
    articleSections.value = []
  }
}

async function loadCommunityDetails() {
  if (!props.bird?.commonName) {
    status.value = { observed: false, observationCount: 0, favorited: false }
    comments.value = []
    return
  }
  detailBusy.value = true
  actionError.value = ''
  try {
    const [statusResult, commentResult] = await Promise.all([
      api.get(`/api/social/bird-status?speciesId=${props.bird.id}&birdName=${encodeURIComponent(props.bird.commonName)}`),
      api.get(`/api/social/comments?birdName=${encodeURIComponent(props.bird.commonName)}`)
    ])
    status.value = {
      observed: Boolean(statusResult.observed),
      observationCount: Number(statusResult.observationCount) || 0,
      favorited: Boolean(statusResult.favorited)
    }
    comments.value = commentResult.comments || []
  } catch (error) {
    actionError.value = error.message || '观察记录加载失败。'
  } finally {
    detailBusy.value = false
  }
}

function startObservation() {
  actionMessage.value = ''
  actionError.value = ''
  if (!session.user) {
    session.openAuth('login')
    return
  }
  showObservationForm.value = true
}

async function saveObservation() {
  actionMessage.value = ''
  actionError.value = ''
  actionBusy.value = 'observation'
  try {
    const publishToGallery = Boolean(observationForm.value.publishToGallery)
    let photoUrl = ''
    if (observationPhoto.value) {
      const upload = new FormData()
      upload.append('file', observationPhoto.value, observationPhoto.value.name)
      const uploaded = await api.upload('/api/media/observation', upload)
      photoUrl = uploaded.url
    }
    const result = await api.post('/api/social/observation', {
      sessionId: props.sessionId,
      speciesId: props.bird.id,
      birdName: props.bird.commonName,
      ...observationForm.value,
      photoUrl
    })
    status.value.observed = true
    status.value.observationCount = Number(result.observationCount) || status.value.observationCount + 1
    showObservationForm.value = false
    observationForm.value = {
      observedAt: todayValue(),
      location: '',
      quantity: 1,
      note: '',
      publishToGallery: false
    }
    clearObservationPhoto()
    actionMessage.value = publishToGallery
      ? '观察记录已保存，照片已提交到公开图集审核。'
      : result.message || '观察记录已保存。'
  } catch (error) {
    actionError.value = error.message || '观察记录保存失败。'
  } finally {
    actionBusy.value = ''
  }
}

function selectObservationPhoto(event) {
  const selected = event.target?.files?.[0]
  if (!selected) return
  if (!['image/jpeg', 'image/png', 'image/webp'].includes(selected.type)) {
    actionError.value = '观察照片仅支持 JPEG、PNG 或 WebP。'
    return
  }
  if (selected.size > 10 * 1024 * 1024) {
    actionError.value = '观察照片不能超过 10 MB。'
    return
  }
  clearObservationPhoto()
  observationPhoto.value = selected
  observationPhotoPreview.value = URL.createObjectURL(selected)
}

function clearObservationPhoto() {
  if (observationPhotoPreview.value) URL.revokeObjectURL(observationPhotoPreview.value)
  observationPhoto.value = null
  observationPhotoPreview.value = ''
  if (observationPhotoInput.value) observationPhotoInput.value.value = ''
}

async function toggleFavorite() {
  actionMessage.value = ''
  actionError.value = ''
  if (!session.user) {
    session.openAuth('login')
    return
  }
  actionBusy.value = 'favorite'
  try {
    if (status.value.favorited) {
      await api.delete('/api/social/favorite', { birdName: props.bird.commonName })
    } else {
      await api.post('/api/social/favorite', { birdName: props.bird.commonName })
    }
    status.value.favorited = !status.value.favorited
    actionMessage.value = status.value.favorited ? '已加入收藏。' : '已取消收藏。'
  } catch (error) {
    actionError.value = error.message || '操作失败。'
  } finally {
    actionBusy.value = ''
  }
}

function askBird() {
  if (!props.bird) return
  window.dispatchEvent(new CustomEvent('ai-birds:ask', {
    detail: {
      question: `介绍一下${props.bird.commonName}`,
      commonName: props.bird.commonName,
      scientificName: props.bird.scientificName
    }
  }))
}

function todayValue() {
  const now = new Date()
  now.setMinutes(now.getMinutes() - now.getTimezoneOffset())
  return now.toISOString().slice(0, 10)
}

async function addComment() {
  if (!session.user) {
    session.openAuth('login')
    return
  }
  const content = commentText.value.trim()
  if (!content) return
  actionBusy.value = 'comment'
  actionError.value = ''
  actionMessage.value = ''
  try {
    await api.post('/api/social/comment', {
      birdName: props.bird.commonName,
      content
    })
    commentText.value = ''
    const result = await api.get(
      `/api/social/comments?birdName=${encodeURIComponent(props.bird.commonName)}`)
    comments.value = result.comments || []
    actionMessage.value = '观察评论已发布。'
  } catch (error) {
    actionError.value = error.message || '评论发布失败。'
  } finally {
    actionBusy.value = ''
  }
}

window.addEventListener('keydown', onKeydown)
onBeforeUnmount(() => {
  window.removeEventListener('keydown', onKeydown)
  clearObservationPhoto()
  setBodyLock(false)
})
</script>

<template>
  <Teleport to="body">
    <div class="bird-drawer-layer" @click.self="emit('close')">
      <aside class="bird-drawer" role="dialog" aria-modal="true" aria-labelledby="bird-drawer-title">
        <button class="bird-drawer-close icon-button" type="button" aria-label="关闭鸟类详情" @click="emit('close')">
          <X :size="19" />
        </button>

        <div v-if="loading" class="bird-drawer-state"><LoaderCircle class="spin" :size="22" /> 正在载入物种资料…</div>
        <div v-else-if="error" class="bird-drawer-state is-error">{{ error }}</div>

        <template v-else-if="bird">
          <div class="bird-drawer-image" :style="imageStyle">
            <div v-if="!bird.imageUrl" class="drawer-image-placeholder">
              <Bird :size="42" />
              <span>{{ bird.commonName }}</span>
            </div>
            <span v-if="bird.representative" class="representative-mark">代表物种</span>
          </div>

          <div class="bird-drawer-body">
            <p class="eyebrow">{{ bird.orderName }} / {{ bird.familyName }}</p>
            <div class="drawer-title-row">
              <div>
                <h2 id="bird-drawer-title">{{ bird.commonName }}</h2>
                <p>{{ bird.scientificName }}</p>
              </div>
              <span class="drawer-family">{{ bird.familyName }}</span>
            </div>

            <div class="drawer-taxonomy">
              <span>目 <strong>{{ bird.orderName }}</strong></span>
              <span>科 <strong>{{ bird.familyName }}</strong></span>
              <span>属 <strong>{{ bird.genusName || '未标注' }}</strong></span>
            </div>

            <p class="drawer-description">{{ bird.description }}</p>

            <dl class="drawer-facts">
              <div><dt><MapPin :size="15" />栖息地</dt><dd>{{ bird.habitats.join('、') || '未标注' }}</dd></div>
              <div><dt><CalendarDays :size="15" />居留类型</dt><dd>{{ bird.residency }}</dd></div>
              <div><dt><Bird :size="15" />常见程度</dt><dd>{{ bird.commonLevel }}</dd></div>
              <div><dt><Shield :size="15" />保护级别</dt><dd>{{ bird.protectionLevel }}</dd></div>
            </dl>

            <BirdAlbumSection
              :bird="bird"
              @open-photo="(photos, index) => emit('open-album-photo', photos, index)"
            />

            <section v-if="articleSections.length" class="drawer-article">
              <div class="drawer-section-heading">
                <div><strong>物种档案</strong><small>{{ articleSections.length }} 节</small></div>
              </div>
              <details v-for="sec in articleSections" :key="sec.section" class="drawer-article-block" :open="sec.section === 'intro' || sec.section === 'morph'">
                <summary>{{ sec.title }}</summary>
                <div class="drawer-article-body" v-html="formatSection(sec.content)"></div>
              </details>
            </section>

            <section class="drawer-observation">
              <div class="drawer-section-heading">
                <div><strong>我的观察</strong><small>记录一次相遇</small></div>
                <LoaderCircle v-if="detailBusy" class="spin" :size="15" />
              </div>
              <div class="drawer-observation-actions">
                <button class="button button-primary" type="button" :disabled="actionBusy === 'observation'" @click="startObservation">
                  <LoaderCircle v-if="actionBusy === 'observation'" class="spin" :size="14" /><Bird v-else :size="14" />
                  {{ status.observed ? '再次记录' : '记录观察' }}
                </button>
                <button class="button button-outline" type="button" :aria-pressed="status.favorited" :disabled="actionBusy === 'favorite'" @click="toggleFavorite">
                  <Heart :size="14" :fill="status.favorited ? 'currentColor' : 'none'" />
                  {{ status.favorited ? '已收藏' : '收藏物种' }}
                </button>
                <button v-if="session.hasPermission('ai.chat')" class="button button-outline" type="button" @click="askBird">
                  <MessageCircle :size="14" />问问恋恋
                </button>
              </div>
              <p v-if="status.observed" class="observation-count">已观察 {{ status.observationCount }} 次</p>
              <form v-if="showObservationForm" class="observation-form" @submit.prevent="saveObservation">
                <div class="observation-form-grid">
                  <label>日期<input v-model="observationForm.observedAt" type="date" :max="todayValue()" required /></label>
                  <label>数量<input v-model.number="observationForm.quantity" type="number" min="1" max="9999" required /></label>
                </div>
                <label>地点<input v-model="observationForm.location" maxlength="128" placeholder="公园、河岸或保护区" /></label>
                <label>备注<textarea v-model="observationForm.note" maxlength="500" rows="2" placeholder="天气、行为或环境线索"></textarea></label>
                <div class="observation-photo-field">
                  <input ref="observationPhotoInput" type="file" accept="image/jpeg,image/png" @change="selectObservationPhoto" />
                  <div v-if="observationPhotoPreview" class="observation-photo-preview" :style="{ backgroundImage: `url('${observationPhotoPreview}')` }"></div>
                  <button class="observation-photo-button" type="button" @click="observationPhotoInput?.click()"><Camera :size="14" />{{ observationPhoto ? '更换观察照片' : '添加观察照片（可选）' }}</button>
                  <button v-if="observationPhoto" class="observation-photo-remove" type="button" @click="clearObservationPhoto">移除</button>
                </div>
                <label v-if="observationPhoto" class="gallery-publish-option">
                  <input v-model="observationForm.publishToGallery" type="checkbox" />
                  <span>同时投稿到“{{ bird.commonName }}”公开图集</span>
                  <small>提交后需要审核，审核通过才会公开显示。</small>
                </label>
                <div class="observation-form-actions">
                  <button class="button button-small button-outline" type="button" @click="showObservationForm = false">取消</button>
                  <button class="button button-small button-primary" type="submit" :disabled="actionBusy === 'observation'">保存观察</button>
                </div>
              </form>
              <p v-if="actionMessage" class="drawer-action-message">{{ actionMessage }}</p>
              <p v-if="actionError" class="drawer-action-error">{{ actionError }}</p>
            </section>

            <section class="drawer-comments">
              <div class="drawer-section-heading">
                <div><strong><MessageCircle :size="15" />观察交流</strong><small>{{ comments.length }} 条记录</small></div>
              </div>
              <form class="drawer-comment-form" @submit.prevent="addComment">
                <textarea v-model="commentText" maxlength="500" rows="3" :placeholder="session.user ? '分享观察时间、地点或行为线索' : '登录后参与观察交流'"></textarea>
                <button class="button button-outline" type="submit" :disabled="actionBusy === 'comment' || !commentText.trim()">
                  <LoaderCircle v-if="actionBusy === 'comment'" class="spin" :size="14" /><Send v-else :size="14" />发布
                </button>
              </form>
              <p v-if="!comments.length" class="drawer-comments-empty">还没有交流记录，欢迎留下第一条观察。</p>
              <article v-for="comment in comments" :key="comment.id" class="drawer-comment">
                <span>{{ (comment.nickname || comment.username || '观').slice(0, 1) }}</span>
                <div>
                  <strong>{{ comment.nickname || comment.username }}</strong>
                  <p>{{ comment.content }}</p>
                  <time>{{ new Date(comment.created_at || comment.createdAt).toLocaleString('zh-CN') }}</time>
                </div>
              </article>
            </section>

            <div class="drawer-note">
              <Leaf :size="17" />
              <div>
                <strong>文明观鸟</strong>
                <p>保持安静和距离，不追逐、不投喂，也不靠近鸟巢与繁殖地。</p>
              </div>
            </div>

            <div class="drawer-health-note">
              <HeartPulse :size="15" />
              <span>分类与保护信息用于学习参考，具体记录请结合当地最新名录。</span>
            </div>
          </div>
        </template>
      </aside>
    </div>
  </Teleport>
</template>

<style scoped>
.bird-drawer-layer { position: fixed; z-index: 2100; inset: 0; display: flex; justify-content: end; background: rgba(12,28,21,.48); }
.bird-drawer { position: relative; width: min(470px, 100%); height: 100%; overflow-y: auto; background: #f7faf7; box-shadow: -18px 0 55px rgba(0,0,0,.18); }
.bird-drawer-close { position: fixed; z-index: 2; top: 16px; right: 16px; border-color: rgba(255,255,255,.42); background: rgba(20,38,29,.55); color: #fff; backdrop-filter: blur(8px); }
.bird-drawer-state { min-height: 100%; display: flex; align-items: center; justify-content: center; gap: 9px; padding: 30px; color: #64786d; font-size: 13px; }
.bird-drawer-state.is-error { color: #a34b3b; }
.bird-drawer-image { position: relative; height: 280px; background: linear-gradient(145deg, #315c4b, #17392d); background-position: center; background-size: cover; }
.bird-drawer-image::after { position: absolute; inset: 45% 0 0; background: linear-gradient(0deg, rgba(15,31,24,.66), transparent); content: ''; }
.drawer-image-placeholder { position: absolute; inset: 0; display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 10px; color: rgba(255,255,255,.82); font-size: 13px; letter-spacing: 3px; }
.representative-mark { position: absolute; z-index: 1; bottom: 16px; left: 23px; padding: 5px 9px; background: rgba(255,255,255,.9); color: #315f4b; font-size: 10px; font-weight: 700; }
.bird-drawer-body { padding: 26px 25px 40px; }
.drawer-title-row { display: flex; align-items: end; justify-content: space-between; gap: 14px; }
.drawer-title-row h2 { margin: 0; color: var(--ink); font-size: 32px; }
.drawer-title-row p { margin: 6px 0 0; color: #728278; font-size: 12px; font-style: italic; }
.drawer-family { flex: 0 0 auto; padding: 5px 9px; background: #e4efe7; color: #426b55; font-size: 10px; }
.drawer-taxonomy { display: grid; grid-template-columns: repeat(3, 1fr); margin-top: 22px; border-block: 1px solid #dbe5de; }
.drawer-taxonomy span { padding: 11px 8px; border-right: 1px solid #dbe5de; color: #87958c; font-size: 9px; text-align: center; }
.drawer-taxonomy span:last-child { border-right: 0; }
.drawer-taxonomy strong { display: block; margin-top: 4px; color: #3f574a; font-size: 11px; }
.drawer-description { margin: 22px 0; color: #586b60; font-size: 13px; line-height: 1.9; }
.drawer-article { margin: 20px 0; }
.drawer-article-block { border: 1px solid rgba(0, 0, 0, 0.08); border-radius: 10px; margin-bottom: 8px; background: #fff; }
.drawer-article-block > summary { cursor: pointer; padding: 10px 14px; font-size: 13px; font-weight: 600; list-style: none; display: flex; align-items: center; justify-content: space-between; }
.drawer-article-block > summary::-webkit-details-marker { display: none; }
.drawer-article-block > summary::after { content: "+"; font-weight: 400; color: #8a9a90; }
.drawer-article-block[open] > summary::after { content: "−"; }
.drawer-article-body { padding: 0 14px 12px; }
.drawer-article-body :deep(p) { margin: 0 0 8px; font-size: 12.5px; line-height: 1.85; color: #4a5a52; }
.drawer-article-body :deep(ul) { margin: 0 0 8px; padding-left: 18px; }
.drawer-article-body :deep(li) { font-size: 12.5px; line-height: 1.8; color: #4a5a52; margin-bottom: 3px; }
.drawer-article-body :deep(strong) { color: #22473a; font-weight: 600; }
.drawer-facts { display: grid; grid-template-columns: repeat(2, 1fr); gap: 1px; margin: 0; background: #dfe7e1; border: 1px solid #dfe7e1; }
.drawer-facts div { min-width: 0; padding: 13px; background: #fff; }
.drawer-facts dt { display: flex; align-items: center; gap: 6px; color: #829087; font-size: 9px; }
.drawer-facts dd { margin: 7px 0 0; color: #40564a; font-size: 12px; line-height: 1.55; }
.drawer-observation { margin-top: 20px; padding: 15px; border: 1px solid #dce5de; background: #fff; }
.drawer-section-heading { display: flex; align-items: center; justify-content: space-between; gap: 10px; }
.drawer-section-heading > div { display: flex; align-items: center; gap: 7px; }
.drawer-section-heading strong { display: flex; align-items: center; gap: 5px; color: #3c5548; font-size: 11px; }
.drawer-section-heading small { color: #8c9991; font-size: 8px; }
.drawer-observation-actions { display: grid; grid-template-columns: 1fr 1fr; gap: 7px; margin-top: 12px; }
.drawer-observation-actions .button { min-height: 36px; padding-inline: 8px; font-size: 10px; }
.observation-count { margin: 8px 0 0; color: #668071; font-size: 9px; }
.observation-form { display: flex; flex-direction: column; gap: 9px; margin-top: 12px; padding-top: 12px; border-top: 1px solid #e0e8e2; }
.observation-form label { display: flex; flex-direction: column; gap: 5px; color: #65786c; font-size: 9px; }
.observation-form input, .observation-form textarea { width: 100%; background: #fbfcfb; font-size: 10px; }
.observation-form-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 8px; }
.observation-photo-field { position: relative; display: flex; align-items: center; flex-wrap: wrap; gap: 7px; }
.observation-photo-field > input { position: absolute; width: 1px; height: 1px; overflow: hidden; opacity: 0; pointer-events: none; }
.observation-photo-preview { width: 100%; height: 110px; border: 1px solid #dce5de; background-color: #eef3ef; background-position: center; background-repeat: no-repeat; background-size: cover; }
.observation-photo-button, .observation-photo-remove { min-height: 31px; display: inline-flex; align-items: center; gap: 5px; padding: 0 9px; border: 1px solid #d4dfd7; background: #fff; color: #587061; font-size: 9px; cursor: pointer; }
.observation-photo-remove { color: #9a6651; }
.gallery-publish-option { display: grid; grid-template-columns: 17px minmax(0, 1fr); align-items: center; gap: 2px 5px; padding: 9px; border: 1px solid #d9e4dc; background: #f5f9f6; }
.gallery-publish-option input { width: 14px; min-height: 14px; margin: 0; }
.gallery-publish-option span { color: #466351; font-size: 9px; }
.gallery-publish-option small { grid-column: 2; color: #87958c; font-size: 8px; line-height: 1.5; }
.observation-form-actions { display: flex; justify-content: end; gap: 7px; }
.observation-form-actions .button { min-height: 33px; font-size: 9px; }
.drawer-action-message, .drawer-action-error { margin: 9px 0 0; font-size: 9px; }
.drawer-action-message { color: #3d7354; }
.drawer-action-error { color: #a44d3e; }
.drawer-comments { margin-top: 20px; padding-top: 17px; border-top: 1px solid #dce5de; }
.drawer-comment-form { display: flex; align-items: end; gap: 7px; margin-top: 11px; }
.drawer-comment-form textarea { flex: 1; min-height: 62px; background: #fff; font-size: 10px; }
.drawer-comment-form .button { min-height: 34px; padding-inline: 9px; font-size: 9px; white-space: nowrap; }
.drawer-comments-empty { margin: 13px 0 0; color: #8a978f; font-size: 9px; }
.drawer-comment { display: flex; gap: 8px; padding: 12px 0; border-bottom: 1px solid #e4ebe6; }
.drawer-comment > span { width: 27px; height: 27px; display: grid; flex: 0 0 auto; place-items: center; border-radius: 50%; background: #e4efe7; color: #426b55; font-size: 9px; }
.drawer-comment > div { min-width: 0; }
.drawer-comment strong { color: #435a4d; font-size: 9px; }
.drawer-comment p { margin: 4px 0; color: #617268; font-size: 10px; line-height: 1.65; white-space: pre-wrap; }
.drawer-comment time { color: #98a39c; font-size: 8px; }
.drawer-note { display: flex; gap: 10px; margin-top: 20px; padding: 14px; background: #e9f2eb; color: #456b54; }
.drawer-note svg { flex: 0 0 auto; }
.drawer-note strong { font-size: 11px; }
.drawer-note p { margin: 5px 0 0; font-size: 10px; line-height: 1.7; }
.drawer-health-note { display: flex; gap: 6px; margin-top: 18px; color: #92a097; font-size: 9px; line-height: 1.6; }
@media (max-width: 560px) {
  .bird-drawer { width: 100%; }
  .bird-drawer-image { height: 235px; }
  .bird-drawer-body { padding: 22px 18px 35px; }
  .drawer-title-row h2 { font-size: 27px; }
  .drawer-facts { grid-template-columns: 1fr; }
}
</style>
