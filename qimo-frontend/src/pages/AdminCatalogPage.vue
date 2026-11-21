<script setup>
import { onMounted, ref } from 'vue'
import { AlertCircle, Bird, CheckCircle2, ImagePlus, LoaderCircle, Search } from 'lucide-vue-next'
import { api } from '../api.js'

const items = ref([])
const q = ref('')
const missingImage = ref(false)
const loading = ref(true)
const uploading = ref(null)
const modelAvailable = ref(false)
const error = ref('')
const notice = ref('')

onMounted(load)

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
  } catch (loadError) {
    error.value = loadError.message || '物种数据加载失败。'
  } finally {
    loading.value = false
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
    <div class="admin-catalog-toolbar">
      <label><Search :size="16" /><input v-model="q" type="search" placeholder="搜索中文名、学名、目或科" @keyup.enter="load" /></label>
      <label class="missing-toggle"><input v-model="missingImage" type="checkbox" @change="load" /> 只看缺失主图</label>
      <button class="button button-primary" type="button" @click="load">刷新数据</button>
    </div>
    <div class="catalog-status-row">
      <span :class="{ ok: modelAvailable }"><CheckCircle2 v-if="modelAvailable" :size="14" /><AlertCircle v-else :size="14" />{{ modelAvailable ? 'AI 模型类别映射可用' : 'AI sidecar 当前离线，映射状态暂不可用' }}</span>
      <strong>{{ items.length }} 个物种</strong>
    </div>
    <p v-if="notice" class="inline-notice">{{ notice }}</p>
    <p v-if="error" class="form-message is-error">{{ error }}</p>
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
  </section>
</template>

<style scoped>
.catalog-admin-banner { min-height: 220px; }
.admin-catalog-page { padding-block: 26px 75px; }
.admin-catalog-toolbar { display: flex; align-items: center; gap: 10px; padding: 13px; border: 1px solid var(--line); background: #fff; }
.admin-catalog-toolbar > label:first-child { min-height: 40px; display: flex; align-items: center; flex: 1; gap: 8px; padding: 0 11px; border: 1px solid #d4dfd7; color: #7b8c82; }
.admin-catalog-toolbar input { min-height: 36px; padding: 0; border: 0; }
.missing-toggle { display: flex; align-items: center; gap: 6px; color: #62756a; font-size: 10px; white-space: nowrap; }
.catalog-status-row { display: flex; align-items: center; justify-content: space-between; gap: 12px; padding: 11px 2px; color: #7c8c83; font-size: 9px; }
.catalog-status-row span { display: inline-flex; align-items: center; gap: 5px; }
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
@media (max-width: 760px) {
  .admin-catalog-toolbar { align-items: stretch; flex-direction: column; }
  .catalog-admin-row { grid-template-columns: 55px minmax(0, 1fr) auto; }
  .catalog-thumb { width: 55px; height: 55px; }
  .catalog-audit-state { grid-column: 2 / -1; justify-content: start; }
  .catalog-upload { grid-column: 3; grid-row: 1; }
}
</style>
