<script setup>
import { onMounted, ref } from 'vue'
import {
  AlertCircle,
  Bird,
  BookPlus,
  Bot,
  CheckCircle2,
  EyeOff,
  ImagePlus,
  LoaderCircle,
  MessageCircle,
  Pencil,
  RefreshCw,
  RotateCcw,
  Search,
  Server,
  Trash2
} from 'lucide-vue-next'
import { api } from '../api.js'
import BirdPhotoLightbox from '../components/BirdPhotoLightbox.vue'

const items = ref([])
const q = ref('')
const missingImage = ref(false)
const loading = ref(true)
const uploading = ref(null)
const modelAvailable = ref(false)
const syncingCatalog = ref(false)
const aiCatalog = ref({ total: 0, matched: 0, unmatched: 0, families: 0, orders: 0 })
const error = ref('')
const notice = ref('')
const activeTab = ref('species')
const aiHealth = ref(null)
const healthLoading = ref(false)
const healthError = ref('')
const aiClasses = ref([])
const aiClassesLoading = ref(false)
const aiClassesError = ref('')
const aiStatus = ref('PENDING')
const aiQuery = ref('')
const aiPage = ref(1)
const aiSize = 10
const aiTotal = ref(0)
const aiTotalPages = ref(0)
const aiActionBusy = ref(null)
const photos = ref([])
const photoStats = ref({ total: 0, pending: 0, approved: 0, observations: 0 })
const photoStatus = ref('PENDING')
const photoQuery = ref('')
const photoPage = ref(1)
const photoTotal = ref(0)
const photoTotalPages = ref(0)
const photoLoading = ref(false)
const photoError = ref('')
const photoActionBusy = ref(null)
const photoLightboxPhotos = ref([])
const photoLightboxIndex = ref(0)
const photoEditTarget = ref(null)
const photoEditForm = ref({ caption: '', photographer: '' })
const photoEditSaving = ref(false)

onMounted(() => {
  load()
  loadHealth()
  loadAiClasses()
  loadPhotos()
})

async function load() {
  loading.value = true
  error.value = ''
  notice.value = ''
  const params = new URLSearchParams()
  if (q.value.trim()) params.set('q', q.value.trim())
  if (missingImage.value) params.set('missingImage', 'true')
  try {
    const result = await api.get(`/api/admin/catalog/species?${params}`)
    items.value = result.items || []
    modelAvailable.value = Boolean(result.modelAvailable)
    aiCatalog.value = result.aiCatalog || aiCatalog.value
  } catch (loadError) {
    error.value = loadError.message || '物种数据加载失败。'
  } finally {
    loading.value = false
  }
}

async function syncAiCatalog() {
  syncingCatalog.value = true
  error.value = ''
  notice.value = ''
  try {
    const result = await api.post('/api/ai/catalog/sync', {})
    aiCatalog.value = result.stats || aiCatalog.value
    await Promise.all([load(), loadHealth(), loadAiClasses()])
    notice.value = 'AI 类别目录已同步。'
  } catch (syncError) {
    error.value = syncError.message || 'AI 类别目录同步失败。'
  } finally {
    syncingCatalog.value = false
  }
}

async function uploadImage(item, event) {
  const file = event.target?.files?.[0]
  if (!file) return
  uploading.value = item.id
  error.value = ''
  notice.value = ''
  try {
    const form = new FormData()
    form.append('file', file, file.name)
    await api.upload(`/api/admin/catalog/species/${item.id}/image`, form)
    notice.value = `已更新“${item.commonName}”主图。`
    await load()
  } catch (uploadError) {
    error.value = uploadError.message || '图片上传失败。'
  } finally {
    uploading.value = null
    event.target.value = ''
  }
}

async function loadHealth() {
  healthLoading.value = true
  healthError.value = ''
  try {
    aiHealth.value = await api.get('/api/ai/status')
  } catch (requestError) {
    healthError.value = requestError.message || 'AI 服务状态读取失败。'
  } finally {
    healthLoading.value = false
  }
}

async function loadAiClasses() {
  aiClassesLoading.value = true
  aiClassesError.value = ''
  const params = new URLSearchParams({
    status: aiStatus.value,
    page: String(aiPage.value),
    size: String(aiSize)
  })
  if (aiQuery.value.trim()) params.set('q', aiQuery.value.trim())
  try {
    const result = await api.get(`/api/admin/catalog/ai-classes?${params}`)
    const page = result.page || {}
    aiClasses.value = page.items || []
    aiTotal.value = page.total || 0
    aiTotalPages.value = page.totalPages || 0
  } catch (requestError) {
    aiClassesError.value = requestError.message || 'AI 类别加载失败。'
  } finally {
    aiClassesLoading.value = false
  }
}

function chooseAiStatus(status) {
  aiStatus.value = status
  aiPage.value = 1
  loadAiClasses()
}

async function reviewAiClass(item, action) {
  if (aiActionBusy.value) return
  if (action === 'import'
      && !window.confirm(`将“${item.commonName}”收录到鸟类图鉴？`)) return
  aiActionBusy.value = `${item.id}:${action}`
  error.value = ''
  notice.value = ''
  try {
    const result = await api.post(
      `/api/admin/catalog/ai-classes/${item.id}/${action}`,
      {})
    await Promise.all([load(), loadHealth(), loadAiClasses()])
    notice.value = result.message || '审核状态已更新。'
  } catch (requestError) {
    error.value = requestError.message || '审核操作失败。'
  } finally {
    aiActionBusy.value = null
  }
}

function changeAiPage(nextPage) {
  if (nextPage < 1 || (aiTotalPages.value && nextPage > aiTotalPages.value)) return
  aiPage.value = nextPage
  loadAiClasses()
}

function statusLabel(status) {
  return {
    PENDING: '待审核',
    IGNORED: '已忽略',
    MATCHED: '已映射',
    IMPORTED: '本次收录',
    APPROVED: '已通过',
    REJECTED: '已驳回'
  }[status] || status
}

async function loadPhotos() {
  photoLoading.value = true
  photoError.value = ''
  const params = new URLSearchParams({
    status: photoStatus.value,
    page: String(photoPage.value),
    size: '12'
  })
  if (photoQuery.value.trim()) params.set('q', photoQuery.value.trim())
  try {
    const result = await api.get(`/api/admin/catalog/photos?${params}`)
    const page = result.page || {}
    photos.value = page.items || []
    photoTotal.value = Number(page.total) || 0
    photoTotalPages.value = Math.ceil(photoTotal.value / Math.max(1, Number(page.size) || 12))
    photoStats.value = result.stats || photoStats.value
  } catch (requestError) {
    photoError.value = requestError.message || '图集审核数据加载失败。'
  } finally {
    photoLoading.value = false
  }
}

function choosePhotoStatus() {
  photoPage.value = 1
  loadPhotos()
}

async function reviewPhoto(item, action) {
  if (photoActionBusy.value) return
  if (action === 'delete'
      && !window.confirm(`永久删除“${item.speciesName}”的这张图集照片？`)) return
  photoActionBusy.value = `${item.id}:${action}`
  error.value = ''
  notice.value = ''
  try {
    let result
    if (action === 'delete') {
      result = await api.delete(`/api/admin/catalog/photos/${item.id}`)
    } else {
      result = await api.post(`/api/admin/catalog/photos/${item.id}/${action}`, {})
    }
    await Promise.all([loadPhotos(), load()])
    notice.value = result.message || '图集审核状态已更新。'
  } catch (requestError) {
    error.value = requestError.message || '图集审核操作失败。'
  } finally {
    photoActionBusy.value = null
  }
}

function changePhotoPage(nextPage) {
  if (nextPage < 1 || (photoTotalPages.value && nextPage > photoTotalPages.value)) return
  photoPage.value = nextPage
  loadPhotos()
}

function openPhotoEdit(item) {
  photoEditTarget.value = item
  photoEditForm.value = {
    caption: item.caption || '',
    photographer: item.photographer || ''
  }
}

function closePhotoEdit() {
  photoEditTarget.value = null
}

async function savePhotoEdit() {
  if (!photoEditTarget.value || photoEditSaving.value) return
  photoEditSaving.value = true
  error.value = ''
  notice.value = ''
  try {
    const result = await api.put(`/api/admin/catalog/photos/${photoEditTarget.value.id}`, {
      caption: photoEditForm.value.caption.trim(),
      photographer: photoEditForm.value.photographer.trim()
    })
    await loadPhotos()
    notice.value = result.message || '照片信息已更新'
    photoEditTarget.value = null
  } catch (requestError) {
    error.value = requestError.message || '照片信息更新失败'
  } finally {
    photoEditSaving.value = false
  }
}

function openPhotoPreview(item) {
  photoLightboxPhotos.value = [item]
  photoLightboxIndex.value = 0
}
</script>

<template>
  <section class="page-banner catalog-admin-banner">
    <div class="page-width banner-content">
      <p class="eyebrow">CATALOG DATA AUDIT</p>
      <h1>物种媒体与模型映射</h1>
      <p>检查缺失主图、代表物种和 AI 模型类别映射，维护可展示的图鉴数据。</p>
    </div>
  </section>

  <section class="page-width admin-catalog-page">
    <section class="ai-health-card">
      <header>
        <div>
          <p class="eyebrow">AI SERVICE HEALTH</p>
          <h2>模型服务状态</h2>
        </div>
        <button class="button button-outline health-refresh" type="button" :disabled="healthLoading" @click="loadHealth">
          <RefreshCw :class="{ spin: healthLoading }" :size="14" />重新检查
        </button>
      </header>
      <div v-if="aiHealth" class="ai-health-grid">
        <article :class="{ online: aiHealth.image?.ready }">
          <Server :size="18" />
          <div><strong>图片识别</strong><span>{{ aiHealth.image?.ready ? '在线' : '离线' }}</span></div>
          <small>{{ aiHealth.image?.sidecarStatus || aiHealth.image?.message || '状态未知' }}</small>
        </article>
        <article :class="{ online: aiHealth.chat?.ready }">
          <MessageCircle :size="18" />
          <div><strong>鸟类对话</strong><span>{{ aiHealth.chat?.ready ? '在线' : '离线' }}</span></div>
          <small>{{ aiHealth.chat?.device?.toUpperCase() || 'CPU' }} · {{ aiHealth.chat?.busy ? '推理中' : '空闲' }}</small>
        </article>
        <article :class="{ online: aiHealth.catalog?.total }">
          <Bot :size="18" />
          <div><strong>类别目录</strong><span>{{ aiHealth.catalog?.total || 0 }} 类</span></div>
          <small>已映射 {{ aiHealth.catalog?.matched || 0 }} · 待审核 {{ aiHealth.catalog?.pending || 0 }}</small>
        </article>
      </div>
      <div v-else-if="!healthLoading" class="health-empty">暂时无法读取 AI 服务状态。</div>
      <p v-if="healthError" class="health-error">{{ healthError }}</p>
      <small v-if="aiHealth?.checkedAt" class="health-time">检查时间：{{ aiHealth.checkedAt }}</small>
    </section>

    <div class="admin-catalog-tabs">
      <button type="button" :class="{ active: activeTab === 'species' }" @click="activeTab = 'species'">图鉴物种</button>
      <button type="button" :class="{ active: activeTab === 'ai-classes' }" @click="activeTab = 'ai-classes'">
        AI 未收录审核
        <span v-if="aiCatalog.pending">{{ aiCatalog.pending }}</span>
      </button>
      <button type="button" :class="{ active: activeTab === 'photos' }" @click="activeTab = 'photos'">
        图集审核
        <span v-if="photoStats.pending">{{ photoStats.pending }}</span>
      </button>
    </div>

    <template v-if="activeTab === 'species'">
    <div class="admin-catalog-toolbar">
      <label><Search :size="16" /><input v-model="q" type="search" placeholder="搜索中文名、学名、目或科" @keyup.enter="load" /></label>
      <label class="missing-toggle"><input v-model="missingImage" type="checkbox" @change="load" /> 只看缺失主图</label>
      <button class="button button-primary" type="button" @click="load">刷新数据</button>
    </div>
    <div class="catalog-status-row">
      <span :class="{ ok: modelAvailable }"><CheckCircle2 v-if="modelAvailable" :size="14" /><AlertCircle v-else :size="14" />{{ modelAvailable ? 'AI 模型类别映射可用' : 'AI sidecar 当前离线，映射状态暂不可用' }}</span>
      <span v-if="aiCatalog.total" class="catalog-counts">AI {{ aiCatalog.total }} 类 · 已映射 {{ aiCatalog.matched }} · 未收录 {{ aiCatalog.unmatched }} · {{ aiCatalog.families }} 科</span>
      <strong>{{ items.length }} 个物种</strong>
      <button class="button button-outline catalog-sync-button" type="button" :disabled="syncingCatalog || !modelAvailable" @click="syncAiCatalog">
        <LoaderCircle v-if="syncingCatalog" class="spin" :size="14" />同步 AI 类别
      </button>
    </div>
    <div v-if="loading" class="loading-state"><LoaderCircle class="spin" :size="20" /> 正在读取物种数据…</div>
    <div v-else class="catalog-table">
      <article v-for="item in items" :key="item.id" class="catalog-admin-row">
        <div class="catalog-thumb" :style="item.imageUrl ? { backgroundImage: `url('${item.imageUrl}')` } : {}">
          <Bird v-if="!item.imageUrl" :size="24" />
        </div>
        <div class="catalog-species-copy">
          <p>{{ item.orderName }} · {{ item.familyName }}</p>
          <h2>{{ item.commonName }}</h2>
          <em>{{ item.scientificName }}</em>
        </div>
        <div class="catalog-audit-state">
          <span :class="{ ok: item.aiMapped }">{{ item.aiMapped ? 'AI 已映射' : 'AI 未映射' }}</span>
          <span :class="{ ok: item.imageUrl }">{{ item.imageUrl ? '已有主图' : '缺失主图' }}</span>
          <span v-if="item.representative" class="representative">代表物种</span>
        </div>
        <label class="catalog-upload">
          <input type="file" accept="image/jpeg,image/png" @change="uploadImage(item, $event)" />
          <LoaderCircle v-if="uploading === item.id" class="spin" :size="14" /><ImagePlus v-else :size="14" />
          {{ item.imageUrl ? '替换主图' : '上传主图' }}
        </label>
      </article>
    </div>
    </template>

    <template v-else-if="activeTab === 'ai-classes'">
      <div class="admin-catalog-toolbar ai-review-toolbar">
        <label><Search :size="16" /><input v-model="aiQuery" type="search" placeholder="搜索 AI 名称、学名、目或科" @keyup.enter="aiPage = 1; loadAiClasses()" /></label>
        <select v-model="aiStatus" @change="chooseAiStatus(aiStatus)">
          <option value="PENDING">待审核</option>
          <option value="IGNORED">已忽略</option>
          <option value="MATCHED">已映射</option>
          <option value="IMPORTED">本次收录</option>
          <option value="ALL">全部类别</option>
        </select>
        <button class="button button-primary" type="button" @click="aiPage = 1; loadAiClasses()">刷新列表</button>
      </div>
      <div class="catalog-status-row">
        <span class="catalog-counts">AI 共 {{ aiCatalog.total || aiTotal }} 类 · 待审核 {{ aiCatalog.pending || 0 }} · 已忽略 {{ aiCatalog.ignored || 0 }}</span>
        <strong>当前筛选 {{ aiTotal }} 条</strong>
      </div>
      <div v-if="aiClassesLoading" class="loading-state"><LoaderCircle class="spin" :size="20" /> 正在读取 AI 类别…</div>
      <p v-else-if="aiClassesError" class="form-message is-error">{{ aiClassesError }}</p>
      <div v-else-if="!aiClasses.length" class="ai-review-empty">
        <CheckCircle2 :size="24" />
        <strong>当前筛选下没有待处理类别</strong>
        <span>可以切换状态查看已忽略、已映射或本次收录的数据。</span>
      </div>
      <div v-else class="ai-review-list">
        <article v-for="item in aiClasses" :key="item.id" class="ai-review-row">
          <div class="ai-review-copy">
            <p>{{ item.orderName || '分类待确认' }} · {{ item.familyName || '科待确认' }}</p>
            <h2>{{ item.commonName || item.scientificName }}</h2>
            <em>{{ item.scientificName }}</em>
          </div>
          <span class="ai-review-status" :class="`status-${item.reviewStatus.toLowerCase()}`">{{ statusLabel(item.reviewStatus) }}</span>
          <div class="ai-review-actions">
            <button
              v-if="item.reviewStatus === 'PENDING'"
              class="button button-small button-primary"
              type="button"
              :disabled="Boolean(aiActionBusy)"
              @click="reviewAiClass(item, 'import')"
            >
              <LoaderCircle v-if="aiActionBusy === `${item.id}:import`" class="spin" :size="13" /><BookPlus v-else :size="13" />收录进图鉴
            </button>
            <button
              v-if="item.reviewStatus === 'PENDING'"
              class="button button-small button-outline"
              type="button"
              :disabled="Boolean(aiActionBusy)"
              @click="reviewAiClass(item, 'ignore')"
            >
              <LoaderCircle v-if="aiActionBusy === `${item.id}:ignore`" class="spin" :size="13" /><EyeOff v-else :size="13" />忽略
            </button>
            <button
              v-if="item.reviewStatus === 'IGNORED'"
              class="button button-small button-outline"
              type="button"
              :disabled="Boolean(aiActionBusy)"
              @click="reviewAiClass(item, 'restore')"
            >
              <LoaderCircle v-if="aiActionBusy === `${item.id}:restore`" class="spin" :size="13" /><RotateCcw v-else :size="13" />恢复待审核
            </button>
            <span v-if="item.matched" class="ai-review-mapped">图鉴已存在</span>
          </div>
        </article>
      </div>
      <div v-if="aiTotalPages > 1" class="ai-review-pagination">
        <button type="button" :disabled="aiPage <= 1" @click="changeAiPage(aiPage - 1)">上一页</button>
        <span>第 {{ aiPage }} / {{ aiTotalPages }} 页</span>
        <button type="button" :disabled="aiPage >= aiTotalPages" @click="changeAiPage(aiPage + 1)">下一页</button>
      </div>
    </template>

    <template v-else>
      <div class="admin-catalog-toolbar ai-review-toolbar">
        <label><Search :size="16" /><input v-model="photoQuery" type="search" placeholder="搜索物种、照片说明或投稿人" @keyup.enter="photoPage = 1; loadPhotos()" /></label>
        <select v-model="photoStatus" @change="choosePhotoStatus">
          <option value="PENDING">待审核</option>
          <option value="APPROVED">已通过</option>
          <option value="REJECTED">已驳回</option>
          <option value="ALL">全部照片</option>
        </select>
        <button class="button button-primary" type="button" @click="photoPage = 1; loadPhotos()">刷新列表</button>
      </div>
      <div class="catalog-status-row">
        <span class="catalog-counts">共 {{ photoStats.total }} 张 · 待审核 {{ photoStats.pending }} · 已通过 {{ photoStats.approved }} · 观察投稿 {{ photoStats.observations }}</span>
        <strong>当前筛选 {{ photoTotal }} 条</strong>
      </div>
      <div v-if="photoLoading" class="loading-state"><LoaderCircle class="spin" :size="20" /> 正在读取图集投稿…</div>
      <p v-else-if="photoError" class="form-message is-error">{{ photoError }}</p>
      <div v-else-if="!photos.length" class="ai-review-empty">
        <CheckCircle2 :size="24" />
        <strong>当前筛选下没有照片</strong>
        <span>用户投稿和观察照片会在这里等待审核。</span>
      </div>
      <div v-else class="photo-review-list">
        <article v-for="item in photos" :key="item.id" class="photo-review-row">
          <button class="photo-review-thumb" type="button" @click="openPhotoPreview(item)">
            <img :src="item.thumbnailUrl || item.imageUrl" :alt="item.caption || item.speciesName" loading="lazy" />
          </button>
          <div class="photo-review-copy">
            <p>{{ item.speciesName }} · {{ item.sourceType === 'OBSERVATION' ? '观察投稿' : item.sourceType === 'OFFICIAL' ? '官方照片' : '用户投稿' }}</p>
            <h2>{{ item.caption || `${item.speciesName}照片` }}</h2>
            <small>{{ item.photographer || '未署名' }}<template v-if="item.observedAt"> · {{ item.observedAt }}</template></small>
          </div>
          <span class="ai-review-status" :class="`status-${item.reviewStatus.toLowerCase()}`">{{ statusLabel(item.reviewStatus) }}</span>
          <div class="ai-review-actions">
            <button v-if="item.reviewStatus === 'PENDING'" class="button button-small button-primary" type="button" :disabled="Boolean(photoActionBusy)" @click="reviewPhoto(item, 'approve')">通过</button>
            <button v-if="item.reviewStatus === 'PENDING'" class="button button-small button-outline" type="button" :disabled="Boolean(photoActionBusy)" @click="reviewPhoto(item, 'reject')">驳回</button>
            <button v-if="item.reviewStatus === 'APPROVED' && !item.cover" class="button button-small button-outline" type="button" :disabled="Boolean(photoActionBusy)" @click="reviewPhoto(item, 'cover')">设为封面</button>
            <button v-if="item.reviewStatus === 'APPROVED' && item.cover" class="photo-cover-label">当前封面</button>
            <button class="button button-small button-outline" type="button" :disabled="Boolean(photoActionBusy)" @click="openPhotoEdit(item)">编辑</button>
            <button class="photo-delete-button" type="button" :disabled="Boolean(photoActionBusy)" aria-label="删除照片" @click="reviewPhoto(item, 'delete')"><Trash2 :size="14" /></button>
          </div>
        </article>
      </div>
      <div v-if="photoTotalPages > 1" class="ai-review-pagination">
        <button type="button" :disabled="photoPage <= 1" @click="changePhotoPage(photoPage - 1)">上一页</button>
        <span>第 {{ photoPage }} / {{ photoTotalPages }} 页</span>
        <button type="button" :disabled="photoPage >= photoTotalPages" @click="changePhotoPage(photoPage + 1)">下一页</button>
      </div>
    </template>

    <p v-if="notice" class="inline-notice">{{ notice }}</p>
    <p v-if="error" class="form-message is-error">{{ error }}</p>
  </section>
  <div v-if="photoEditTarget" class="photo-edit-mask" @click.self="closePhotoEdit">
    <form class="photo-edit" @submit.prevent="savePhotoEdit">
      <header>
        <h2>编辑照片信息</h2>
        <button type="button" class="photo-edit-close" aria-label="关闭" @click="closePhotoEdit">×</button>
      </header>
      <p class="photo-edit-hint">{{ photoEditTarget.speciesName }} · {{ statusLabel(photoEditTarget.reviewStatus) }}</p>
      <label>
        <span>照片说明</span>
        <input v-model="photoEditForm.caption" type="text" maxlength="300" placeholder="拍到了什么，一句话就好" />
      </label>
      <label>
        <span>摄影者</span>
        <input v-model="photoEditForm.photographer" type="text" maxlength="80" placeholder="留空则显示账号昵称" />
      </label>
      <p class="photo-edit-tip">换图请删除后重新上传；此修改只影响说明与署名。</p>
      <footer>
        <button type="button" class="button button-small" @click="closePhotoEdit">取消</button>
        <button type="submit" class="button button-small button-primary" :disabled="photoEditSaving">
          {{ photoEditSaving ? '保存中…' : '保存' }}
        </button>
      </footer>
    </form>
  </div>
  <BirdPhotoLightbox
    v-if="photoLightboxPhotos.length"
    :photos="photoLightboxPhotos"
    :start-index="photoLightboxIndex"
    @close="photoLightboxPhotos = []"
  />
</template>

<style scoped>
.catalog-admin-banner { min-height: 220px; }
.admin-catalog-page { padding-block: 26px 75px; }
.ai-health-card { margin-bottom: 18px; padding: 16px; border: 1px solid var(--line); background: #fff; }
.ai-health-card > header { display: flex; align-items: center; justify-content: space-between; gap: 12px; }
.ai-health-card h2 { margin: 2px 0 0; color: var(--ink); font-size: 17px; }
.health-refresh { min-height: 34px; padding-inline: 10px; font-size: 9px; }
.ai-health-grid { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 9px; margin-top: 13px; }
.ai-health-grid article { min-height: 77px; display: grid; grid-template-columns: 26px minmax(0, 1fr); gap: 7px 9px; align-content: center; padding: 11px 12px; border: 1px solid #e2e9e4; background: #f7f9f7; color: #9a6a53; }
.ai-health-grid article.online { border-color: #cbded2; background: #f1f7f3; color: #46715a; }
.ai-health-grid article > div { display: flex; align-items: baseline; justify-content: space-between; gap: 8px; }
.ai-health-grid strong { color: #31483b; font-size: 10px; }
.ai-health-grid span { font-size: 9px; font-weight: 700; }
.ai-health-grid small { grid-column: 2; color: #829188; font-size: 8px; }
.health-empty, .health-error { margin: 12px 0 0; padding: 10px; background: #f7f1ed; color: #996b55; font-size: 9px; }
.health-error { color: #a64d3c; }
.health-time { display: block; margin-top: 9px; color: #9aa69f; font-size: 7px; }
.admin-catalog-tabs { display: flex; gap: 1px; margin-bottom: 12px; background: #dbe4de; }
.admin-catalog-tabs button { min-height: 42px; display: inline-flex; align-items: center; gap: 7px; padding: 0 18px; border: 0; background: #edf2ee; color: #64776b; font-size: 10px; font-weight: 700; cursor: pointer; }
.admin-catalog-tabs button.active { background: #173d2a; color: #fff; }
.admin-catalog-tabs button span { min-width: 20px; padding: 2px 5px; border-radius: 12px; background: #d9e6de; color: #395846; font-size: 8px; }
.admin-catalog-toolbar { display: flex; align-items: center; gap: 10px; padding: 13px; border: 1px solid var(--line); background: #fff; }
.admin-catalog-toolbar > label:first-child { min-height: 40px; display: flex; align-items: center; flex: 1; gap: 8px; padding: 0 11px; border: 1px solid #d4dfd7; color: #7b8c82; }
.admin-catalog-toolbar input { min-height: 36px; padding: 0; border: 0; }
.missing-toggle { display: flex; align-items: center; gap: 6px; color: #62756a; font-size: 10px; white-space: nowrap; }
.catalog-status-row { display: flex; align-items: center; justify-content: space-between; gap: 12px; padding: 11px 2px; color: #7c8c83; font-size: 9px; }
.catalog-status-row span { display: inline-flex; align-items: center; gap: 5px; }
.catalog-status-row .catalog-counts { margin-left: auto; color: #5c7565; }
.catalog-sync-button { min-height: 32px; padding-inline: 9px; font-size: 8px; }
.catalog-status-row span.ok { color: #3b7253; }
.catalog-table { border: 1px solid var(--line); background: #fff; }
.catalog-admin-row { min-height: 93px; display: grid; grid-template-columns: 64px minmax(0, 1fr) auto auto; gap: 13px; align-items: center; padding: 12px 14px; border-bottom: 1px solid #e9eee9; }
.catalog-admin-row:last-child { border-bottom: 0; }
.catalog-thumb { width: 64px; height: 64px; display: grid; place-items: center; border: 1px solid #d8e2db; background-color: #eaf1ec; background-position: center; background-size: cover; color: #6b8b78; }
.catalog-species-copy { min-width: 0; }
.catalog-species-copy p { margin: 0 0 3px; color: #849188; font-size: 8px; }
.catalog-species-copy h2 { margin: 0; color: #263a30; font-size: 15px; }
.catalog-species-copy em { display: block; margin-top: 3px; color: #75867c; font-family: Georgia, serif; font-size: 9px; }
.catalog-audit-state { display: flex; flex-wrap: wrap; justify-content: end; gap: 5px; }
.catalog-audit-state span { padding: 4px 6px; background: #f3e9e5; color: #9b604b; font-size: 8px; }
.catalog-audit-state span.ok { background: #e8f2eb; color: #436d55; }
.catalog-audit-state span.representative { background: #f5edd6; color: #8a6c28; }
.catalog-upload { min-height: 34px; display: inline-flex; align-items: center; gap: 5px; padding: 0 10px; border: 1px solid #cbd9cf; color: var(--forest); font-size: 9px; cursor: pointer; }
.catalog-upload input { position: absolute; width: 1px; height: 1px; opacity: 0; pointer-events: none; }
.ai-review-toolbar select { min-height: 40px; padding: 0 10px; border: 1px solid #d4dfd7; background: #fbfcfb; color: #53695c; font-size: 10px; }
.ai-review-list { border: 1px solid var(--line); background: #fff; }
.ai-review-row { min-height: 88px; display: grid; grid-template-columns: minmax(0, 1fr) auto auto; gap: 13px; align-items: center; padding: 12px 14px; border-bottom: 1px solid #e9eee9; }
.ai-review-row:last-child { border-bottom: 0; }
.ai-review-copy p { margin: 0 0 3px; color: #849188; font-size: 8px; }
.ai-review-copy h2 { margin: 0; color: #263a30; font-size: 15px; }
.ai-review-copy em { display: block; margin-top: 3px; color: #75867c; font-family: Georgia, serif; font-size: 9px; }
.ai-review-status { padding: 4px 7px; background: #f5edd6; color: #886a2d; font-size: 8px; white-space: nowrap; }
.ai-review-status.status-ignored { background: #f1efed; color: #7c7771; }
.ai-review-status.status-matched, .ai-review-status.status-imported, .ai-review-status.status-approved { background: #e8f2eb; color: #436d55; }
.ai-review-status.status-rejected { background: #f3e9e5; color: #9b604b; }
.ai-review-actions { display: flex; align-items: center; justify-content: end; gap: 6px; }
.ai-review-mapped { color: #668173; font-size: 8px; }
.ai-review-empty { display: grid; justify-items: center; gap: 6px; padding: 46px 20px; border: 1px solid var(--line); background: #fff; color: #819187; text-align: center; }
.ai-review-empty strong { color: #4c6255; font-size: 12px; }
.ai-review-empty span { font-size: 9px; }
.ai-review-pagination { display: flex; align-items: center; justify-content: center; gap: 14px; padding-top: 15px; color: #6d8174; font-size: 9px; }
.ai-review-pagination button { min-height: 32px; padding: 0 12px; border: 1px solid #cbd9cf; background: #fff; color: #456151; font-size: 9px; cursor: pointer; }
.ai-review-pagination button:disabled { opacity: .42; cursor: default; }
.photo-review-list { border: 1px solid var(--line); background: #fff; }
.photo-review-row { min-height: 105px; display: grid; grid-template-columns: 88px minmax(0, 1fr) auto auto; gap: 13px; align-items: center; padding: 11px 13px; border-bottom: 1px solid #e9eee9; }
.photo-review-row:last-child { border-bottom: 0; }
.photo-review-thumb { width: 88px; height: 76px; overflow: hidden; padding: 0; border: 0; background: #e9f0eb; cursor: zoom-in; }
.photo-review-thumb img { width: 100%; height: 100%; object-fit: cover; }
.photo-review-copy p { margin: 0 0 3px; color: #849188; font-size: 8px; }
.photo-review-copy h2 { margin: 0; color: #263a30; font-size: 14px; }
.photo-review-copy small { display: block; margin-top: 4px; color: #75867c; font-size: 8px; }
.photo-cover-label { padding: 4px 7px; background: #e8f2eb; color: #436d55; font-size: 8px; }
.photo-delete-button { width: 30px; height: 30px; display: grid; place-items: center; border: 1px solid #e2c9c1; background: #fff; color: #a35443; cursor: pointer; }
@media (max-width: 760px) {
  .ai-health-grid { grid-template-columns: 1fr; }
  .admin-catalog-toolbar { align-items: stretch; flex-direction: column; }
  .catalog-status-row { align-items: stretch; flex-direction: column; }
  .catalog-status-row .catalog-counts { margin-left: 0; }
  .catalog-admin-row { grid-template-columns: 55px minmax(0, 1fr) auto; }
  .catalog-thumb { width: 55px; height: 55px; }
  .catalog-audit-state { grid-column: 2 / -1; justify-content: start; }
  .catalog-upload { grid-column: 3; grid-row: 1; }
  .ai-review-row { grid-template-columns: minmax(0, 1fr) auto; }
  .ai-review-actions { grid-column: 1 / -1; justify-content: start; }
  .photo-review-row { grid-template-columns: 76px minmax(0, 1fr) auto; }
  .photo-review-thumb { width: 76px; height: 66px; }
  .photo-review-row .ai-review-actions { grid-column: 1 / -1; }
}

.photo-edit-mask { position: fixed; inset: 0; z-index: 60; display: grid; place-items: center; padding: 20px; background: rgba(9, 24, 16, .42); }
.photo-edit { width: min(430px, 100%); padding: 20px; border-radius: 14px; background: #fff; box-shadow: 0 24px 60px rgba(12, 32, 22, .24); }
.photo-edit header { display: flex; align-items: center; justify-content: space-between; gap: 12px; }
.photo-edit h2 { margin: 0; color: #263a30; font-size: 16px; }
.photo-edit-close { width: 26px; height: 26px; border: 0; border-radius: 50%; background: #f1f4f1; color: #5d6f65; font-size: 16px; line-height: 1; cursor: pointer; }
.photo-edit-hint { margin: 6px 0 14px; color: #849188; font-size: 11px; }
.photo-edit label { display: block; margin-bottom: 12px; }
.photo-edit label span { display: block; margin-bottom: 5px; color: #4a5a51; font-size: 11px; font-weight: 600; }
.photo-edit input { width: 100%; height: 34px; padding: 0 10px; border: 1px solid #d9e2db; border-radius: 8px; font-size: 12px; }
.photo-edit input:focus { outline: 2px solid rgba(30, 106, 74, .25); border-color: #1e6a4a; }
.photo-edit-tip { margin: 2px 0 14px; color: #9aa69f; font-size: 10px; }
.photo-edit footer { display: flex; justify-content: flex-end; gap: 8px; }
</style>
