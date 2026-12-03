<script setup>
import { onMounted, ref, watch } from 'vue'
import { LoaderCircle, RefreshCw } from 'lucide-vue-next'
import { api } from '../api.js'

const props = defineProps({
  purpose: { type: String, required: true },
  resetKey: { type: Number, default: 0 }
})

const emit = defineEmits(['change'])
const challenge = ref(null)
const answer = ref('')
const loading = ref(false)
const error = ref('')

async function refresh() {
  loading.value = true
  answer.value = ''
  error.value = ''
  emit('change', null)
  try {
    challenge.value = await api.post('/api/auth/captcha/challenge', { purpose: props.purpose })
  } catch (loadError) {
    challenge.value = null
    error.value = loadError.message || '验证码加载失败'
  } finally {
    loading.value = false
  }
}

watch([challenge, answer], () => {
  if (challenge.value && answer.value.trim()) {
    emit('change', {
      challengeId: challenge.value.challengeId,
      answer: answer.value.trim()
    })
  } else {
    emit('change', null)
  }
})

watch(() => props.resetKey, refresh)
onMounted(refresh)
</script>

<template>
  <div class="auth-captcha">
    <button type="button" class="captcha-image" title="刷新验证码" @click="refresh">
      <img v-if="challenge" :src="challenge.imageDataUrl" alt="图形验证码" />
      <LoaderCircle v-else-if="loading" class="spin" :size="17" />
      <span v-else><RefreshCw :size="15" /> 刷新</span>
    </button>
    <input
      v-model.trim="answer"
      class="captcha-answer"
      autocomplete="off"
      maxlength="5"
      placeholder="输入图中字符"
      aria-label="图形验证码"
    />
    <p v-if="error" class="captcha-error" role="alert">{{ error }}</p>
  </div>
</template>

<style scoped>
.auth-captcha { display: grid; grid-template-columns: 132px minmax(0, 1fr); gap: 8px; }
.captcha-image { width: 132px; height: 46px; display: grid; place-items: center; padding: 0; overflow: hidden; border: 1px solid #cfdad1; background: #edf4ee; color: #708076; cursor: pointer; }
.captcha-image img { display: block; width: 132px; height: 46px; }
.captcha-image span { display: flex; align-items: center; gap: 5px; font-size: 10px; }
.captcha-answer { min-width: 0; min-height: 44px; padding: 0 10px; border: 1px solid #cfdad1; background: #fbfcfb; text-transform: uppercase; }
.captcha-error { grid-column: 1 / -1; margin: 0; color: #a34d3c; font-size: 10px; }
@media (max-width: 520px) { .auth-captcha { grid-template-columns: 1fr; } .captcha-image { width: 100%; } .captcha-image img { width: 100%; object-fit: cover; } }
</style>
