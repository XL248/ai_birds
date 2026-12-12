<script setup>
import { onMounted, ref } from 'vue'
import { LoaderCircle, Pencil, Trash2, X, ImageOff } from 'lucide-vue-next'
import { api } from '../api.js'

const photos = ref([])
const pending = ref(0)
const loading = ref(true)
const error = ref('')
const notice = ref('')
const editTarget = ref(null)
const editForm = ref({ caption: '', photographer: '' })
const saving = ref(false)
const removingId = ref(null)
const broken = ref({})

const STATUS_TEXT = { PENDING: '待审核', APPROVED: '已通过', REJECTED: '未通过' }

onMounted(load)

async function load() {
  loading.value = true
  error.value = ''
  try {
    const result = await api.get('/api/my/photos?limit=60')
    photos.value = result.photos || []
    pending.value = Number(result.pending || 0)
  } catch (e) {
    error.value = e?.message || '读取投稿失败，请稍后再试'
  } finally {
    loading.value = false
  }
}

function statusText(status) {
  return STATUS_TEXT[status] || status || '待审核'
}

function thumb(photo) {
  return photo.thumbnailUrl || photo.imageUrl || ''
}

function markBroken(photo) {
  broken.value = { ...broken.value, [photo.id]: true }
}

function speciesLink(photo) {
  if (!photo.speciesSlug) return '/birds'
  return `/birds?species=${encodeURIComponent(photo.speciesSlug)}`
}

function startEdit(photo) {
  editTarget.value = photo
  editForm.value = { caption: photo.caption || '', photographer: photo.photographer || '' }
  notice.value = ''
}

function cancelEdit() {
  editTarget.value = null
}

async function saveEdit() {
  const photo = editTarget.value
  if (!photo || saving.value) return
  saving.value = true
  notice.value = ''
  try {
    await api.put(`/api/birds/${photo.speciesId}/photos/${photo.id}`, {
      caption: editForm.value.caption.trim(),
      photographer: editForm.value.photographer.trim()
    })
    const target = photos.value.find((item) => item.id === photo.id)
    if (target) {
      target.caption = editForm.value.caption.trim()
      target.photographer = editForm.value.photographer.trim()
    }
    notice.value = '已保存照片说明。'
    editTarget.value = null
  } catch (e) {
    notice.value = e?.message || '保存失败，请稍后再试'
  } finally {
    saving.value = false
  }
}

async function remove(photo) {
  if (removingId.value) return
  if (!window.confirm('确认删除这张照片？删除后不可恢复。')) return
  removingId.value = photo.id
  notice.value = ''
  try {
    await api.delete(`/api/birds/${photo.speciesId}/photos/${photo.id}`)
    photos.value = photos.value.filter((item) => item.id !== photo.id)
    if (photo.reviewStatus === 'PENDING') pending.value = Math.max(0, pending.value - 1)
    notice.value = '已删除这张照片。'
  } catch (e) {
    notice.value = e?.message || '删除失败，请稍后再试'
  } finally {
    removingId.value = null
  }
}
</script>

<template>
  <div class="mysub">
    <div class="mysub__head">
      <div>
        <strong>我上传的照片</strong>
        <small>待审、通过与未通过的照片都在这里管理</small>
      </div>
      <span v-if="pending" class="mysub__pending">{{ pending }} 张待审核</span>
    </div>

    <div v-if="loading" class="mysub__state"><LoaderCircle class="spin" :size="18" /> 正在读取你的投稿…</div>
    <div v-else-if="error" class="mysub__state is-error">{{ error }}</div>
    <div v-else-if="!photos.length" class="mysub__state is-empty">
      <ImageOff :size="22" />
      <span>还没有投过照片。在图鉴的物种详情里点「上传照片」，通过审核后会出现在社区图集，这里可以随时改说明或删除。</span>
    </div>

    <ul v-else class="mysub__grid">
      <li v-for="photo in photos" :key="photo.id" class="mysub__item">
        <div class="mysub__thumb">
          <img
            v-if="thumb(photo) && !broken[photo.id]"
            :src="thumb(photo)"
            :alt="photo.caption || photo.speciesName || '物种照片'"
            loading="lazy"
            decoding="async"
            @error="markBroken(photo)"
          />
          <span v-else class="mysub__noimg"><ImageOff :size="18" /></span>
        </div>

        <div class="mysub__copy">
          <RouterLink class="mysub__species" :to="speciesLink(photo)">
            {{ photo.speciesName || '未命名物种' }}
          </RouterLink>
          <p class="mysub__caption">{{ photo.caption || '未填写照片说明' }}</p>
          <p class="mysub__meta">
            <em :class="'is-' + (photo.reviewStatus || 'PENDING').toLowerCase()">{{ statusText(photo.reviewStatus) }}</em>
            <span>{{ photo.photographer || '未填写摄影者' }}</span>
          </p>
        </div>

        <div class="mysub__actions">
          <button type="button" class="mysub__btn" @click="startEdit(photo)"><Pencil :size="13" /> 编辑</button>
          <button
            type="button"
            class="mysub__btn is-danger"
            :disabled="removingId === photo.id"
            @click="remove(photo)"
          >
            <LoaderCircle v-if="removingId === photo.id" class="spin" :size="13" />
            <Trash2 v-else :size="13" /> 删除
          </button>
        </div>
      </li>
    </ul>

    <p v-if="notice" class="mysub__notice">{{ notice }}</p>

    <div v-if="editTarget" class="mysub-dialog" role="dialog" aria-modal="true" aria-label="编辑照片信息">
      <div class="mysub-dialog__panel">
        <header>
          <div>
            <strong>编辑照片信息</strong>
            <small>{{ editTarget.speciesName }} · {{ statusText(editTarget.reviewStatus) }}</small>
          </div>
          <button type="button" aria-label="关闭" @click="cancelEdit"><X :size="16" /></button>
        </header>
        <label>照片说明<input v-model="editForm.caption" maxlength="160" placeholder="例如：河滩边觅食的成鸟" /></label>
        <label>摄影者<input v-model="editForm.photographer" maxlength="64" placeholder="署名或昵称" /></label>
        <p class="mysub-dialog__hint">换图请删除后重新上传，这里只改说明与署名。</p>
        <footer>
          <button type="button" class="button button-outline button-small" @click="cancelEdit">取消</button>
          <button type="button" class="button button-primary button-small" :disabled="saving" @click="saveEdit">
            <LoaderCircle v-if="saving" class="spin" :size="14" /><span v-else>保存</span>
          </button>
        </footer>
      </div>
    </div>
  </div>
</template>

<style scoped>
.mysub { display: grid; gap: 12px; padding: 18px 18px 22px; }

.mysub__head { display: flex; align-items: flex-end; justify-content: space-between; gap: 12px; }
.mysub__head strong { display: block; font-size: 13px; letter-spacing: .02em; color: var(--ink, #12211a); }
.mysub__head small { display: block; margin-top: 3px; font-size: 11.5px; color: #7d8d83; }
.mysub__pending {
  flex: none;
  padding: 3px 9px;
  border-radius: 999px;
  border: 1px solid rgba(176, 138, 74, .35);
  background: rgba(176, 138, 74, .12);
  color: #8a6a35;
  font-size: 11.5px;
}

.mysub__state {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  min-height: 120px;
  padding: 20px;
  border: 1px dashed #cfdbd2;
  border-radius: 12px;
  background: #f7faf8;
  color: #6b7f72;
  font-size: 12.5px;
  line-height: 1.8;
  text-align: center;
}
.mysub__state.is-empty { flex-direction: column; gap: 10px; max-width: 560px; margin-inline: auto; }
.mysub__state.is-error { border-color: rgba(188, 74, 60, .35); color: #a3453a; background: #fdf6f5; }

.mysub__grid { display: grid; gap: 10px; margin: 0; padding: 0; list-style: none; }

.mysub__item {
  display: grid;
  grid-template-columns: 76px minmax(0, 1fr) auto;
  align-items: center;
  gap: 12px;
  padding: 10px;
  border: 1px solid #e3ece6;
  border-radius: 12px;
  background: #fff;
}

.mysub__thumb { width: 76px; height: 76px; border-radius: 9px; overflow: hidden; background: #eef4ef; }
.mysub__thumb img { width: 100%; height: 100%; object-fit: cover; display: block; }
.mysub__noimg { display: grid; place-items: center; width: 100%; height: 100%; color: #9db1a4; }

.mysub__copy { min-width: 0; }
.mysub__species { font-size: 13.5px; font-weight: 700; color: #1e6a4a; text-decoration: none; }
.mysub__species:hover { text-decoration: underline; }
.mysub__caption {
  margin: 3px 0 0;
  font-size: 12px;
  color: #4f6357;
  overflow: hidden;
  display: -webkit-box;
  -webkit-line-clamp: 1;
  -webkit-box-orient: vertical;
}
.mysub__meta { display: flex; align-items: center; gap: 8px; margin: 5px 0 0; font-size: 11px; color: #7d8d83; }
.mysub__meta em { font-style: normal; padding: 1px 7px; border-radius: 999px; background: #eef4ef; color: #58705f; }
.mysub__meta em.is-pending { background: rgba(176, 138, 74, .14); color: #8a6a35; }
.mysub__meta em.is-approved { background: rgba(30, 106, 74, .12); color: #1e6a4a; }
.mysub__meta em.is-rejected { background: rgba(188, 74, 60, .12); color: #a3453a; }

.mysub__actions { display: flex; gap: 6px; }
.mysub__btn {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  height: 28px;
  padding: 0 10px;
  border-radius: 8px;
  border: 1px solid #d5e2d9;
  background: #fff;
  color: #3c5a48;
  font-size: 11.5px;
  cursor: pointer;
}
.mysub__btn:hover { border-color: #9dbfa9; color: #1e6a4a; }
.mysub__btn.is-danger { border-color: rgba(188, 74, 60, .28); color: #a3453a; }
.mysub__btn.is-danger:hover { background: #fdf3f1; }
.mysub__btn:disabled { opacity: .55; cursor: not-allowed; }

.mysub__notice { margin: 0; font-size: 12px; color: #58705f; }

.mysub-dialog {
  position: fixed;
  inset: 0;
  z-index: 3200;
  display: grid;
  place-items: center;
  padding: 20px;
  background: rgba(10, 24, 18, .42);
  backdrop-filter: blur(2px);
}
.mysub-dialog__panel {
  width: min(420px, 100%);
  padding: 16px;
  border-radius: 14px;
  background: #fff;
  box-shadow: 0 24px 60px rgba(10, 30, 20, .24);
  display: grid;
  gap: 10px;
}
.mysub-dialog__panel header { display: flex; align-items: flex-start; justify-content: space-between; gap: 10px; }
.mysub-dialog__panel header strong { display: block; font-size: 14px; }
.mysub-dialog__panel header small { display: block; margin-top: 2px; font-size: 11.5px; color: #7d8d83; }
.mysub-dialog__panel header button {
  border: 0;
  background: transparent;
  color: #6b7f72;
  cursor: pointer;
  padding: 2px;
}
.mysub-dialog__panel label { display: grid; gap: 4px; font-size: 12px; color: #4f6357; }
.mysub-dialog__panel input {
  height: 36px;
  padding: 0 10px;
  border-radius: 9px;
  border: 1px solid #d8e3db;
  background: #fbfdfb;
  font-size: 13px;
  color: #12211a;
}
.mysub-dialog__panel input:focus { outline: 2px solid rgba(30, 106, 74, .18); border-color: #1e6a4a; }
.mysub-dialog__hint { margin: 0; font-size: 11px; color: #8a9a90; }
.mysub-dialog__panel footer { display: flex; justify-content: flex-end; gap: 8px; margin-top: 2px; }

@media (max-width: 640px) {
  .mysub__item { grid-template-columns: 64px minmax(0, 1fr); }
  .mysub__thumb { width: 64px; height: 64px; }
  .mysub__actions { grid-column: 1 / -1; justify-content: flex-end; }
}
</style>
