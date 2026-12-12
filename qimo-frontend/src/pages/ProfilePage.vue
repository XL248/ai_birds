<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { ArrowRight, Award, Bird, CalendarDays, Heart, Images, LoaderCircle, LockKeyhole, NotebookPen, RefreshCw, Save, Trash2, Upload, UserRound, X, MessageSquare } from 'lucide-vue-next'
import { RouterLink, useRouter } from 'vue-router'
import MySubmissions from '../components/MySubmissions.vue'
import MyComments from '../components/MyComments.vue'
import DiaryPage from './DiaryPage.vue'
import EmptyState from '../components/EmptyState.vue'
import { api } from '../api.js'
import { useSessionStore } from '../stores/session.js'

const session = useSessionStore()
const router = useRouter()
const filmVideo = ref(null)
const showFilm = ref(true)
let filmFallbackTimer = null

function lockScroll(locked) {
  if (typeof document === 'undefined') return
  document.body.style.overflow = locked ? 'hidden' : ''
}

/**
 * 让入场影像在加载元数据后立刻解码出第一帧并开始播放。
 * 自动播放被策略拦截时会停在黑屏，这里主动 play 一次兜底。
 */
function primeFilm() {
  const el = filmVideo.value
  if (!el) return
  el.play?.().catch(() => {
    /* 被拦截时保留首帧静默展示，用户点一下即可跳过 */
  })
}

function dismissFilm() {
  if (!showFilm.value) return
  showFilm.value = false
  lockScroll(false)
  if (filmFallbackTimer) {
    clearTimeout(filmFallbackTimer)
    filmFallbackTimer = null
  }
  const el = filmVideo.value
  if (el) {
    try { el.pause() } catch { /* 忽略 */ }
  }
}

function onFilmKeydown(event) {
  if (event.key === 'Escape') dismissFilm()
}

const loading = ref(true)
const saving = ref(false)
const changingPassword = ref(false)
const error = ref('')
const success = ref('')
const activeTab = ref('observations')
const profile = ref({ username: '', nickname: '', bio: '', createdAt: '' })
const observations = ref([])
const observationSpeciesCount = ref(0)
const observationSessions = ref([])
const showSessionForm = ref(false)
const sessionSaving = ref(false)
const sessionError = ref('')
const sessionForm = ref({
  startedAt: todayValue(),
  location: '',
  weather: '',
  notes: ''
})
const favorites = ref([])
const achievements = ref([])
const passwordForm = ref({ oldPassword: '', newPassword: '', confirm: '' })
const activeRecords = computed(() => activeTab.value === 'observations'
  ? observations.value
  : activeTab.value === 'favorites' ? favorites.value : achievements.value)

function value(item, camel, snake) {
  return item?.[camel] ?? item?.[snake] ?? ''
}

async function loadProfile() {
  if (!session.user) {
    loading.value = false
    return
  }
  loading.value = true
  error.value = ''
  try {
    const [profileResult, observationResult, sessionResult, favoriteResult, achievementResult] = await Promise.all([
      api.get('/api/user/profile'),
      api.get('/api/social/observations'),
      api.get('/api/social/sessions'),
      api.get('/api/social/favorites'),
      api.get('/api/social/achievements')
    ])
    const data = profileResult.profile || {}
    profile.value = {
      username: value(data, 'username', 'username'),
      nickname: value(data, 'nickname', 'nickname') || '',
      bio: value(data, 'bio', 'bio') || '',
      avatar: value(data, 'avatar', 'avatar') || '',
      createdAt: value(data, 'createdAt', 'created_at')
    }
    observations.value = observationResult.observations || []
    observationSpeciesCount.value = Number(observationResult.speciesCount) || 0
    observationSessions.value = sessionResult.sessions || []
    favorites.value = favoriteResult.birds || []
    achievements.value = achievementResult.badges || []
  } catch (loadError) {
    error.value = loadError.message
  } finally {
    loading.value = false
  }
}

async function createObservationSession() {
  sessionSaving.value = true
  sessionError.value = ''
  try {
    const result = await api.post('/api/social/session', sessionForm.value)
    const id = result.session?.id
    sessionForm.value = {
      startedAt: todayValue(),
      location: '',
      weather: '',
      notes: ''
    }
    showSessionForm.value = false
    if (id) router.push({ path: '/birds', query: { session: id } })
  } catch (error) {
    sessionError.value = error.message || '观鸟清单创建失败。'
  } finally {
    sessionSaving.value = false
  }
}

function todayValue() {
  const now = new Date()
  now.setMinutes(now.getMinutes() - now.getTimezoneOffset())
  return now.toISOString().slice(0, 10)
}

onMounted(async () => {
  lockScroll(true)
  window.addEventListener('keydown', onFilmKeydown)
  // 兜底：影像若加载失败或迟迟不结束，8 秒后自动收场
  filmFallbackTimer = setTimeout(dismissFilm, 8000)
  if (!session.ready) await session.restore()
  await loadProfile()
})

onBeforeUnmount(() => {
  window.removeEventListener('keydown', onFilmKeydown)
  if (filmFallbackTimer) clearTimeout(filmFallbackTimer)
  lockScroll(false)
})

async function saveProfile() {
  saving.value = true
  error.value = ''
  success.value = ''
  try {
    const result = await api.put('/api/user/profile', { nickname: profile.value.nickname, bio: profile.value.bio })
    success.value = result.message || '资料已保存。'
  } catch (saveError) {
    error.value = saveError.message
  } finally {
    saving.value = false
  }
}

/* ---------------- 头像 ---------------- */
const avatarInput = ref(null)
const avatarBusy = ref(false)

const avatarUrl = computed(() => profile.value.avatar || '')
const avatarChar = computed(() => (profile.value.nickname || profile.value.username || 'W').slice(0, 1).toUpperCase())

async function onAvatarPicked(event) {
  const file = event.target.files?.[0]
  if (!file) return
  error.value = ''
  success.value = ''
  if (file.size > 10 * 1024 * 1024) {
    error.value = '图片不能超过 10 MB。'
    event.target.value = ''
    return
  }
  avatarBusy.value = true
  try {
    const form = new FormData()
    form.append('file', file)
    const uploaded = await api.upload('/api/media/avatar', form)
    const url = uploaded.url || uploaded.imageUrl || ''
    if (!url) throw new Error('上传失败，请重试。')
    const result = await api.put('/api/user/avatar', { avatar: url })
    profile.value.avatar = result.avatar || url
    await session.restore()
    success.value = '头像已更新。'
  } catch (uploadError) {
    error.value = uploadError.message || '头像上传失败。'
  } finally {
    avatarBusy.value = false
    if (avatarInput.value) avatarInput.value.value = ''
  }
}

async function removeAvatar() {
  error.value = ''
  success.value = ''
  avatarBusy.value = true
  try {
    const result = await api.put('/api/user/avatar', { avatar: '' })
    profile.value.avatar = result.avatar || ''
    await session.restore()
    success.value = '已恢复默认头像。'
  } catch (removeError) {
    error.value = removeError.message || '操作失败。'
  } finally {
    avatarBusy.value = false
  }
}

async function changePassword() {
  error.value = ''
  success.value = ''
  if (passwordForm.value.newPassword !== passwordForm.value.confirm) {
    error.value = '两次输入的新密码不一致。'
    return
  }
  changingPassword.value = true
  try {
    const result = await api.put('/api/user/password', { oldPassword: passwordForm.value.oldPassword, newPassword: passwordForm.value.newPassword })
    success.value = result.message || '密码已更新。'
    passwordForm.value = { oldPassword: '', newPassword: '', confirm: '' }
    session.clearSession()
    session.openAuth('login')
  } catch (passwordError) {
    error.value = passwordError.message
  } finally {
    changingPassword.value = false
  }
}
</script>

<template>
  <section class="page-banner profile-banner"><div class="page-width banner-content"><p class="eyebrow">YOUR FIELD PROFILE</p><h1>我的观鸟档案</h1><p>查看个人资料、观察记录与已收藏的鸟类。</p></div></section>
  <section class="page-width content-section profile-page">
    <div v-if="!session.ready || loading" class="loading-state"><LoaderCircle class="spin" :size="21" /> 正在载入档案…</div>
    <div v-else-if="!session.user" class="sign-in-panel"><span class="profile-icon"><UserRound :size="23" /></span><p class="eyebrow">PERSONAL FIELD NOTES</p><h2>登录后查看你的观鸟档案</h2><p>你的观察记录、收藏和成就会汇总在这里。</p><button class="button button-primary" type="button" @click="session.openAuth('login')">登录账号</button></div>
    <template v-else>
      <p v-if="error" class="form-message is-error" role="alert">{{ error }}</p>
      <p v-if="success" class="inline-notice" role="status">{{ success }}</p>
      <div class="profile-overview">
        <section class="profile-identity">
          <span class="profile-avatar" :class="{ 'has-photo': avatarUrl }" :style="avatarUrl ? { backgroundImage: `url(${avatarUrl})` } : {}">{{ avatarUrl ? '' : avatarChar }}</span>
          <p class="eyebrow">OBSERVER</p>
          <h2>{{ profile.nickname || profile.username }}</h2>
          <span class="profile-handle">@{{ profile.username }}</span>
          <p class="profile-bio">{{ profile.bio || '还没有填写个人简介。' }}</p>
          <div v-if="profile.createdAt" class="profile-since"><CalendarDays :size="15" /> 加入于 {{ new Date(profile.createdAt).toLocaleDateString('zh-CN') }}</div>
        </section>
        <section class="profile-stats" aria-label="观察统计">
          <div><span><Bird :size="17" /> 已观察</span><strong>{{ observationSpeciesCount }}</strong><small>种鸟类</small></div>
          <div><span><Heart :size="17" /> 已收藏</span><strong>{{ favorites.length }}</strong><small>个物种</small></div>
          <div><span><Award :size="17" /> 已获得</span><strong>{{ achievements.length }}</strong><small>枚徽章</small></div>
        </section>
      </div>

      <div class="profile-columns">
        <section class="profile-records">
          <div class="profile-tabs" role="tablist" aria-label="档案记录">
            <button type="button" role="tab" :aria-selected="activeTab === 'observations'" :class="{ selected: activeTab === 'observations' }" @click="activeTab = 'observations'"><Bird :size="16" /> 观察记录</button>
            <button type="button" role="tab" :aria-selected="activeTab === 'favorites'" :class="{ selected: activeTab === 'favorites' }" @click="activeTab = 'favorites'"><Heart :size="16" /> 收藏</button>
            <button type="button" role="tab" :aria-selected="activeTab === 'achievements'" :class="{ selected: activeTab === 'achievements' }" @click="activeTab = 'achievements'"><Award :size="16" /> 成就</button>
            <button type="button" role="tab" :aria-selected="activeTab === 'diary'" :class="{ selected: activeTab === 'diary' }" @click="activeTab = 'diary'"><NotebookPen :size="16" /> 我的日记</button>
            <button type="button" role="tab" :aria-selected="activeTab === 'photos'" :class="{ selected: activeTab === 'photos' }" @click="activeTab = 'photos'"><Images :size="16" /> 我的投稿</button>
            <button type="button" role="tab" :aria-selected="activeTab === 'comments'" :class="{ selected: activeTab === 'comments' }" @click="activeTab = 'comments'"><MessageSquare :size="16" /> 我的评论</button>
          </div>
          <div v-if="activeTab === 'observations'" class="session-toolbar">
            <div><strong>观鸟清单</strong><small>一次出行可连续记录多个鸟种</small></div>
            <button class="button button-small button-primary" type="button" @click="showSessionForm = !showSessionForm"><NotebookPen :size="14" />开始观鸟清单</button>
          </div>
          <form v-if="activeTab === 'observations' && showSessionForm" class="session-form" @submit.prevent="createObservationSession">
            <div class="form-grid">
              <label>日期<input v-model="sessionForm.startedAt" type="date" :max="todayValue()" required /></label>
              <label>地点<input v-model="sessionForm.location" maxlength="128" placeholder="湿地公园或观察路线" /></label>
              <label>天气<input v-model="sessionForm.weather" maxlength="64" placeholder="晴、多云、雨后……" /></label>
            </div>
            <label>备注<input v-model="sessionForm.notes" maxlength="500" placeholder="同行者、路线或观察目标" /></label>
            <p v-if="sessionError" class="form-message is-error">{{ sessionError }}</p>
            <div class="form-footer"><button class="button button-outline" type="button" @click="showSessionForm = false">取消</button><button class="button button-primary" type="submit" :disabled="sessionSaving"><LoaderCircle v-if="sessionSaving" class="spin" :size="15" /><Save v-else :size="15" />创建并开始</button></div>
          </form>
          <div v-if="activeTab === 'observations'" class="session-list">
            <article v-for="item in observationSessions.slice(0, 3)" :key="item.id" class="session-row">
              <span class="record-mark"><NotebookPen :size="16" /></span>
              <div><strong>{{ item.location || '未填写地点' }}</strong><small>{{ new Date(item.startedAt).toLocaleDateString('zh-CN') }} · {{ item.speciesCount }} 种 / {{ item.observationCount }} 次</small></div>
              <RouterLink :to="{ path: '/birds', query: { session: item.id } }">添加鸟种 <ArrowRight :size="14" /></RouterLink>
            </article>
            <p v-if="!observationSessions.length" class="session-empty">还没有进行中的观察清单；从右上角「开始一次观鸟」新建，会出现在这里。</p>
          </div>
          <DiaryPage v-if="activeTab === 'diary'" embedded mine compose />
          <MySubmissions v-if="activeTab === 'photos'" />
          <MyComments v-if="activeTab === 'comments'" />
          <div v-if="!['photos', 'diary', 'comments'].includes(activeTab)" class="profile-record-list">
            <EmptyState v-if="!activeRecords.length" :title="activeTab === 'observations' ? '还没有观察记录' : activeTab === 'favorites' ? '还没有收藏物种' : '还没有获得徽章'" detail="浏览鸟类图鉴，开始积累你的观察档案。" />
            <div v-for="item in activeRecords" :key="item.id || item.name || item.bird_name" class="profile-record">
              <span
                class="record-mark"
                :class="{ 'has-photo': activeTab === 'observations' && item.photoUrl }"
                :style="activeTab === 'observations' && item.photoUrl ? { backgroundImage: `url('${item.photoUrl}')` } : {}"
              ><Bird v-if="activeTab !== 'achievements' && !item.photoUrl" :size="17" /><Award v-if="activeTab === 'achievements'" :size="17" /></span>
              <div>
                <strong>{{ activeTab === 'achievements' ? item.name : value(item, 'birdName', 'bird_name') }}</strong>
                <small v-if="activeTab === 'achievements'">{{ value(item, 'earnedAt', 'earned_at') ? new Date(value(item, 'earnedAt', 'earned_at')).toLocaleDateString('zh-CN') : '已达成' }}</small>
                <small v-else-if="activeTab === 'observations'">{{ value(item, 'observedAt', 'observed_at') ? new Date(value(item, 'observedAt', 'observed_at')).toLocaleDateString('zh-CN') : '观察日期' }}<template v-if="value(item, 'location', 'location')"> · {{ value(item, 'location', 'location') }}</template><template v-if="item.quantity > 1"> · {{ item.quantity }} 只</template></small>
                <small v-else>{{ value(item, 'createdAt', 'created_at') ? new Date(value(item, 'createdAt', 'created_at')).toLocaleDateString('zh-CN') : '收藏记录' }}</small>
              </div>
            </div>
          </div>
        </section>

        <aside class="profile-edit-column">
          <details class="profile-settings-disclosure">
            <summary><UserRound :size="17" /> 账号与资料设置</summary>
            <div class="profile-settings-body">
              <form class="settings-section" @submit.prevent="saveProfile">
                <div class="settings-title"><UserRound :size="18" /><div><h2>个人资料</h2><p>更新你的公开昵称与简介</p></div></div>
                <div class="avatar-editor">
                  <span class="avatar-preview" :class="{ 'has-photo': avatarUrl }" :style="avatarUrl ? { backgroundImage: `url(${avatarUrl})` } : {}">{{ avatarUrl ? '' : avatarChar }}</span>
                  <div class="avatar-controls">
                    <button class="button button-small button-outline" type="button" :disabled="avatarBusy" @click="avatarInput?.click()">
                      <LoaderCircle v-if="avatarBusy" class="spin" :size="14" /><Upload v-else :size="14" /> {{ avatarUrl ? '更换头像' : '上传头像' }}
                    </button>
                    <button v-if="avatarUrl" class="button button-small button-outline" type="button" :disabled="avatarBusy" @click="removeAvatar"><Trash2 :size="14" /> 删除</button>
                    <small>支持 JPG / PNG，建议正方形，不超过 10 MB</small>
                  </div>
                  <input ref="avatarInput" type="file" accept="image/png,image/jpeg" hidden @change="onAvatarPicked" />
                </div>
                <label>昵称<input v-model="profile.nickname" maxlength="32" placeholder="输入昵称" /></label>
                <label>简介<textarea v-model="profile.bio" maxlength="500" rows="3" placeholder="分享你关注的自然主题"></textarea></label>
                <button class="button button-primary" type="submit" :disabled="saving"><LoaderCircle v-if="saving" class="spin" :size="16" /><Save v-else :size="16" /> 保存资料</button>
              </form>
              <form class="settings-section password-section" @submit.prevent="changePassword">
                <div class="settings-title"><LockKeyhole :size="18" /><div><h2>修改密码</h2><p>定期更新密码以保护账号</p></div></div>
                <label>当前密码<input v-model="passwordForm.oldPassword" type="password" autocomplete="current-password" required /></label>
                <label>新密码<input v-model="passwordForm.newPassword" type="password" autocomplete="new-password" minlength="6" required /></label>
                <label>确认新密码<input v-model="passwordForm.confirm" type="password" autocomplete="new-password" minlength="6" required /></label>
                <button class="button button-outline" type="submit" :disabled="changingPassword"><LoaderCircle v-if="changingPassword" class="spin" :size="16" /><RefreshCw v-else :size="16" /> 更新密码</button>
              </form>
            </div>
          </details>
        </aside>
      </div>
      <RouterLink class="profile-diary-link" :to="{ path: '/community', query: { tab: 'diary' } }"><NotebookPen :size="17" /> 前往社区日记 <ArrowRight :size="16" /></RouterLink>
    </template>
  </section>

  <Teleport to="body">
    <Transition name="film-fade">
      <div
        v-if="showFilm"
        class="film-overlay"
        role="dialog"
        aria-modal="true"
        aria-label="个人中心入场动画"
        @click="dismissFilm"
      >
        <video
          ref="filmVideo"
          class="film-overlay-video"
          src="/media/profile-intro.mp4"
          autoplay
          muted
          playsinline
          preload="auto"
          @loadedmetadata="primeFilm"
          @ended="dismissFilm"
          @error="dismissFilm"
        ></video>
        <div class="film-overlay-veil"></div>
        <div class="film-overlay-copy">
          <p class="film-overlay-eyebrow">WELCOME BACK, OBSERVER</p>
          <h2>欢迎回到这片林子</h2>
          <p>你的档案正在展开</p>
        </div>
        <span class="film-overlay-corner tl"></span>
        <span class="film-overlay-corner tr"></span>
        <span class="film-overlay-corner bl"></span>
        <span class="film-overlay-corner br"></span>
        <button class="film-skip" type="button" @click.stop="dismissFilm">
          跳过 <X :size="15" />
        </button>
      </div>
    </Transition>
  </Teleport>
</template>

<style scoped>

.session-empty { margin: 0; padding: 14px 16px; border: 1px dashed rgba(30, 106, 74, .2); border-radius: 10px; color: #7d8d83; font-size: 12.5px; line-height: 1.7; }

.avatar-editor {
  display: flex;
  align-items: flex-start;
  gap: 14px;
  padding: 14px;
  border: 1px dashed var(--line, rgba(20, 40, 30, .18));
  border-radius: 14px;
  margin-bottom: 6px;
}

.avatar-preview {
  width: 64px;
  height: 64px;
  flex: 0 0 auto;
  display: grid;
  place-items: center;
  border-radius: 50%;
  background: rgba(214, 236, 221, .75);
  color: var(--green-700, #1f6b45);
  font-weight: 800;
  font-size: 22px;
  background-size: cover;
  background-position: center;
  box-shadow: inset 0 0 0 2px rgba(255, 255, 255, .9);
}

.avatar-preview.has-photo {
  background-color: transparent;
}

.avatar-controls {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}

.avatar-controls small {
  flex-basis: 100%;
  color: var(--muted, #6b7d71);
  font-size: 12px;
  line-height: 1.5;
}

.profile-avatar.has-photo {
  background-size: cover;
  background-position: center;
  color: transparent;
}
</style>
