<script setup>
import { onBeforeUnmount, ref } from 'vue'
import {
  AlertCircle,
  ArrowRight,
  Camera,
  CheckCircle2,
  LoaderCircle,
  ShieldCheck,
  UploadCloud,
  X
} from 'lucide-vue-next'
import { api } from '../api.js'

const emit = defineEmits(['close', 'open-bird'])
const fileInput = ref(null)
const file = ref(null)
const previewUrl = ref('')
const result = ref(null)
const loading = ref(false)
const error = ref('')
const feedbackBusy = ref('')
const feedbackNotice = ref('')
const dragging = ref(false)

function selectFile(target) {
  error.value = ''
  result.value = null
  const selected = target?.files?.[0]
  if (!selected) return
  if (!['image/jpeg', 'image/png', 'image/webp'].includes(selected.type)) {
    error.value = '仅支持 JPEG、PNG 或 WebP 图片。'
    return
  }
  if (selected.size > 10 * 1024 * 1024) {
    error.value = '图片不能超过 10 MB。'
    return
  }
  if (previewUrl.value) URL.revokeObjectURL(previewUrl.value)
  file.value = selected
  previewUrl.value = URL.createObjectURL(selected)
}

function onFileChange(event) {
  selectFile(event.target)
}

function onDrop(event) {
  dragging.value = false
  selectFile(event.dataTransfer)
}

async function identify() {
  if (!file.value || loading.value) return
  loading.value = true
  error.value = ''
  result.value = null
  try {
    const form = new FormData()
    form.append('file', file.value, file.value.name)
    result.value = await api.upload('/api/ai/identify', form)
  } catch (requestError) {
    error.value = requestError.message || 'AI 识别失败，请稍后重试。'
  } finally {
    loading.value = false
  }
}

function reset() {
  if (previewUrl.value) URL.revokeObjectURL(previewUrl.value)
  file.value = null
  previewUrl.value = ''
  result.value = null
  error.value = ''
  if (fileInput.value) fileInput.value.value = ''
}

async function chooseCandidate(candidate) {
  if (!result.value?.requestId || feedbackBusy.value) return
  feedbackBusy.value = candidate.scientificName
  feedbackNotice.value = ''
  try {
    await api.post('/api/ai/feedback', {
      requestId: result.value.requestId,
      result: 'CORRECT',
      selectedScientificName: candidate.scientificName,
      selectedSpeciesId: candidate.speciesId || null
    })
    feedbackNotice.value = '已记录人工确认结果。'
    if (candidate.bird) emit('open-bird', candidate.bird)
  } catch (requestError) {
    error.value = requestError.message || '反馈保存失败。'
  } finally {
    feedbackBusy.value = ''
  }
}

async function markIncorrect() {
  if (!result.value?.requestId || feedbackBusy.value) return
  feedbackBusy.value = 'wrong'
  feedbackNotice.value = ''
  try {
    await api.post('/api/ai/feedback', {
      requestId: result.value.requestId,
      result: 'WRONG'
    })
    feedbackNotice.value = '已记录“结果不正确”，可以换一张照片重试。'
  } catch (requestError) {
    error.value = requestError.message || '反馈保存失败。'
  } finally {
    feedbackBusy.value = ''
  }
}

function askCandidate(candidate) {
  window.dispatchEvent(new CustomEvent('ai-birds:ask', {
    detail: {
      question: `介绍一下${candidate.commonName}`,
      commonName: candidate.commonName,
      scientificName: candidate.scientificName
    }
  }))
}

function percentage(value) {
  return `${(Number(value || 0) * 100).toFixed(1)}%`
}

onBeforeUnmount(() => {
  if (previewUrl.value) URL.revokeObjectURL(previewUrl.value)
})
</script>

<template>
  <Teleport to="body">
    <div class="identify-layer" @click.self="emit('close')">
      <section class="identify-panel" role="dialog" aria-modal="true" aria-labelledby="identify-title">
        <button class="identify-close icon-button" type="button" aria-label="关闭识别" @click="emit('close')"><X :size="19" /></button>
        <header class="identify-heading">
          <span><Camera :size="21" /></span>
          <div>
            <p class="eyebrow">AI BIRD IDENTIFICATION</p>
            <h2 id="identify-title">拍照识别鸟类</h2>
            <p>选择一张鸟体完整、光线充足的照片，AI 会返回最多 3 个候选。</p>
          </div>
        </header>

        <div v-if="!result" class="identify-upload-area" :class="{ dragging }" @dragover.prevent="dragging = true" @dragleave.prevent="dragging = false" @drop.prevent="onDrop">
          <input ref="fileInput" type="file" accept="image/jpeg,image/png,image/webp" @change="onFileChange" />
          <div v-if="previewUrl" class="identify-preview" :style="{ backgroundImage: `url('${previewUrl}')` }"></div>
          <div v-else class="identify-placeholder">
            <UploadCloud :size="29" />
            <strong>选择或拖入鸟类图片</strong>
            <small>JPEG / PNG / WebP，最大 10 MB</small>
          </div>
          <div class="identify-upload-actions">
            <button class="button button-outline" type="button" @click="fileInput?.click()">{{ file ? '重新选择' : '选择图片' }}</button>
            <button v-if="file" class="button button-primary" type="button" :disabled="loading" @click="identify">
              <LoaderCircle v-if="loading" class="spin" :size="16" /><Camera v-else :size="16" />
              {{ loading ? '正在识别' : '开始识别' }}
            </button>
          </div>
        </div>

        <div v-else class="identify-results">
          <div class="identify-result-summary" :class="`status-${result.status}`">
            <CheckCircle2 v-if="result.status === 'ok'" :size="19" />
            <AlertCircle v-else :size="19" />
            <div><strong>{{ result.message }}</strong><span>{{ result.modelVersion }} · {{ result.latencyMs }}ms</span></div>
          </div>

          <section class="identify-family-panel">
            <header>
              <strong>科级识别</strong>
              <small>当物种置信度不足时，科级结果通常更稳定</small>
            </header>
            <div v-if="result.familyCandidates?.length" class="identify-family-list">
              <article v-for="family in result.familyCandidates" :key="family.family">
                <span>{{ family.family }}</span>
                <strong>{{ percentage(family.confidence) }}</strong>
                <small v-if="family.bestSpecies">{{ family.bestSpecies.replaceAll('_', ' ') }}</small>
              </article>
            </div>
            <p v-else class="identify-empty">这次没有给出科级判断。</p>
          </section>

          <article
            v-for="(candidate, index) in result.candidates"
            :key="candidate.scientificName"
            class="identify-candidate"
            :class="{ primary: index === 0, unmatched: !candidate.matched }"
          >
            <span class="candidate-rank">{{ index + 1 }}</span>
            <div class="candidate-copy">
              <p>{{ candidate.orderName || '分类待确认' }}<template v-if="candidate.familyName"> · {{ candidate.familyName }}</template></p>
              <h3>{{ candidate.commonName }}</h3>
              <em>{{ candidate.scientificName }}</em>
              <span v-if="!candidate.matched" class="unmatched-label">AI 已识别，本地图鉴暂未收录</span>
            </div>
            <div class="candidate-confidence"><strong>{{ percentage(candidate.confidence) }}</strong><span>置信度</span></div>
            <div class="candidate-actions">
              <button class="candidate-ask" type="button" @click="askCandidate(candidate)">问问恋恋</button>
              <button class="candidate-open" type="button" :disabled="feedbackBusy === candidate.scientificName" @click="chooseCandidate(candidate)">
                <LoaderCircle v-if="feedbackBusy === candidate.scientificName" class="spin" :size="14" />
                {{ candidate.matched ? '选择并查看详情' : '选择此结果' }} <ArrowRight :size="14" />
              </button>
            </div>
          </article>

          <section class="identify-facts">
            <h3>识别知识</h3>
            <ul v-if="result.knowledgeFacts?.length"><li v-for="fact in result.knowledgeFacts" :key="fact">{{ fact }}</li></ul>
            <p v-else class="identify-empty">这次没有附带知识点。</p>
          </section>

          <section class="identify-reference-images">
            <h3>参考图片</h3>
            <div v-if="result.referenceImages?.length">
              <img v-for="image in result.referenceImages" :key="image" :src="image" alt="AI 参考图片" />
            </div>
            <p v-else class="identify-empty">这次没有参考图。</p>
          </section>

          <p v-if="feedbackNotice" class="feedback-notice">{{ feedbackNotice }}</p>
          <div class="identify-result-actions">
            <button class="button button-outline" type="button" :disabled="feedbackBusy === 'wrong'" @click="markIncorrect">结果不正确</button>
            <button class="button button-outline" type="button" @click="reset">识别另一张</button>
            <button class="button button-primary" type="button" @click="emit('close')">完成</button>
          </div>
        </div>

        <p v-if="error" class="identify-error" role="alert">{{ error }}</p>
        <p class="identify-privacy"><ShieldCheck :size="14" /> 图片仅用于本次识别，不保存原始照片。低置信度结果需要人工确认。</p>
      </section>
    </div>
  </Teleport>
</template>

<style scoped>
.identify-layer { position: fixed; z-index: 2200; inset: 0; display: grid; place-items: center; overflow-y: auto; padding: 24px; background: rgba(12,28,21,.58); }
.identify-panel { position: relative; width: min(760px, 100%); max-height: calc(100vh - 48px); overflow-y: auto; padding: 28px; border: 1px solid #d4ded7; background: #f8faf8; box-shadow: 0 24px 70px rgba(0,0,0,.24); }
.identify-close { position: absolute; top: 14px; right: 14px; }
.identify-heading { display: flex; gap: 13px; padding-right: 35px; }
.identify-heading > span { width: 44px; height: 44px; display: grid; flex: 0 0 auto; place-items: center; border-radius: 50%; background: #e3eee7; color: var(--forest); }
.identify-heading .eyebrow { margin-bottom: 4px; }
.identify-heading h2 { margin: 0; color: var(--ink); font-size: 23px; }
.identify-heading p:last-child { margin: 7px 0 0; color: #6e7f75; font-size: 11px; line-height: 1.65; }
.identify-upload-area { margin-top: 22px; padding: 13px; border: 1px dashed #aebfb4; background: #fff; }
.identify-upload-area.dragging { border-color: var(--forest); background: #eff6f1; }
.identify-upload-area > input { position: absolute; width: 1px; height: 1px; overflow: hidden; opacity: 0; pointer-events: none; }
.identify-preview, .identify-placeholder { height: 290px; }
.identify-preview { background-position: center; background-size: contain; background-repeat: no-repeat; background-color: #eff3f0; }
.identify-placeholder { display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 8px; border: 1px solid #e2e9e4; background: #f5f8f5; color: #75877c; text-align: center; }
.identify-placeholder svg { color: #669078; }
.identify-placeholder strong { color: #4e6557; font-size: 13px; }
.identify-placeholder small { font-size: 10px; }
.identify-upload-actions { display: flex; justify-content: end; gap: 8px; margin-top: 12px; }
.identify-results { margin-top: 20px; }
.identify-result-summary { display: flex; align-items: center; gap: 9px; padding: 12px 13px; border: 1px solid #dce6df; background: #fff; color: #53705f; }
.identify-result-summary strong, .identify-result-summary span { display: block; }
.identify-result-summary strong { font-size: 11px; }
.identify-result-summary span { margin-top: 3px; color: #8a978f; font-size: 8px; }
.identify-result-summary.status-unknown { color: #9a663e; }
.identify-family-panel { margin-top: 10px; padding: 12px 13px; border: 1px solid #dde5df; background: #fff; }
.identify-family-panel > header { display: flex; align-items: baseline; justify-content: space-between; gap: 12px; }
.identify-family-panel > header strong { color: #42584b; font-size: 10px; }
.identify-family-panel > header small { color: #89978e; font-size: 8px; }
.identify-family-list { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 7px; margin-top: 9px; }
.identify-family-list article { display: grid; gap: 3px; padding: 8px; background: #f2f7f3; }
.identify-family-list span { color: #65786d; font-size: 9px; }
.identify-family-list strong { color: var(--forest); font-size: 13px; }
.identify-family-list small { overflow: hidden; color: #8a978f; font-size: 7px; text-overflow: ellipsis; white-space: nowrap; }
.identify-candidate { position: relative; display: grid; grid-template-columns: 30px minmax(0, 1fr) auto; gap: 11px; align-items: center; margin-top: 8px; padding: 14px; border: 1px solid #dde5df; background: #fff; }
.identify-candidate.primary { border-color: #a8c2b1; box-shadow: inset 3px 0 #477b5e; }
.identify-candidate.unmatched { background: #fafbfa; }
.candidate-rank { width: 28px; height: 28px; display: grid; place-items: center; border-radius: 50%; background: #e8f1eb; color: var(--forest); font-size: 10px; font-weight: 700; }
.candidate-copy { min-width: 0; }
.candidate-copy p { margin: 0 0 3px; color: #849188; font-size: 8px; }
.candidate-copy h3 { margin: 0; color: #263b31; font-size: 17px; }
.candidate-copy em { display: block; margin-top: 3px; color: #72847a; font-family: Georgia, serif; font-size: 10px; }
.unmatched-label { display: inline-block; margin-top: 6px; padding: 3px 6px; background: #f0f1ef; color: #8b958f; font-size: 8px; }
.candidate-confidence { text-align: right; }
.candidate-confidence strong, .candidate-confidence span { display: block; }
.candidate-confidence strong { color: var(--forest); font-size: 18px; }
.candidate-confidence span { color: #929e97; font-size: 8px; }
.candidate-actions { grid-column: 2 / -1; justify-self: end; display: flex; align-items: center; gap: 7px; }
.candidate-ask { padding: 4px 7px; border: 1px solid #c7d8cd; background: #f2f7f3; color: #4b6a57; font-size: 8px; cursor: pointer; }
.candidate-open { display: inline-flex; align-items: center; gap: 5px; border: 0; background: transparent; color: var(--forest); font-size: 9px; font-weight: 700; cursor: pointer; }
.candidate-open:disabled { opacity: .55; cursor: wait; }
.feedback-notice { margin: 10px 0 0; padding: 8px 10px; background: #edf4ef; color: #4f705d; font-size: 9px; }
.identify-facts, .identify-reference-images { margin-top: 12px; padding: 12px 13px; border: 1px solid #dde5df; background: #fff; }
.identify-facts h3, .identify-reference-images h3 { margin: 0; color: #42584b; font-size: 11px; }
.identify-facts ul { margin: 8px 0 0; padding-left: 18px; color: #6e7f75; font-size: 9px; line-height: 1.7; }
.identify-facts li + li { margin-top: 4px; }
.identify-reference-images > div { display: flex; gap: 8px; margin-top: 9px; overflow-x: auto; }
.identify-reference-images img { width: 150px; height: 105px; flex: 0 0 auto; object-fit: cover; background: #edf2ee; }
.identify-result-actions { display: flex; justify-content: end; gap: 8px; margin-top: 16px; }
.identify-error { margin: 12px 0 0; padding: 9px 11px; background: #fff0ed; color: #a84e3e; font-size: 10px; }
.identify-privacy { display: flex; align-items: center; gap: 6px; margin: 18px 0 0; color: #8a978f; font-size: 8px; line-height: 1.5; }
@media (max-width: 560px) {
  .identify-layer { align-items: end; padding: 0; }
  .identify-panel { width: 100%; max-height: 92vh; padding: 23px 16px 28px; }
  .identify-preview, .identify-placeholder { height: 235px; }
  .identify-candidate { grid-template-columns: 27px minmax(0, 1fr) auto; padding: 12px 10px; }
  .identify-heading h2 { font-size: 20px; }
  .identify-family-list { grid-template-columns: 1fr; }
}

.identify-empty { margin: 8px 0 0; padding: 12px 14px; border: 1px dashed rgba(30, 106, 74, .2); border-radius: 10px; color: #7d8d83; font-size: 12.5px; line-height: 1.7; }
</style>
