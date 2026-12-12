<script setup>
import { computed, onMounted, ref } from 'vue'
import { ArrowLeft, ArrowRight, CalendarDays, LoaderCircle, MapPin, MessageSquare, NotebookPen, Plus, Send } from 'lucide-vue-next'
import EmptyState from '../components/EmptyState.vue'
import CommentImageButton from '../components/CommentImageButton.vue'
import { api } from '../api.js'
import { useSessionStore } from '../stores/session.js'

const props = defineProps({
  embedded: { type: Boolean, default: false },
  mine: { type: Boolean, default: false },
  compose: { type: Boolean, default: false }
})
const session = useSessionStore()
const entries = ref([])
const page = ref(1)
const totalPages = ref(1)
const loading = ref(true)
const submitting = ref(false)
const showForm = ref(false)
const error = ref('')
const notice = ref('')
const form = ref({ title: '', birdName: '', location: '', content: '' })
const threads = ref({})
const canGoBack = computed(() => page.value > 1)
const canGoNext = computed(() => page.value < totalPages.value)

function thread(id) {
  if (!threads.value[id]) {
    threads.value[id] = {
      open: false, loading: false, items: [], total: 0,
      draft: '', replyTo: null, sending: false, error: '', image: ''
    }
  }
  return threads.value[id]
}

function commentCount(entry) {
  const state = thread(entry.id)
  return Number(entry.commentCount ?? entry.comment_count ?? state.total ?? 0)
}

async function loadComments(id) {
  const state = thread(id)
  state.loading = true
  state.error = ''
  try {
    const result = await api.get(`/api/social/diary/${id}/comments`)
    state.items = result.comments || []
    state.total = Number(result.total) || 0
  } catch (loadError) {
    state.error = loadError.message || '评论加载失败'
  } finally {
    state.loading = false
  }
}

async function toggleComments(entry) {
  const state = thread(entry.id)
  state.open = !state.open
  if (state.open && !state.items.length) await loadComments(entry.id)
}

const canModerate = computed(() =>
  session.hasRole?.('ADMIN') || session.hasRole?.('SUPER_ADMIN') || session.hasPermission?.('social.comment.manage')
)

function canDeleteComment(comment) {
  return canModerate.value || comment.mine === true
}

async function removeComment(entry, comment) {
  if (!window.confirm('删除这条评论？删除后不可恢复。')) return
  const state = thread(entry.id)
  try {
    await api.delete(`/api/social/diary/comment/${comment.id}`)
    await loadComments(entry.id)
    entry.commentCount = Math.max(0, Number(entry.commentCount || 1) - 1)
    state.error = ''
  } catch (error) {
    state.error = error.message || '删除失败'
  }
}

function replyTo(entry, comment) {
  const state = thread(entry.id)
  state.replyTo = { id: comment.id, name: comment.nickname || comment.username || '同行者' }
}

function cancelReply(entry) {
  thread(entry.id).replyTo = null
}

async function sendComment(entry) {
  if (!session.user) {
    session.openAuth('login')
    return
  }
  const state = thread(entry.id)
  const content = state.draft.trim()
  if (!content || state.sending) return
  state.sending = true
  state.error = ''
  try {
    await api.post(`/api/social/diary/${entry.id}/comment`, {
      content,
      parentId: state.replyTo ? state.replyTo.id : null,
      imageUrl: state.image || null
    })
    state.draft = ''
    state.image = ''
    state.replyTo = null
    state.open = true
    await loadComments(entry.id)
    entry.commentCount = state.total
  } catch (sendError) {
    state.error = sendError?.status === 404
      ? '评论接口未就绪：后端像是还在跑旧版本，重启后端服务后再试。'
      : (sendError.message || '发送失败')
  } finally {
    state.sending = false
  }
}

function initial(name) {
  return (name || '观').slice(0, 1)
}

function field(item, camel, snake) {
  return item[camel] ?? item[snake] ?? ''
}

async function loadEntries(targetPage = page.value) {
  loading.value = true
  error.value = ''
  try {
    const endpoint = props.mine ? '/api/social/my-diaries' : '/api/social/diaries'
    const result = await api.get(`${endpoint}?page=${targetPage}`)
    entries.value = result.diaries || []
    page.value = result.page || targetPage
    totalPages.value = Math.max(1, result.totalPages || 1)
  } catch (loadError) {
    error.value = loadError.message
  } finally {
    loading.value = false
  }
}

onMounted(() => loadEntries(1))

async function submitDiary() {
  if (!session.user) {
    session.openAuth('login')
    return
  }
  submitting.value = true
  error.value = ''
  notice.value = ''
  try {
    const result = await api.post('/api/social/diary', form.value)
    notice.value = result.message || '日记已发布。'
    form.value = { title: '', birdName: '', location: '', content: '' }
    showForm.value = false
    await loadEntries(1)
  } catch (submitError) {
    error.value = submitError.message
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <section v-if="!embedded" class="page-banner diary-banner">
    <div class="page-width banner-content"><p class="eyebrow">FIELD JOURNAL / 02</p><h1>观鸟日记</h1><p>记录时间、地点与细节，让短暂相遇成为长期观察。</p></div>
  </section>
  <section class="page-width content-section diary-layout" :class="{ 'is-embedded': embedded }">
    <div class="diary-main">
      <div class="section-heading-row diary-heading">
        <div>
          <p class="eyebrow">{{ mine ? 'MY FIELD JOURNAL' : 'COMMUNITY JOURNAL' }}</p>
          <h2>{{ mine ? '我写过的日记' : '最近的观察' }}</h2>
          <p class="section-subtitle">{{ mine ? '你发布的每一篇观察记录都会留在这里' : '来自观鸟同行者的现场记录' }}</p>
        </div>
        <button v-if="compose" class="button button-primary" type="button" @click="session.user ? showForm = !showForm : session.openAuth('login')"><Plus :size="17" /> 写一篇日记</button>
      </div>

      <form v-if="compose && showForm" class="journal-form" @submit.prevent="submitDiary">
        <div class="form-grid">
          <label>标题<input v-model="form.title" maxlength="128" required placeholder="给这次观察起个标题" /></label>
          <label>观察鸟种<input v-model="form.birdName" maxlength="64" placeholder="例如：夜鹭" /></label>
          <label>观察地点<input v-model="form.location" maxlength="64" placeholder="公园、河岸或保护区" /></label>
        </div>
        <label>观察笔记<textarea v-model="form.content" maxlength="2000" rows="4" placeholder="天气、行为、环境变化……"></textarea></label>
        <div class="form-footer"><p v-if="error" class="form-message is-error" role="alert">{{ error }}</p><span class="char-count">{{ form.content.length }} / 2000</span><button class="button button-primary" type="submit" :disabled="submitting"><LoaderCircle v-if="submitting" class="spin" :size="16" /><Send v-else :size="16" /> 发布日记</button></div>
      </form>

      <p v-if="notice" class="inline-notice" role="status">{{ notice }}</p>
      <p v-if="error && !showForm" class="form-message is-error" role="alert">{{ error }}</p>
      <div v-if="loading" class="loading-state"><LoaderCircle class="spin" :size="21" /> 正在载入日记…</div>
      <div v-else-if="!entries.length" class="journal-empty">
        <EmptyState
          :title="mine ? '还没有写过日记' : '还没有公开日记'"
          :detail="mine ? '点右上角「写一篇日记」，把这次观察留下来。' : '登录后记录一次观察，和大家分享你的发现。'"
        />
      </div>
      <article v-for="entry in entries" v-else :key="entry.id" class="journal-entry">
        <div class="entry-date"><CalendarDays :size="17" /><span>{{ new Date(field(entry, 'createdAt', 'created_at')).toLocaleDateString('zh-CN', { year: 'numeric', month: 'short', day: 'numeric' }) }}</span></div>
        <div class="entry-body">
          <div class="entry-meta"><span>{{ field(entry, 'nickname', 'nickname') || field(entry, 'username', 'username') }}</span><span v-if="field(entry, 'birdName', 'bird_name')" class="entry-bird">{{ field(entry, 'birdName', 'bird_name') }}</span></div>
          <h3>{{ entry.title }}</h3>
          <p class="entry-text">{{ entry.content || '这位观察者暂未添加笔记内容。' }}</p>
          <div v-if="field(entry, 'location', 'location')" class="entry-location"><MapPin :size="15" /> {{ field(entry, 'location', 'location') }}</div>

          <div class="entry-actions">
            <button type="button" class="entry-comment-toggle" :aria-expanded="thread(entry.id).open" @click="toggleComments(entry)">
              <MessageSquare :size="15" /> 评论 {{ commentCount(entry) }}
            </button>
          </div>

          <section v-if="thread(entry.id).open" class="entry-comments" :aria-label="`${entry.title} 的评论`">
            <div v-if="thread(entry.id).loading" class="comment-loading"><LoaderCircle class="spin" :size="15" /> 正在载入评论…</div>
            <ul v-else-if="thread(entry.id).items.length" class="comment-list">
              <li v-for="comment in thread(entry.id).items" :key="comment.id" class="comment">
                <span class="comment-avatar">{{ initial(comment.nickname || comment.username) }}</span>
                <div class="comment-main">
                  <p class="comment-head">
                    <strong>{{ comment.nickname || comment.username || '同行者' }}</strong>
                    <time>{{ new Date(comment.createdAt).toLocaleDateString('zh-CN', { month: 'short', day: 'numeric' }) }}</time>
                  </p>
                  <p class="comment-text">{{ comment.content }}</p>
                  <a
                    v-if="comment.imageUrl"
                    class="comment-photo"
                    :href="comment.imageUrl"
                    target="_blank"
                    rel="noopener"
                  >
                    <img :src="comment.imageUrl" alt="评论配图" loading="lazy" />
                  </a>
                  <div class="comment-tools">
                    <button type="button" @click="replyTo(entry, comment)">回复</button>
                    <button
                      v-if="canDeleteComment(comment)"
                      type="button"
                      class="comment-delete"
                      @click="removeComment(entry, comment)"
                    >删除</button>
                  </div>
                  <ul v-if="comment.children && comment.children.length" class="comment-children">
                    <li v-for="child in comment.children" :key="child.id" class="comment is-child">
                      <span class="comment-avatar">{{ initial(child.nickname || child.username) }}</span>
                      <div class="comment-main">
                        <p class="comment-head">
                          <strong>{{ child.nickname || child.username || '同行者' }}</strong>
                          <span v-if="child.replyToName" class="comment-replyto">回复 @{{ child.replyToName }}</span>
                          <time>{{ new Date(child.createdAt).toLocaleDateString('zh-CN', { month: 'short', day: 'numeric' }) }}</time>
                        </p>
                        <p class="comment-text">{{ child.content }}</p>
                        <a
                          v-if="child.imageUrl"
                          class="comment-photo"
                          :href="child.imageUrl"
                          target="_blank"
                          rel="noopener"
                        >
                          <img :src="child.imageUrl" alt="评论配图" loading="lazy" />
                        </a>
                        <div class="comment-tools">
                          <button type="button" @click="replyTo(entry, child)">回复</button>
                          <button
                            v-if="canDeleteComment(child)"
                            type="button"
                            class="comment-delete"
                            @click="removeComment(entry, child)"
                          >删除</button>
                        </div>
                      </div>
                    </li>
                  </ul>
                </div>
              </li>
            </ul>
            <p v-else class="comment-empty">还没有人说话，来开个头吧。</p>

            <form v-if="session.user" class="comment-compose" @submit.prevent="sendComment(entry)">
              <textarea v-model="thread(entry.id).draft" rows="2" maxlength="500" :placeholder="thread(entry.id).replyTo ? `回复 @${thread(entry.id).replyTo.name}…` : '说点什么，和同行者聊聊…'"></textarea>
              <div class="comment-compose__foot">
                <CommentImageButton v-model="thread(entry.id).image" />
                <span v-if="thread(entry.id).replyTo" class="comment-compose__hint">回复 @{{ thread(entry.id).replyTo.name }}<button type="button" @click="cancelReply(entry)">取消</button></span>
                <span v-else class="comment-compose__hint">{{ thread(entry.id).draft.length }} / 500</span>
                <button class="button button-primary button-small" type="submit" :disabled="thread(entry.id).sending || !thread(entry.id).draft.trim()">
                  <LoaderCircle v-if="thread(entry.id).sending" class="spin" :size="14" /><Send v-else :size="14" /> 发表
                </button>
              </div>
              <p v-if="thread(entry.id).error" class="form-message is-error" role="alert">{{ thread(entry.id).error }}</p>
            </form>
            <p v-else class="comment-guest">
              登录后可以和作者、同行者一起讨论。
              <button type="button" class="text-link" @click="session.openAuth('login')">去登录</button>
            </p>
          </section>
        </div>
      </article>

      <div v-if="!loading && totalPages > 1" class="pagination-bar">
        <button class="icon-button" type="button" :disabled="!canGoBack" aria-label="上一页" @click="loadEntries(page - 1)"><ArrowLeft :size="18" /></button>
        <span>第 {{ page }} / {{ totalPages }} 页</span>
        <button class="icon-button" type="button" :disabled="!canGoNext" aria-label="下一页" @click="loadEntries(page + 1)"><ArrowRight :size="18" /></button>
      </div>
    </div>

    <aside v-if="!embedded" class="journal-aside">
      <span class="aside-icon"><NotebookPen :size="21" /></span>
      <p class="eyebrow">KEEP A FIELD NOTE</p>
      <h2>好的观察，始于耐心。</h2>
      <p>记下日期、地点和行为线索。长期积累的记录，能帮助我们理解鸟类如何使用身边的栖息地。</p>
      <div class="aside-divider"></div>
      <a href="/html/Protection-Action/Publicize/tech-monitoring.html">了解科学监测 <ArrowRight :size="15" /></a>
    </aside>
  </section>
</template>

<style scoped>
.journal-empty {
  padding: 34px 20px;
  border: 1px dashed #d3ded6;
  border-radius: var(--radius-lg, 16px);
  background: rgba(255, 253, 246, .66);
}
.diary-layout.is-embedded { grid-template-columns: minmax(0, 1fr); }

.entry-actions { margin-top: 14px; display: flex; gap: 10px; }
.entry-comment-toggle {
  display: inline-flex; align-items: center; gap: 6px;
  min-height: 30px; padding: 0 12px;
  border: 1px solid #d8e2da; border-radius: 999px;
  background: #fff; color: #375c47; font-size: 12px; cursor: pointer;
  transition: border-color .18s ease, background .18s ease;
}
.entry-comment-toggle:hover { border-color: #a9c3b4; background: #f4faf6; }

.entry-comments {
  margin-top: 14px; padding: 14px 16px 16px;
  border: 1px solid #e2eae4; border-radius: 14px; background: #fbfdfb;
}
.comment-loading { display: flex; align-items: center; gap: 8px; color: #6f8478; font-size: 12px; }
.comment-list { display: grid; gap: 14px; margin: 0; padding: 0; list-style: none; }
.comment { display: flex; gap: 10px; }
.comment.is-child { margin-top: 10px; }
.comment-avatar {
  flex: none; width: 30px; height: 30px; border-radius: 50%;
  display: grid; place-items: center;
  background: #e5f1e8; color: #2f6b45; font-size: 12px; font-weight: 700;
}
.comment-main { min-width: 0; flex: 1; }
.comment-head { display: flex; align-items: center; gap: 8px; margin: 0 0 4px; font-size: 12px; }
.comment-head strong { color: #22402f; font-weight: 700; }
.comment-head time { color: #93a79a; font-size: 11px; }
.comment-replyto { color: #6f8478; font-size: 11px; }
.comment-text { margin: 0; color: #3b5245; font-size: 12.5px; line-height: 1.75; white-space: pre-wrap; word-break: break-word; }
.comment-tools { margin-top: 4px; }
.comment-tools button { padding: 0; border: 0; background: none; color: #6f8a7a; font-size: 11px; cursor: pointer; }
.comment-tools button:hover { color: #1e6a4a; }
.comment-children { margin: 10px 0 0; padding: 10px 0 0 12px; border-top: 1px dashed #e3ebe5; list-style: none; }
.comment-empty { margin: 0; padding: 4px 0 10px; color: #8a9c91; font-size: 12px; }
.comment-compose { margin-top: 12px; padding-top: 12px; border-top: 1px dashed #e3ebe5; }
.comment-compose textarea {
  width: 100%; min-height: 58px; padding: 9px 11px;
  border: 1px solid #d7e2d9; border-radius: 10px; background: #fff;
  color: #22392c; font-size: 12.5px; line-height: 1.7; resize: vertical;
}
.comment-compose textarea:focus { outline: none; border-color: #1e6a4a; box-shadow: 0 0 0 3px rgba(30, 106, 74, .12); }
.comment-compose__foot { margin-top: 8px; display: flex; align-items: center; gap: 10px; }
.comment-compose__hint { margin-left: auto; }
.comment-delete { color: #b4472f; }
.comment-delete:hover { text-decoration: underline; }
.comment-photo { display: inline-block; margin: 8px 0 2px; max-width: 100%; }
.comment-photo img {
  max-width: 240px;
  max-height: 240px;
  width: auto;
  border-radius: 10px;
  border: 1px solid var(--line, rgba(20, 40, 32, .12));
}
.comment-compose__hint { color: #8a9c91; font-size: 11px; }
.comment-compose__hint button { margin-left: 6px; border: 0; background: none; color: #1e6a4a; cursor: pointer; font-size: 11px; text-decoration: underline; }
.comment-guest { margin: 12px 0 0; padding-top: 12px; border-top: 1px dashed #e3ebe5; color: #71867a; font-size: 12px; }
.comment-guest .text-link { margin-left: 4px; border: 0; background: none; color: #1e6a4a; font-weight: 700; cursor: pointer; }
.diary-heading { align-items: flex-start; flex-wrap: wrap; row-gap: 10px; }
</style>
