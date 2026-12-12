<script setup>
/**
 * 我的评论：鸟类图鉴的「观察交流」+ 社区日记评论，按模块分组。
 * 只显示本人发的评论；编辑/删除走 /api/social/comment/{id}（日记走 /diary/comment/{id}）。
 */
import { computed, onMounted, ref } from 'vue'
import { LoaderCircle, MessageSquare, Pencil, Trash2 } from 'lucide-vue-next'
import { api } from '../api.js'

const loading = ref(true)
const error = ref('')
const notice = ref('')
const birds = ref([])
const diaries = ref([])
const editing = ref(null) // { kind: 'bird'|'diary', id, draft }
const saving = ref(false)
const removing = ref(null)

const groups = computed(() => [
  {
    key: 'bird',
    title: '鸟类图鉴 · 观察交流',
    hint: '你在物种详情里留下的观察与讨论',
    items: birds.value,
    empty: '还没有在图鉴里发过评论。'
  },
  {
    key: 'diary',
    title: '社区 · 观鸟日记',
    hint: '你在别人或自己的日记下说过的话',
    items: diaries.value,
    empty: '还没有在社区日记下评论过。'
  }
])

async function load() {
  loading.value = true
  error.value = ''
  try {
    const result = await api.get('/api/social/my-comments')
    birds.value = result.birds || []
    diaries.value = result.diaries || []
  } catch (loadError) {
    error.value = loadError.status === 404
      ? '我的评论接口未就绪，重启后端后再试。'
      : (loadError.message || '评论加载失败')
  } finally {
    loading.value = false
  }
}

function startEdit(kind, item) {
  notice.value = ''
  editing.value = { kind, id: item.id, draft: item.content || '' }
}

function cancelEdit() {
  editing.value = null
}

async function saveEdit() {
  if (!editing.value) return
  const { kind, id, draft } = editing.value
  const content = draft.trim()
  if (!content) return
  saving.value = true
  error.value = ''
  try {
    const path = kind === 'bird' ? `/api/social/comment/${id}` : `/api/social/diary/comment/${id}`
    await api.put(path, { content })
    const list = kind === 'bird' ? birds : diaries
    const row = list.value.find((item) => item.id === id)
    if (row) row.content = content
    notice.value = '评论已更新'
    editing.value = null
  } catch (saveError) {
    error.value = saveError.message || '保存失败'
  } finally {
    saving.value = false
  }
}

async function remove(kind, item) {
  if (removing.value) return
  if (!window.confirm('删除这条评论？删除后不可恢复。')) return
  removing.value = `${kind}-${item.id}`
  error.value = ''
  try {
    const path = kind === 'bird' ? `/api/social/comment/${item.id}` : `/api/social/diary/comment/${item.id}`
    await api.delete(path)
    if (kind === 'bird') birds.value = birds.value.filter((row) => row.id !== item.id)
    else diaries.value = diaries.value.filter((row) => row.id !== item.id)
    notice.value = '评论已删除'
  } catch (removeError) {
    error.value = removeError.message || '删除失败'
  } finally {
    removing.value = ''
  }
}

function stamp(value) {
  return value ? new Date(value).toLocaleString('zh-CN') : ''
}

onMounted(load)
</script>

<template>
  <div class="mycomments">
    <header class="mycomments__head">
      <div>
        <p class="eyebrow">MY COMMENTS</p>
        <h3>我的评论</h3>
        <p class="mycomments__hint">按模块汇总你发过的评论，可以就地修改或删除。</p>
      </div>
      <button type="button" class="button button-outline button-small" @click="load">
        <LoaderCircle v-if="loading" class="spin" :size="14" /><MessageSquare v-else :size="14" /> 刷新
      </button>
    </header>

    <p v-if="notice" class="mycomments__notice">{{ notice }}</p>
    <p v-if="error" class="form-message is-error" role="alert">{{ error }}</p>

    <section v-for="group in groups" :key="group.key" class="mycomments__group">
      <div class="mycomments__group-head">
        <strong>{{ group.title }}</strong>
        <span>{{ group.items.length }} 条</span>
      </div>
      <p class="mycomments__group-hint">{{ group.hint }}</p>

      <p v-if="!group.items.length" class="mycomments__empty">{{ group.empty }}</p>

      <ul v-else class="mycomments__list">
        <li v-for="item in group.items" :key="`${group.key}-${item.id}`" class="mycomments__item">
          <div class="mycomments__body">
            <p class="mycomments__context">
              <template v-if="group.key === 'bird'">物种 · {{ item.birdName }}</template>
              <template v-else>
                日记 · {{ item.diaryTitle }}
                <em v-if="item.parentId">（楼中楼回复）</em>
              </template>
            </p>

            <template v-if="editing && editing.kind === group.key && editing.id === item.id">
              <textarea v-model="editing.draft" rows="3" maxlength="500" class="mycomments__editor"></textarea>
              <div class="mycomments__edit-actions">
                <button type="button" class="button button-outline button-small" @click="cancelEdit">取消</button>
                <button
                  type="button"
                  class="button button-primary button-small"
                  :disabled="saving || !editing.draft.trim()"
                  @click="saveEdit"
                >
                  <LoaderCircle v-if="saving" class="spin" :size="13" /> 保存
                </button>
              </div>
            </template>

            <template v-else>
              <p class="mycomments__text">{{ item.content }}</p>
              <a v-if="item.imageUrl" class="mycomments__photo" :href="item.imageUrl" target="_blank" rel="noopener">
                <img :src="item.imageUrl" alt="评论配图" loading="lazy" />
              </a>
            </template>

            <p class="mycomments__meta">{{ stamp(item.createdAt) }}</p>
          </div>

          <div v-if="!editing || editing.kind !== group.key || editing.id !== item.id" class="mycomments__actions">
            <button type="button" class="icon-button" title="编辑" @click="startEdit(group.key, item)">
              <Pencil :size="14" />
            </button>
            <button
              type="button"
              class="icon-button danger"
              title="删除"
              :disabled="removing === `${group.key}-${item.id}`"
              @click="remove(group.key, item)"
            >
              <LoaderCircle v-if="removing === `${group.key}-${item.id}`" class="spin" :size="14" />
              <Trash2 v-else :size="14" />
            </button>
          </div>
        </li>
      </ul>
    </section>
  </div>
</template>

<style scoped>
.mycomments {
  display: grid;
  gap: 16px;
  padding: 4px 16px 20px;
}

.mycomments__head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 14px;
}
.mycomments__head h3 { margin: 2px 0 4px; font-size: 17px; color: var(--ink, #12211a); }
.mycomments__hint { margin: 0; color: var(--muted, #6d7d73); font-size: 12.5px; }
.eyebrow {
  margin: 0;
  font-size: 10px;
  font-weight: 700;
  letter-spacing: .22em;
  color: var(--gold, #b08a4a);
}

.mycomments__notice {
  margin: 0;
  padding: 7px 12px;
  border-radius: 9px;
  background: rgba(30, 106, 74, .1);
  color: #1e6a4a;
  font-size: 12.5px;
}

.mycomments__group {
  border: 1px solid var(--line, rgba(20, 40, 32, .12));
  border-radius: 14px;
  padding: 14px 16px 6px;
  background: #fff;
  box-shadow: 0 1px 2px rgba(18, 33, 26, .04);
}
.mycomments__group-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  padding-bottom: 6px;
  border-bottom: 1px solid var(--line, rgba(20, 40, 32, .08));
}
.mycomments__group-head strong { font-size: 14px; color: var(--ink, #12211a); }
.mycomments__group-head span { font-size: 11px; color: var(--muted, #6d7d73); }
.mycomments__group-hint { margin: 3px 0 8px; font-size: 11.5px; color: var(--muted, #6d7d73); }

.mycomments__empty {
  margin: 6px 0 14px;
  padding: 14px;
  border-radius: 10px;
  border: 1px dashed var(--line, rgba(20, 40, 32, .16));
  color: var(--muted, #6d7d73);
  font-size: 12px;
  text-align: center;
}

.mycomments__list { list-style: none; margin: 0; padding: 0; }
.mycomments__item {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  padding: 12px 0;
}
.mycomments__item + .mycomments__item {
  border-top: 1px solid var(--line, rgba(20, 40, 32, .1));
}
.mycomments__body { min-width: 0; flex: 1; }
.mycomments__context { margin: 0 0 4px; font-size: 11.5px; color: var(--brand, #1e6a4a); }
.mycomments__context em { color: var(--muted, #6d7d73); font-style: normal; }
.mycomments__text {
  margin: 0;
  font-size: 13px;
  line-height: 1.7;
  color: var(--ink, #12211a);
  white-space: pre-wrap;
  word-break: break-word;
}
.mycomments__photo { display: inline-block; margin-top: 7px; }
.mycomments__photo img {
  max-width: 220px;
  max-height: 180px;
  width: auto;
  border-radius: 10px;
  border: 1px solid var(--line, rgba(20, 40, 32, .12));
}
.mycomments__meta { margin: 6px 0 0; font-size: 11px; color: var(--muted, #8a978f); }

.mycomments__editor {
  width: 100%;
  margin-top: 4px;
  padding: 8px 10px;
  border-radius: 9px;
  border: 1px solid var(--line-strong, rgba(30, 106, 74, .28));
  font-size: 13px;
  resize: vertical;
}
.mycomments__edit-actions { display: flex; justify-content: flex-end; gap: 8px; margin-top: 7px; }

.mycomments__actions { display: flex; gap: 4px; flex: none; }
.mycomments__actions .danger { color: var(--danger-500, #b4472f); }

.spin { animation: mcSpin 1s linear infinite; }
@keyframes mcSpin { to { transform: rotate(360deg); } }
</style>
