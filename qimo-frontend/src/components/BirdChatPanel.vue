<script setup>
import { nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import { Bird, LoaderCircle, MessageCircle, Send, Trash2, X } from 'lucide-vue-next'
import { api } from '../api.js'

const open = ref(false)
const question = ref('')
const sending = ref(false)
const error = ref('')
const messages = ref([])
const context = ref({ commonName: '', scientificName: '' })
const messageList = ref(null)

const examples = ['介绍一下喜鹊', '夜鹭一般住在哪里', '麻雀吃什么', '如何区分白鹭和苍鹭']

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

onMounted(() => window.addEventListener('ai-birds:ask', receiveAsk))
onBeforeUnmount(() => window.removeEventListener('ai-birds:ask', receiveAsk))
</script>

<template>
  <button v-if="!open" class="bird-chat-fab" type="button" @click="open = true">
    <MessageCircle :size="19" />
    问问恋恋
  </button>

  <section v-else class="bird-chat-panel" aria-label="鸟类知识问答">
    <header>
      <div>
        <span><Bird :size="17" /></span>
        <div><strong>问问恋恋</strong><small>本地鸟类知识问答</small></div>
      </div>
      <div class="bird-chat-actions">
        <button type="button" title="清空对话" @click="clearConversation"><Trash2 :size="15" /></button>
        <button type="button" aria-label="关闭对话" @click="open = false"><X :size="17" /></button>
      </div>
    </header>

    <div ref="messageList" class="bird-chat-messages">
      <article v-if="!messages.length" class="bird-chat-welcome">
        <p>恋恋可以介绍鸟类、解释食性、栖息地和分类，也会记住你刚才问的那只鸟。</p>
        <div>
          <button v-for="example in examples" :key="example" type="button" @click="send(example)">{{ example }}</button>
        </div>
      </article>
      <article v-for="(item, index) in messages" :key="index" :class="['bird-chat-message', item.role]">
        <span>{{ item.role === 'user' ? '我' : '恋' }}</span>
        <div><p>{{ item.text }}</p><small v-if="item.meta">{{ item.meta }}</small></div>
      </article>
      <article v-if="sending" class="bird-chat-message assistant pending">
        <span>恋</span><div><LoaderCircle class="spin" :size="15" /> 正在思考，CPU 模式可能需要 10–40 秒…</div>
      </article>
    </div>

    <div v-if="context.commonName" class="bird-chat-context">
      当前话题：{{ context.commonName }}
      <button type="button" @click="context = { commonName: '', scientificName: '' }">×</button>
    </div>
    <p v-if="error" class="bird-chat-error">{{ error }}</p>
    <form class="bird-chat-form" @submit.prevent="send()">
      <textarea v-model="question" maxlength="500" rows="2" placeholder="问问恋恋关于鸟类的事情…" @keydown.enter.exact.prevent="send()"></textarea>
      <button type="submit" :disabled="sending || !question.trim()"><Send :size="16" /></button>
    </form>
  </section>
</template>

<style scoped>
.bird-chat-fab { position: fixed; z-index: 1800; right: 24px; bottom: 24px; display: inline-flex; align-items: center; gap: 7px; min-height: 44px; padding: 0 16px; border: 1px solid #9db7a5; border-radius: 24px; background: var(--forest); color: #fff; box-shadow: 0 12px 30px rgba(8,30,18,.24); font-size: 12px; font-weight: 700; cursor: pointer; }
.bird-chat-panel { position: fixed; z-index: 1800; right: 24px; bottom: 24px; width: min(390px, calc(100vw - 32px)); height: min(590px, calc(100vh - 48px)); display: grid; grid-template-rows: auto minmax(0, 1fr) auto auto auto; border: 1px solid #cfdcd3; background: #f8faf8; box-shadow: 0 24px 70px rgba(8,30,18,.28); }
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
.bird-chat-welcome > div { display: flex; flex-wrap: wrap; gap: 5px; margin-top: 10px; }
.bird-chat-welcome button { padding: 5px 7px; border: 1px solid #cfdbd2; background: #f4f8f5; color: #486453; font-size: 8px; cursor: pointer; }
.bird-chat-message { display: grid; grid-template-columns: 25px minmax(0, 1fr); gap: 7px; align-items: start; margin-bottom: 10px; }
.bird-chat-message > span { width: 25px; height: 25px; display: grid; place-items: center; border-radius: 50%; background: #e3eee7; color: var(--forest); font-size: 9px; font-weight: 700; }
.bird-chat-message.user > span { background: #edf0ed; color: #617166; }
.bird-chat-message > div { padding: 9px 10px; background: #fff; border: 1px solid #dce5df; color: #42584b; font-size: 10px; line-height: 1.7; }
.bird-chat-message.user > div { background: #edf4ef; }
.bird-chat-message p { margin: 0; white-space: pre-wrap; }
.bird-chat-message small { display: block; margin-top: 4px; color: #96a199; font-size: 7px; }
.bird-chat-message.pending > div { display: flex; align-items: center; gap: 6px; color: #788a7f; }
.bird-chat-context { display: flex; align-items: center; gap: 6px; padding: 7px 13px; border-top: 1px solid #e0e7e2; background: #f2f7f3; color: #5a7061; font-size: 8px; }
.bird-chat-context button { margin-left: auto; border: 0; background: transparent; color: #849188; cursor: pointer; }
.bird-chat-error { margin: 0; padding: 8px 13px; background: #fff0ed; color: #a84e3e; font-size: 9px; }
.bird-chat-form { display: grid; grid-template-columns: minmax(0, 1fr) 38px; gap: 7px; padding: 10px; border-top: 1px solid #dce5df; background: #fff; }
.bird-chat-form textarea { min-height: 54px; resize: none; padding: 8px 9px; border: 1px solid #cfdbd2; background: #fbfcfb; font: inherit; font-size: 10px; }
.bird-chat-form button { border: 0; background: var(--forest); color: #fff; cursor: pointer; }
.bird-chat-form button:disabled { opacity: .45; cursor: wait; }
@media (max-width: 560px) {
  .bird-chat-fab { right: 14px; bottom: 14px; }
  .bird-chat-panel { right: 8px; bottom: 8px; width: calc(100vw - 16px); height: calc(100vh - 88px); }
}
</style>
