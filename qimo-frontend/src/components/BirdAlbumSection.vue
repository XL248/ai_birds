<script setup>
import { onMounted, ref, watch } from 'vue'
import { Camera, ImagePlus, LoaderCircle, Pencil, ShieldCheck, Trash2, X } from 'lucide-vue-next'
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
const editTarget = ref(null)
const editForm = ref({ caption: '', photographer: '' })
const saving = ref(false)
const removingId = ref(null)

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


function startEdit(photo) {
  editTarget.value = photo
  editForm.value = {
    caption: photo.caption || '',
    photographer: photo.photographer || ''
  }
}

function cancelEdit() {
  editTarget.value = null
  editForm.value = { caption: '', photographer: '' }
}

async function saveEdit() {
  const photo = editTarget.value
  if (!photo || saving.value) return
  saving.value = true
  error.value = ''
  try {
    const result = await api.put(
      `/api/birds/${props.bird.id}/photos/${photo.id}`,
      {
        caption: editForm.value.caption,
        photographer: editForm.value.photographer
      })
    notice.value = result.message || '照片信息已更新'
    cancelEdit()
    await load()
  } catch (requestError) {
    error.value = requestError.message || '修改失败。'
  } finally {
    saving.value = false
  }
}

async function removePhoto(photo) {
  if (removingId.value) return
  if (!window.confirm('确认删除这张照片？删除后不可恢复。')) return
  removingId.value = photo.id
  error.value = ''
  try {
    const result = await api.delete(`/api/birds/${props.bird.id}/photos/${photo.id}`)
    notice.value = result.message || '照片已删除'
    await load()
  } catch (requestError) {
    error.value = requestError.message || '删除失败。'
  } finally {
    removingId.value = null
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
    notice.value = '照片已提交，可在「我的记录 → 我的投稿」查看审核进度。'
    await load()
  } catch (requestError) {
    error.value = requestError.message || '照片上传失败。'
  } finally {
    uploadBusy.value = false
    event.target.value = ''
  }
}

function canManage(photo) {
  if (!session.user) return false
  if (session.hasPermission('bird.catalog.manage')) return true
  return Boolean(photo.uploadedBy) && photo.uploadedBy === session.user.id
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
      <div v-for="(photo, index) in photos" :key="photo.id" class="album-cell">
        <button
          type="button"
          class="album-photo"
          @click="openPhoto(index)"
        >
          <img :src="photo.thumbnailUrl || photo.imageUrl" :alt="photo.caption || bird.commonName" loading="lazy" decoding="async" />
          <span v-if="photo.cover">封面</span>
          <small>{{ photo.photographer || '观鸟者' }}</small>
        </button>
        <div v-if="canManage(photo)" class="album-actions">
          <button type="button" title="编辑照片信息" aria-label="编辑照片信息" @click.stop="startEdit(photo)">
            <Pencil :size="13" />
          </button>
          <button
            type="button"
            class="danger"
            title="删除这张照片"
            aria-label="删除这张照片"
            :disabled="removingId === photo.id"
            @click.stop="removePhoto(photo)"
          >
            <LoaderCircle v-if="removingId === photo.id" class="spin" :size="13" />
            <Trash2 v-else :size="13" />
          </button>
        </div>
      </div>
    </div>

    <button v-if="hasMore" class="album-more" type="button" :disabled="loadingMore" @click="loadMore">
      <LoaderCircle v-if="loadingMore" class="spin" :size="14" />{{ loadingMore ? '加载中' : '加载更多照片' }}
    </button>
    <p v-if="notice" class="album-notice"><ShieldCheck :size="13" />{{ notice }}</p>

    <div v-if="editTarget" class="album-edit-mask" @click.self="cancelEdit">
      <form class="album-edit" @submit.prevent="saveEdit">
        <header>
          <b>编辑照片信息</b>
          <button type="button" class="icon" aria-label="关闭" @click="cancelEdit"><X :size="15" /></button>
        </header>
        <label>
          照片说明
          <input v-model="editForm.caption" maxlength="300" placeholder="例如：雪后在湿地浅滩觅食" />
        </label>
        <label>
          摄影者
          <input v-model="editForm.photographer" maxlength="80" placeholder="署名，可留空" />
        </label>
        <p class="album-edit__hint">换图请删除后重新上传；说明与署名可以随时改。</p>
        <footer>
          <button type="button" class="ghost" @click="cancelEdit">取消</button>
          <button type="submit" class="primary" :disabled="saving">
            <LoaderCircle v-if="saving" class="spin" :size="13" />{{ saving ? '保存中' : '保存' }}
          </button>
        </footer>
      </form>
    </div>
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
.album-cell { position: relative; }
.album-actions {
  position: absolute;
  top: 6px;
  right: 6px;
  display: flex;
  gap: 4px;
  opacity: 0;
  transform: translateY(-3px);
  transition: opacity .16s ease, transform .16s ease;
}
.album-cell:hover .album-actions,
.album-cell:focus-within .album-actions { opacity: 1; transform: translateY(0); }
.album-actions button {
  width: 26px;
  height: 26px;
  display: grid;
  place-items: center;
  border: 1px solid rgba(255,255,255,.7);
  border-radius: 8px;
  background: rgba(255,255,255,.92);
  color: #2f5544;
  cursor: pointer;
  box-shadow: 0 3px 10px rgba(10,35,24,.18);
  transition: background .14s ease, color .14s ease;
}
.album-actions button:hover { background: #1e6a4a; color: #fff; border-color: #1e6a4a; }
.album-actions button.danger:hover { background: #b5372c; border-color: #b5372c; }
.album-actions button:disabled { opacity: .6; cursor: wait; }

.album-grid { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 7px; }
.album-photo { position: relative; display: block; width: 100%; min-width: 0; aspect-ratio: 1.16; overflow: hidden; padding: 0; border: 0; background: #e9f0eb; cursor: zoom-in; }
.album-photo img { width: 100%; height: 100%; object-fit: cover; transition: transform .2s ease; }
.album-photo:hover img { transform: scale(1.035); }
.album-photo > span { position: absolute; top: 5px; left: 5px; padding: 3px 5px; background: rgba(247,252,248,.9); color: #355d47; font-size: 7px; }
.album-photo > small { position: absolute; right: 0; bottom: 0; left: 0; padding: 13px 5px 4px; overflow: hidden; background: linear-gradient(transparent, rgba(9,25,17,.7)); color: #fff; font-size: 7px; text-overflow: ellipsis; white-space: nowrap; }

.album-edit-mask { position: fixed; inset: 0; z-index: 60; display: grid; place-items: center; padding: 20px; background: rgba(9, 24, 16, .42); }
.album-edit { width: min(340px, 100%); display: grid; gap: 10px; padding: 16px; background: #fffdf8; border: 1px solid #dbe4dc; box-shadow: 0 18px 40px -22px rgba(10, 30, 20, .45); }
.album-edit header { display: flex; align-items: center; justify-content: space-between; }
.album-edit header b { color: #21382b; font-size: 12px; }
.album-edit header .icon { display: inline-flex; padding: 3px; border: 0; background: none; color: #6d7f75; cursor: pointer; }
.album-edit label { display: grid; gap: 5px; color: #57705f; font-size: 9px; }
.album-edit input { min-height: 32px; padding: 0 8px; border: 1px solid #d4dfd7; background: #fff; color: #22392c; font-size: 10px; }
.album-edit__hint { margin: 0; color: #8a988f; font-size: 8px; }
.album-edit footer { display: flex; justify-content: flex-end; gap: 6px; }
.album-edit footer button { min-height: 30px; padding: 0 12px; border: 1px solid #cddcd1; background: #fff; color: #375c47; font-size: 9px; cursor: pointer; }
.album-edit footer button.primary { display: inline-flex; align-items: center; gap: 5px; border-color: #1e6a4a; background: #1e6a4a; color: #f6f3e6; }
.album-edit footer button:disabled { opacity: .6; cursor: default; }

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
