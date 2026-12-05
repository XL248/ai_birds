<script setup>
import { onMounted, ref, watch } from 'vue'
import { Camera, ImagePlus, LoaderCircle, ShieldCheck } from 'lucide-vue-next'
import { api } from '../api.js'
import { useSessionStore } from '../stores/session.js'

const props = defineProps({
  bird: { type: Object, required: true },
  compact: Boolean
})
const emit = defineEmits(['open-photo'])
const session = useSessionStore()
const photos = ref([])
const total = ref(0)
const page = ref(1)
const hasMore = ref(false)
const loading = ref(false)
const loadingMore = ref(false)
const error = ref('')
const notice = ref('')
const uploadBusy = ref(false)
const uploadCaption = ref('')
const uploadInput = ref(null)

onMounted(load)
watch(() => props.bird.slug, load)

async function load() {
  if (!props.bird?.slug) return
  loading.value = true
  error.value = ''
  notice.value = ''
  page.value = 1
  try {
    const result = await api.get(
      `/api/birds/${encodeURIComponent(props.bird.slug)}/photos?page=1&size=24`)
    const data = result.page || {}
    photos.value = data.items || []
    total.value = Number(data.total) || 0
    hasMore.value = Boolean(data.hasMore)
  } catch (requestError) {
    error.value = requestError.message || '图集加载失败。'
  } finally {
    loading.value = false
  }
}

async function loadMore() {
  if (loadingMore.value || !hasMore.value) return
  loadingMore.value = true
  try {
    const nextPage = page.value + 1
    const result = await api.get(
      `/api/birds/${encodeURIComponent(props.bird.slug)}/photos?page=${nextPage}&size=24`)
    const data = result.page || {}
    photos.value.push(...(data.items || []))
    page.value = Number(data.page) || nextPage
    hasMore.value = Boolean(data.hasMore)
  } catch (requestError) {
    error.value = requestError.message || '更多照片加载失败。'
  } finally {
    loadingMore.value = false
  }
}

async function uploadPhoto(event) {
  const file = event.target?.files?.[0]
  if (!file) return
  uploadBusy.value = true
  error.value = ''
  notice.value = ''
  try {
    const form = new FormData()
    form.append('file', file, file.name)
    form.append('caption', uploadCaption.value || `${props.bird.commonName}照片`)
    const result = await api.upload(
      `/api/birds/${props.bird.id}/photos`, form)
    uploadCaption.value = ''
    notice.value = result.message || '照片已提交。'
    if (result.photo?.reviewStatus === 'APPROVED') {
      await load()
    }
  } catch (requestError) {
    error.value = requestError.message || '照片上传失败。'
  } finally {
    uploadBusy.value = false
    event.target.value = ''
  }
}

function openPhoto(index) {
  emit('open-photo', photos.value, index)
}
</script>

<template>
  <section class="bird-album" :class="{ compact }">
    <header>
      <div>
        <p class="eyebrow">SPECIES ALBUM</p>
        <h3>物种图集 <span>{{ total }}</span></h3>
      </div>
      <div v-if="session.user" class="album-upload">
        <input
          ref="uploadInput"
          type="file"
          accept="image/jpeg,image/png"
          @change="uploadPhoto"
        />
        <input v-model="uploadCaption" maxlength="300" placeholder="照片说明（可选）" />
        <button type="button" :disabled="uploadBusy" @click="uploadInput?.click()">
          <LoaderCircle v-if="uploadBusy" class="spin" :size="13" />
          <ImagePlus v-else :size="13" />
          {{ session.hasPermission('bird.catalog.manage') ? '上传官方照片' : '投稿照片' }}
        </button>
      </div>
    </header>

    <div v-if="loading" class="album-state"><LoaderCircle class="spin" :size="18" /> 正在加载图集…</div>
    <div v-else-if="error" class="album-state error">{{ error }}</div>
    <div v-else-if="!photos.length" class="album-state empty">
      <Camera :size="21" />
      <span>还没有公开照片，欢迎成为第一位投稿者。</span>
    </div>
    <div v-else class="album-grid">
      <button
        v-for="(photo, index) in photos"
        :key="photo.id"
        type="button"
        class="album-photo"
        @click="openPhoto(index)"
      >
        <img :src="photo.thumbnailUrl || photo.imageUrl" :alt="photo.caption || bird.commonName" loading="lazy" decoding="async" />
        <span v-if="photo.cover">封面</span>
        <small>{{ photo.photographer || '观鸟者' }}</small>
      </button>
    </div>

    <button v-if="hasMore" class="album-more" type="button" :disabled="loadingMore" @click="loadMore">
      <LoaderCircle v-if="loadingMore" class="spin" :size="14" />{{ loadingMore ? '加载中' : '加载更多照片' }}
    </button>
    <p v-if="notice" class="album-notice"><ShieldCheck :size="13" />{{ notice }}</p>
  </section>
</template>

<style scoped>
.bird-album { margin-top: 20px; padding: 16px; border: 1px solid #dce5de; background: #fff; }
.bird-album.compact { margin: 0 -14px -14px; padding: 14px; border: 0; border-top: 1px solid var(--line); background: #f8faf8; }
.bird-album > header { display: flex; align-items: end; justify-content: space-between; gap: 12px; }
.bird-album h3 { margin: 2px 0 0; color: #263d31; font-size: 16px; }
.bird-album h3 span { color: #6c8a77; font-size: 10px; }
.album-upload { display: flex; align-items: center; gap: 5px; }
.album-upload > input[type=file] { position: absolute; width: 1px; height: 1px; overflow: hidden; opacity: 0; pointer-events: none; }
.album-upload > input[type=text], .album-upload > input:not([type]) { width: 130px; min-height: 32px; padding: 0 7px; border: 1px solid #d4dfd7; font-size: 9px; }
.album-upload button, .album-more { min-height: 32px; display: inline-flex; align-items: center; justify-content: center; gap: 5px; padding: 0 9px; border: 1px solid #b8ccbe; background: #fff; color: var(--forest); font-size: 9px; cursor: pointer; }
.album-grid { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 7px; margin-top: 12px; }
.album-photo { position: relative; min-width: 0; aspect-ratio: 1.16; overflow: hidden; padding: 0; border: 0; background: #e9f0eb; cursor: zoom-in; }
.album-photo img { width: 100%; height: 100%; object-fit: cover; transition: transform .2s ease; }
.album-photo:hover img { transform: scale(1.035); }
.album-photo > span { position: absolute; top: 5px; left: 5px; padding: 3px 5px; background: rgba(247,252,248,.9); color: #355d47; font-size: 7px; }
.album-photo > small { position: absolute; right: 0; bottom: 0; left: 0; padding: 13px 5px 4px; overflow: hidden; background: linear-gradient(transparent, rgba(9,25,17,.7)); color: #fff; font-size: 7px; text-overflow: ellipsis; white-space: nowrap; }
.album-state { min-height: 120px; display: flex; align-items: center; justify-content: center; gap: 7px; margin-top: 10px; border: 1px dashed #d8e2db; color: #7c8c83; font-size: 9px; }
.album-state.error { color: #a44e3e; }
.album-state.empty { flex-direction: column; }
.album-more { width: 100%; margin-top: 9px; }
.album-notice { display: flex; align-items: center; gap: 5px; margin: 9px 0 0; color: #4d725b; font-size: 8px; }
@media (max-width: 560px) {
  .bird-album > header { align-items: start; flex-direction: column; }
  .album-upload { width: 100%; flex-wrap: wrap; }
  .album-upload > input:not([type=file]) { flex: 1; min-width: 100px; }
  .album-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}
</style>
