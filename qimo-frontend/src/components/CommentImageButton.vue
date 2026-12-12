<script setup>
/**
 * 评论配图：选图 → 先上传拿到 /uploads/... 地址 → 随评论一起提交。
 * 上传与评论是两个请求：图片先落到 uploads/comments/，评论只存地址，
 * 这样即使发布失败，用户也能保留已选好的图重试。
 */
import { ref } from 'vue'
import { ImagePlus, LoaderCircle, X } from 'lucide-vue-next'
import { api } from '../api.js'

const props = defineProps({
  modelValue: { type: String, default: '' },
  disabled: { type: Boolean, default: false }
})
const emit = defineEmits(['update:modelValue'])

const input = ref(null)
const uploading = ref(false)
const error = ref('')

function pick() {
  if (props.disabled || uploading.value) return
  error.value = ''
  input.value?.click()
}

async function onChange(event) {
  const file = event.target.files?.[0]
  event.target.value = ''
  if (!file) return
  if (file.size > 10 * 1024 * 1024) {
    error.value = '图片不能超过 10 MB'
    return
  }
  uploading.value = true
  error.value = ''
  try {
    const form = new FormData()
    form.append('file', file)
    const result = await api.upload('/api/social/comment-image', form)
    emit('update:modelValue', result.url || '')
  } catch (uploadError) {
    error.value = uploadError.status === 404
      ? '上传接口未就绪，重启后端后再试'
      : (uploadError.message || '图片上传失败')
  } finally {
    uploading.value = false
  }
}

function clear() {
  emit('update:modelValue', '')
  error.value = ''
}
</script>

<template>
  <div class="cib">
    <input ref="input" class="cib__input" type="file" accept="image/jpeg,image/png,image/gif,image/webp" @change="onChange" />

    <button
      v-if="!modelValue"
      type="button"
      class="cib__pick"
      :disabled="disabled || uploading"
      :title="error || '添加一张图（支持 GIF 动图）'"
      @click="pick"
    >
      <LoaderCircle v-if="uploading" class="spin" :size="15" />
      <ImagePlus v-else :size="15" />
      <span>{{ uploading ? '上传中' : '图片' }}</span>
    </button>

    <div v-else class="cib__preview">
      <img :src="modelValue" alt="评论配图" />
      <button type="button" class="cib__remove" aria-label="移除图片" @click="clear">
        <X :size="12" />
      </button>
    </div>

    <p v-if="error" class="cib__error">{{ error }}</p>
  </div>
</template>

<style scoped>
.cib { display: flex; align-items: center; gap: 8px; }
.cib__input { display: none; }

.cib__pick {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  height: 30px;
  padding: 0 10px;
  border-radius: 8px;
  border: 1px dashed var(--line-strong, rgba(30, 106, 74, .28));
  background: rgba(255, 255, 255, .6);
  color: var(--brand, #1e6a4a);
  font-size: 12px;
  cursor: pointer;
  transition: background .16s ease, border-color .16s ease;
}
.cib__pick:hover:not(:disabled) { background: #fff; border-color: var(--brand, #1e6a4a); }
.cib__pick:disabled { opacity: .6; cursor: not-allowed; }

.cib__preview { position: relative; width: 44px; height: 32px; }
.cib__preview img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  border-radius: 7px;
  border: 1px solid var(--line, rgba(20, 40, 32, .12));
}
.cib__remove {
  position: absolute;
  top: -6px;
  right: -6px;
  width: 16px;
  height: 16px;
  display: grid;
  place-items: center;
  border: none;
  border-radius: 50%;
  background: rgba(18, 33, 26, .82);
  color: #fff;
  cursor: pointer;
}
.cib__error { margin: 0; font-size: 11px; color: var(--danger-600, #b4472f); }

.spin { animation: cibSpin 1s linear infinite; }
@keyframes cibSpin { to { transform: rotate(360deg); } }
</style>
