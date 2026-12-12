<script setup>
import { computed, onMounted, ref } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import {
  ArrowRight,
  Bird,
  Building2,
  Check,
  ChevronRight,
  Flame,
  MapPin,
  Mountain,
  Sprout,
  Sunrise,
  Sunset,
  Target,
  Trees,
  Waves,
  X
} from 'lucide-vue-next'
import { api } from '../api.js'
import { useSessionStore } from '../stores/session.js'
import {
  CITIES,
  buildQuiz,
  readCity,
  saveCity,
  seasonHint,
  solarTerm,
  sunTimes
} from '../utils/wildlife.js'
import { cityProfile, expectCount } from '../utils/cityProfile.js'
import HabitatCanvas from '../components/HabitatCanvas.vue'

const session = useSessionStore()
const router = useRouter()

/* ---------------- 今日观鸟条 ---------------- */
const city = ref(readCity())
const cityId = ref(city.value.id)
const now = ref(new Date())

const term = computed(() => solarTerm(now.value.getTime()))
const sun = computed(() => sunTimes(now.value, city.value.lat, city.value.lon))
const season = computed(() => seasonHint(now.value.getMonth() + 1))
const cityInfo = computed(() => cityProfile(city.value.id))

function onCityChange() {
  city.value = saveCity(cityId.value)
  loadLocalActivity()
}

/* ---------------- 数据 ---------------- */
const birds = ref([])
const facets = ref({ habitats: [], residencies: [] })
const diaries = ref([])
const profile = ref(null)
const stats = ref({ total: 0, speciesCount: 0 })
const loading = ref(true)
const error = ref('')
const local = ref({ species: [], recordCount: 0, speciesCount: 0, spotCount: 0, windowDays: 7 })
const localLoading = ref(false)

const HABITATS = [
  {
    key: 'FOREST',
    label: '森林',
    name: '林间',
    desc: '层叠树冠间的鸣唱',
    image: '/image/qxd_senlin.jpeg',
    icon: Trees
  },
  {
    key: 'WETLAND',
    label: '湿地',
    name: '湿地',
    desc: '浅滩与芦苇的交响',
    image: '/image/qxd_shidi.png',
    icon: Waves
  },
  {
    key: 'CITY',
    label: '城市',
    name: '城郊',
    desc: '阳台与行道树的家',
    image: '/image/qxd_chengshi.jpeg',
    icon: Building2
  },
  {
    key: 'MOUNTAIN',
    label: '山地',
    name: '山地',
    desc: '稀薄空气里的飞行者',
    image: '/image/qxd_gaoshan.jpg',
    icon: Mountain
  },
  { key: 'LAKE', label: '湖泊', name: '湖泊', desc: '开阔水面上的浮游与潜行', image: '', icon: Waves },
  { key: 'RIVER', label: '河流', name: '溪流', desc: '沿水线来回的翠色身影', image: '', icon: Waves },
  { key: 'SHRUB', label: '灌丛', name: '灌丛', desc: '低矮枝叶间的藏身客', image: '', icon: Trees },
  { key: 'GRASSLAND', label: '草原', name: '草原', desc: '风一吹就露面的走禽', image: '/image/qxd_caoyuan.jpeg', icon: Mountain }
]

const habitatView = ref('cards')
const atlasOpen = ref(false)
const habitatCounts = computed(() => {
  const out = {}
  facets.value.habitats.forEach((row) => { out[row.key] = Number(row.count) || 0 })
  return out
})

/* 地图与卡片共用同一套「本城可期待」计数，避免同一块地两种数字 */
const habitatCardCounts = computed(() => {
  const out = {}
  habitatCards.value.forEach((item) => { out[item.key] = item.count })
  return out
})

const habitatCards = computed(() => {
  const used = new Set()
  return HABITATS.map((item) => {
    const matched = birds.value.filter((bird) => (bird.habitats || []).includes(item.label))
    // 代表物种不重复，优先有封面图的
    const rep = matched.find((bird) => bird.imageUrl && !used.has(bird.slug))
      || matched.find((bird) => !used.has(bird.slug))
      || matched[0]
    if (rep) used.add(rep.slug)
    // 计数优先用后端 facets（全量统计），再按城市栖息地权重换算成「可期待数量」
    const facet = facets.value.habitats.find((row) => row.key === item.key)
    const total = facet ? Number(facet.count) : matched.length
    const weight = cityInfo.value.habitats[item.key] ?? 0
    return {
      ...item,
      total,
      weight,
      count: expectCount(total, weight),
      repName: rep?.commonName || '',
      repSlug: rep?.slug || ''
    }
  })
})

const overview = computed(() => ({
  species: birds.value.length,
  orders: new Set(birds.value.map((bird) => bird.orderName).filter(Boolean)).size,
  families: new Set(birds.value.map((bird) => bird.familyName).filter(Boolean)).size
}))

/* ---------------- 识鸟小测 ---------------- */
const quiz = ref(null)
const picked = ref('')

function resetQuiz() {
  quiz.value = buildQuiz(birds.value)
  picked.value = ''
}

const quizCorrect = computed(() => Boolean(quiz.value) && picked.value === quiz.value.answer)

/* ---------------- 加载 ---------------- */
async function loadAll() {
  loading.value = true
  error.value = ''
  try {
    // 后端单页上限 60，分两页取回全部 87 个物种；facets 取第一页即可（全量统计）
    const [page1, diaryResult] = await Promise.all([
      api.get('/api/birds?page=1&size=60'),
      api.get('/api/social/diaries?page=1&size=3').catch(() => ({ diaries: [] }))
    ])
    let items = page1.items || []
    const totalPages = Number(page1.totalPages) || 1
    if (totalPages > 1) {
      const rest = await Promise.all(
        Array.from({ length: totalPages - 1 }, (_, index) =>
          api.get(`/api/birds?page=${index + 2}&size=60`).catch(() => ({ items: [] })))
      )
      rest.forEach((row) => {
        items = items.concat(row.items || [])
      })
    }
    birds.value = items
    facets.value = {
      habitats: page1.facets?.habitats || [],
      residencies: page1.facets?.residencies || []
    }
    diaries.value = diaryResult.diaries || []
    resetQuiz()
  } catch (loadError) {
    error.value = loadError.message || '数据加载失败。'
  } finally {
    loading.value = false
  }
}

async function loadMine() {
  if (!session.user) {
    profile.value = null
    return
  }
  try {
    const [profileResult, observationResult] = await Promise.all([
      api.get('/api/user/profile'),
      api.get('/api/social/observations?page=1&size=1').catch(() => null)
    ])
    profile.value = profileResult.profile || null
    if (observationResult) {
      stats.value = {
        total: Number(observationResult.total) || 0,
        speciesCount: Number(observationResult.speciesCount) || 0
      }
    }
  } catch {
    profile.value = null
  }
}

async function loadLocalActivity() {
  localLoading.value = true
  try {
    const result = await api.get(
      `/api/social/local-activity?city=${encodeURIComponent(city.value.name)}&days=7`
    )
    local.value = {
      species: result.species || [],
      recordCount: Number(result.recordCount) || 0,
      speciesCount: Number(result.speciesCount) || 0,
      spotCount: Number(result.spotCount) || 0,
      windowDays: Number(result.windowDays) || 7
    }
  } catch {
    local.value = { species: [], recordCount: 0, speciesCount: 0, spotCount: 0, windowDays: 7 }
  } finally {
    localLoading.value = false
  }
}

onMounted(async () => {
  if (new URLSearchParams(location.search).has('map') || new URLSearchParams(location.search).has('atlas')) {
    habitatView.value = 'map'
    atlasOpen.value = true
  }
  await Promise.all([loadAll(), loadLocalActivity()])
  await loadMine()
})

function openAuth() {
  session.openAuth('login')
}

function closeAtlas() {
  habitatView.value = 'cards'
  atlasOpen.value = false
}

function openAtlas() {
  habitatView.value = 'map'
  atlasOpen.value = true
}

function gotoHabitat(key) {
  router.push({ path: '/birds', query: { habitat: key } })
}

function fmtDate(value) {
  if (!value) return ''
  const text = String(value).replace('T', ' ')
  return text.slice(0, 16)
}
</script>

<template>
  <div class="home" :class="{ 'is-atlas': atlasOpen }">
    <HabitatCanvas
      :live="atlasOpen"
      :counts="habitatCounts"
      @select="(code) => { atlasOpen = false; gotoHabitat(code) }"
      @exit="closeAtlas"
    />

    <!-- 1. 今日观鸟条 -->
    <section class="today-bar" aria-label="今日观鸟">
      <div class="today-inner">
        <span class="today-term">
          <Sprout :size="13" />
          {{ term.name }}
          <small>距{{ term.nextName }} {{ term.nextDays }} 天</small>
        </span>

        <span class="today-city">
          <MapPin :size="12" />
          <select v-model="cityId" aria-label="选择城市" @change="onCityChange">
            <option v-for="item in CITIES" :key="item.id" :value="item.id">{{ item.name }}</option>
          </select>
        </span>

        <span class="today-sun"><Sunrise :size="13" />日出 {{ sun.sunrise }}</span>
        <span class="today-sun"><Sunset :size="13" />日落 {{ sun.sunset }}</span>

        <span class="today-season">
          {{ season.label }} · {{ season.detail }}
        </span>
      </div>
    </section>

    <div class="home-wrap">
      <div class="home-main">
        <!-- 2. 栖息地入口 -->
        <header class="home-head">
          <span class="sticker">WHERE TO GO</span>
          <h1>今天去哪里看鸟</h1>
          <p>
            按{{ city.name }}的栖息地可达性换算出的可期待物种，点进去图鉴会自动套上这套筛选。
          </p>
          <p class="home-note">
            <MapPin :size="11" />
            {{ cityInfo.region }} · {{ cityInfo.note }}
          </p>
        </header>

        <p v-if="error" class="home-error">{{ error }}</p>

        <!-- 彩蛋：会走路的蘑菇 -->
        <div class="hero-mushroom" aria-hidden="true">
          <span class="hero-mushroom__bubble">居然是菇！</span>
          <img src="/image/splash-orb.webp" alt="" loading="lazy" decoding="async" />
        </div>

        <div class="habitat-switch" role="tablist" aria-label="栖息地视图">
          <button type="button" :class="{ selected: habitatView === 'cards' }" @click="habitatView = 'cards'">卡片</button>
          <button type="button" :class="{ selected: habitatView === 'map' }" @click="openAtlas">生态地图</button>
        </div>

        <div class="habitat-grid">
          <a
            v-for="item in habitatCards"
            :key="item.key"
            class="habitat-card"
            :class="{ 'is-none': item.count === 0 }"
            href="#"
            @click.prevent="gotoHabitat(item.key)"
          >
            <span class="habitat-photo" :class="{ 'is-plain': !item.image }" :style="item.image ? { backgroundImage: `url(${item.image})` } : {}">
              <component v-if="!item.image" :is="item.icon" class="habitat-photo__mark" :size="92" :stroke-width="1" />
              <span class="habitat-badge">
                <component :is="item.icon" :size="12" />
                <template v-if="item.count">{{ item.count }} 种</template>
                <template v-else>本市少见</template>
              </span>
            </span>
            <span class="habitat-body">
              <strong>{{ item.name }}</strong>
              <small>{{ item.desc }}</small>
              <em v-if="item.repName">代表 · {{ item.repName }}</em>
            </span>
            <span class="habitat-go"><ChevronRight :size="14" /></span>
          </a>
        </div>

        <!-- 2.5 本地最近记录 -->
        <section class="band local-band">
          <div class="band-head">
            <h2>
              <span class="sticker">LOCAL BUZZ</span>
              {{ city.name }} · 最近 {{ local.windowDays }} 天
            </h2>
            <span class="local-meta" v-if="local.recordCount">
              {{ local.speciesCount }} 种 / {{ local.spotCount }} 个观察点
            </span>
          </div>

          <div v-if="local.species.length" class="local-grid">
            <RouterLink
              v-for="item in local.species"
              :key="item.slug"
              class="local-chip"
              :to="{ path: '/birds', query: { species: item.slug } }"
              :title="`${item.location} · ${item.recordCount} 次`"
            >
              <Bird :size="12" />
              <strong>{{ item.commonName }}</strong>
              <small>{{ item.recordCount }} 次</small>
            </RouterLink>
          </div>
          <p v-else-if="!localLoading" class="band-empty">
            {{ city.name }}最近 {{ local.windowDays }} 天还没有观察记录，去记录一次，这里就会亮起来。
          </p>
        </section>

        <!-- 3. 社区正在发生 -->
        <section class="band">
          <div class="band-head">
            <h2><span class="sticker">HAPPENING NOW</span> 社区正在发生</h2>
            <RouterLink to="/community">全部记录 <ArrowRight :size="12" /></RouterLink>
          </div>

          <div v-if="diaries.length" class="diary-grid">
            <article v-for="item in diaries" :key="item.id" class="diary-card">
              <span class="diary-who">
                <span class="diary-avatar">{{ (item.nickname || item.username || '观').slice(0, 1) }}</span>
                <span>
                  <strong>{{ item.nickname || item.username }}</strong>
                  <small>{{ fmtDate(item.createdAt) }}</small>
                </span>
              </span>
              <h3>{{ item.title || '无题记录' }}</h3>
              <p>{{ (item.content || '').slice(0, 56) }}{{ (item.content || '').length > 56 ? '…' : '' }}</p>
              <footer>
                <span v-if="item.birdName"><Bird :size="11" />{{ item.birdName }}</span>
                <span v-if="item.location"><MapPin :size="11" />{{ item.location }}</span>
              </footer>
            </article>
          </div>
          <p v-else class="band-empty">还没有公开观察记录，成为第一个分享的人。</p>
        </section>

        <!-- 4. 识鸟小测 -->
        <section v-if="quiz" class="quiz-band">
          <div class="quiz-photo">
            <img v-if="quiz.bird.imageUrl" :src="quiz.bird.imageUrl" :alt="quiz.bird.commonName">
            <span v-else class="quiz-noimg"><Bird :size="28" /></span>
            <span class="quiz-tag"><Target :size="11" />每日一题</span>
          </div>
          <div class="quiz-body">
            <h2>这只是什么鸟？</h2>
            <p class="quiz-hint">提示：{{ quiz.hint }}</p>
            <div class="quiz-options">
              <button
                v-for="option in quiz.options"
                :key="option"
                type="button"
                :class="{
                  correct: picked && option === quiz.answer,
                  wrong: picked === option && option !== quiz.answer
                }"
                :disabled="Boolean(picked)"
                @click="picked = option"
              >
                {{ option }}
                <Check v-if="picked && option === quiz.answer" :size="13" />
                <X v-else-if="picked === option" :size="13" />
              </button>
            </div>
            <p v-if="picked" class="quiz-result">
              <template v-if="quizCorrect">答对了，{{ quiz.answer }} 就在 {{ quiz.bird.orderName }}。</template>
              <template v-else>答案是 <b>{{ quiz.answer }}</b>，再试一题。</template>
              <button type="button" class="quiz-next" @click="resetQuiz">换一题</button>
            </p>
          </div>
        </section>
        <section v-else class="quiz-band is-empty">
          <div class="quiz-photo"><span class="quiz-noimg"><Bird :size="28" /></span><span class="quiz-tag"><Target :size="11" />每日一题</span></div>
          <div class="quiz-body">
            <h2>这只是什么鸟？</h2>
            <p class="quiz-hint">题目正在准备，稍后刷新就能答题。</p>
          </div>
        </section>
      </div>

      <!-- 右栏 -->
      <aside class="home-side">
        <section class="side-card mine-card">
          <template v-if="session.user">
            <span class="side-eyebrow">MY FIELD BOOK</span>
            <h2>{{ profile?.nickname || session.user.nickname || session.user.username }}</h2>
            <p class="mine-sub">今天还没有记录，出去走走？</p>
            <div class="mine-stats">
              <div><strong>{{ stats.total }}</strong><small>观察次数</small></div>
              <div><strong>{{ stats.speciesCount }}</strong><small>累计鸟种</small></div>
            </div>
            <RouterLink class="side-cta" to="/me">
              <Target :size="13" /> 记录一次观察
            </RouterLink>
            <RouterLink class="side-link" to="/community?tab=leaderboard">
              <Flame :size="12" /> 看本月排行榜
            </RouterLink>
          </template>
          <template v-else>
            <span class="side-eyebrow">START HERE</span>
            <h2>今天 0 条记录</h2>
            <p class="mine-sub">登录后可以记录观察、收藏物种，并累积自己的观鸟档案。</p>
            <button type="button" class="side-cta" @click="openAuth">
              <Target :size="13" /> 登录并开始记录
            </button>
            <RouterLink class="side-link" to="/birds">
              <Bird :size="12" /> 先浏览 87 个物种
            </RouterLink>
          </template>
        </section>

        <section class="side-card stat-card">
          <span class="side-eyebrow">FULL CATALOG</span>
          <div class="stat-row">
            <div><strong>{{ overview.species }}</strong><small>物种</small></div>
            <div><strong>{{ overview.orders }}</strong><small>目</small></div>
            <div><strong>{{ overview.families }}</strong><small>科</small></div>
          </div>
          <p class="stat-note">图鉴全站收录口径，与所选城市无关。</p>
        </section>

        <section class="side-card tip-card">
          <span class="side-eyebrow">FIELD CODE</span>
          <h3>文明观鸟</h3>
          <p>保持安静和距离，不追逐、不投喂，也不靠近鸟巢与繁殖地。</p>
        </section>
      </aside>
    </div>
  </div>


</template>

<style scoped>
.home { padding-bottom: 56px; }

/* ---------- 今日观鸟条 ---------- */
.today-bar {
  border-bottom: 2.5px solid var(--comic-ink);
  background: var(--comic-cream);
}
.today-inner {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px 14px;
  min-height: 40px;
  max-width: var(--page);
  margin: 0 auto;
  padding: 6px var(--gutter);
  font-size: 12px;
  color: var(--comic-ink-soft);
}
.today-term {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-weight: 800;
  color: var(--comic-ink);
}
.today-term small {
  font-weight: 500;
  font-size: 11px;
  color: var(--muted, #647c70);
}
.today-city {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}
.today-city select {
  border: 0;
  background: transparent;
  color: var(--comic-ink);
  font-size: 12px;
  font-weight: 700;
  padding: 2px 2px;
  cursor: pointer;
}
.today-city select:focus-visible { outline: 2px solid var(--comic-sun-deep); outline-offset: 2px; }
.today-sun {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-variant-numeric: tabular-nums;
}
.today-season {
  margin-left: auto;
  display: inline-flex;
  align-items: center;
  gap: 7px;
  padding: 3px 11px;
  border: 1.8px solid var(--comic-ink);
  border-radius: 999px;
  background: var(--comic-sun);
  color: var(--comic-ink);
  font-weight: 700;
  font-size: 11px;
  box-shadow: 2px 2px 0 var(--comic-ink);
}
.today-season em {
  font-style: normal;
  font-weight: 800;
}

/* ---------- 布局 ---------- */
.home-wrap {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 296px;
  gap: 30px;
  max-width: var(--page);
  margin: 0 auto;
  padding: 26px var(--gutter) 0;
  align-items: start;
}
.home-head { margin-bottom: 16px; }
.home-head h1 {
  margin: 10px 0 6px;
  font-size: clamp(28px, 3.4vw, 40px);
  line-height: 1.15;
  color: var(--comic-ink);
  text-shadow: 2px 2px 0 var(--comic-paper), 3px 3px 0 var(--comic-ink);
}
.home-head p {
  margin: 0;
  font-size: 13px;
  color: var(--muted, #647c70);
  max-width: 54ch;
}
.home-note {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  margin-top: 8px !important;
  padding: 4px 10px;
  border: 1.6px dashed rgba(22, 38, 29, .32);
  border-radius: 999px;
  font-size: 11.5px !important;
  color: var(--comic-ink-soft) !important;
}

.sticker {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 3px 10px;
  border: 2px solid var(--comic-ink);
  border-radius: 999px;
  background: var(--comic-sun);
  color: var(--comic-ink);
  font-size: 10px;
  font-weight: 900;
  letter-spacing: .12em;
  box-shadow: 2px 2px 0 var(--comic-ink);
  transform: rotate(-1deg);
}

.home-error {
  margin: 0 0 14px;
  padding: 10px 14px;
  border: 2px dashed var(--comic-berry);
  border-radius: 12px;
  color: #a3341f;
  font-size: 12px;
  background: #fff4f1;
}

/* ---------- 栖息地卡 ---------- */
/* ---------- 手绘地图：常态是整页背景，进图集时内容淡出、地图铺满 ---------- */
.home { padding-bottom: 56px; isolation: isolate; }

.home > :not(.habitat-canvas) { position: relative; z-index: 1; }

/* 只给中间这列「交互模块」蒙一层磨砂，页面四周的底图保持清晰 */
.home-main { position: relative; }
.home-main::before {
  content: "";
  position: absolute;
  inset: -18px -14px -20px;
  z-index: -1;
  border-radius: 26px;
  background: linear-gradient(180deg, rgba(251, 247, 237, .74), rgba(248, 243, 231, .68));
  border: 1px solid rgba(255, 255, 255, .6);
  box-shadow: 0 24px 60px rgba(24, 54, 40, .1);
  transition: opacity .4s ease;
}

.home.is-atlas .home-main::before { opacity: 0; }

.home-side { position: relative; }
.home-side::before {
  content: "";
  position: absolute;
  inset: -16px -12px;
  z-index: -1;
  border-radius: 24px;
  background: linear-gradient(180deg, rgba(251, 247, 237, .7), rgba(248, 243, 231, .64));
  border: 1px solid rgba(255, 255, 255, .55);
  box-shadow: 0 18px 44px rgba(24, 54, 40, .08);
  transition: opacity .4s ease;
}

.home.is-atlas .home-side::before { opacity: 0; }

.today-bar,
.home-wrap { transition: opacity .42s ease, transform .5s cubic-bezier(.22, .9, .24, 1); }

.home.is-atlas .today-bar,
.home.is-atlas .home-wrap {
  opacity: 0;
  transform: translateY(16px) scale(.994);
  pointer-events: none;
}

@media (prefers-reduced-motion: reduce) {
  .today-bar,
  .home-wrap { transition: none; }
}

.habitat-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 16px;
}

@media (max-width: 1180px) {
  .habitat-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}

.habitat-switch {
  display: inline-flex;
  gap: 4px;
  margin: 0 0 16px;
  padding: 4px;
  border-radius: 999px;
  border: 1px solid rgba(20, 52, 35, 0.12);
  background: rgba(255, 253, 246, 0.8);
}

.habitat-switch button {
  min-width: 76px;
  padding: 6px 14px;
  border: 0;
  border-radius: 999px;
  background: transparent;
  color: #6d7d72;
  font-size: 12px;
  letter-spacing: 0.04em;
  cursor: pointer;
  transition: background 0.24s ease, color 0.24s ease;
}

.habitat-switch button.selected {
  background: var(--forest, #1e6a4a);
  color: #f6efdc;
}

.habitat-photo.is-plain {
  background:
    radial-gradient(120% 120% at 30% 10%, #dcecdf, #c9ddcf 60%, #b9d2c0) !important;
  position: relative;
}

.habitat-photo__mark {
  position: absolute;
  right: 10px;
  bottom: 8px;
  color: rgba(30, 106, 74, 0.26);
  pointer-events: none;
}

.habitat-photo.is-plain {
  display: flex;
  align-items: flex-end;
  justify-content: flex-start;
  padding: 12px;
}

.habitat-photo.is-plain::after {
  content: "";
  position: absolute;
  inset: 0;
  background-image: radial-gradient(circle, rgba(30, 106, 74, 0.18) 1px, transparent 1.4px);
  background-size: 12px 12px;
}
.habitat-card {
  position: relative;
  display: flex;
  flex-direction: column;
  border: 2.5px solid var(--comic-ink);
  border-radius: var(--comic-radius, 20px);
  background: var(--comic-paper);
  box-shadow: 5px 5px 0 var(--comic-ink);
  overflow: hidden;
  text-decoration: none;
  color: inherit;
  transition: transform .16s cubic-bezier(.22, 1, .36, 1), box-shadow .16s cubic-bezier(.22, 1, .36, 1);
}
.habitat-card:hover {
  transform: translate(-2px, -2px);
  box-shadow: 7px 7px 0 var(--comic-ink);
}
.habitat-card:active { transform: translate(2px, 2px); box-shadow: 2px 2px 0 var(--comic-ink); }

.habitat-photo {
  position: relative;
  display: block;
  height: 132px;
  background-size: cover;
  background-position: center;
  border-bottom: 2.5px solid var(--comic-ink);
}
.habitat-badge {
  position: absolute;
  left: 10px;
  bottom: 10px;
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 3px 9px;
  border: 1.8px solid var(--comic-ink);
  border-radius: 999px;
  background: var(--comic-paper);
  font-size: 11px;
  font-weight: 800;
  box-shadow: 2px 2px 0 var(--comic-ink);
}
.habitat-body {
  display: flex;
  flex-direction: column;
  gap: 3px;
  padding: 12px 14px 14px;
}
.habitat-body strong {
  font-size: 18px;
  font-weight: 900;
  color: var(--comic-ink);
}
.habitat-body small { font-size: 12px; color: var(--muted, #647c70); }
.habitat-body em {
  font-style: normal;
  font-size: 11px;
  font-weight: 700;
  color: var(--brand, #2f8b56);
}
.habitat-go {
  position: absolute;
  top: 12px;
  right: 12px;
  display: grid;
  place-items: center;
  width: 26px;
  height: 26px;
  border: 1.8px solid var(--comic-ink);
  border-radius: 50%;
  background: var(--comic-paper);
  box-shadow: 2px 2px 0 var(--comic-ink);
}

/* ---------- 社区 / 小测通用区块 ---------- */
.band { margin-top: 30px; }
.band-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding-bottom: 10px;
  border-bottom: 2px solid var(--comic-ink);
  margin-bottom: 16px;
}
.band-head h2 {
  display: flex;
  align-items: center;
  gap: 9px;
  margin: 0;
  font-size: 18px;
  color: var(--comic-ink);
  text-shadow: 1.5px 1.5px 0 var(--comic-sun);
}
.band-head a {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 12px;
  font-weight: 700;
  color: var(--brand, #2f8b56);
  text-decoration: none;
}
.band-head a:hover { text-decoration: underline; }
.band-empty {
  margin: 0;
  padding: 22px;
  border: 2px dashed var(--comic-line, rgba(22, 38, 29, .35));
  border-radius: 14px;
  text-align: center;
  font-size: 12px;
  color: var(--muted, #647c70);
}

/* ---------- 本地最近记录 ---------- */
.local-meta {
  font-size: 11px;
  font-weight: 700;
  color: var(--muted, #647c70);
  font-variant-numeric: tabular-nums;
}
.local-grid {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
}
.local-chip {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 7px 13px;
  border: 2px solid var(--comic-ink);
  border-radius: 999px;
  background: var(--comic-paper);
  color: var(--comic-ink);
  text-decoration: none;
  font-size: 12px;
  box-shadow: 2px 2px 0 var(--comic-ink);
  transition: transform .14s ease, box-shadow .14s ease, background .14s ease;
}
.local-chip strong { font-weight: 800; }
.local-chip small { font-size: 10.5px; color: var(--muted, #647c70); }
.local-chip:hover {
  transform: translate(-1px, -1px);
  box-shadow: 4px 4px 0 var(--comic-ink);
  background: var(--comic-cream);
}
.habitat-card.is-none .habitat-photo { filter: grayscale(.85) brightness(1.06); }
.habitat-card.is-none { opacity: .82; }

.diary-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 14px;
}
.diary-card {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding: 14px;
  border: 2px solid var(--comic-ink);
  border-radius: 16px;
  background: var(--comic-paper);
  box-shadow: 3px 3px 0 var(--comic-ink);
}
.diary-who { display: flex; align-items: center; gap: 8px; }
.diary-avatar {
  display: grid;
  place-items: center;
  width: 28px;
  height: 28px;
  border: 1.8px solid var(--comic-ink);
  border-radius: 50%;
  background: var(--comic-leaf);
  font-size: 12px;
  font-weight: 900;
}
.diary-who strong { display: block; font-size: 12px; color: var(--comic-ink); }
.diary-who small { font-size: 10px; color: var(--muted, #647c70); }
.diary-card h3 {
  margin: 0;
  font-size: 14px;
  color: var(--comic-ink);
  line-height: 1.35;
}
.diary-card p {
  margin: 0;
  font-size: 12px;
  line-height: 1.6;
  color: var(--comic-ink-soft);
  flex: 1;
}
.diary-card footer {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  padding-top: 8px;
  border-top: 1.5px dashed rgba(22, 38, 29, .2);
  font-size: 11px;
  color: var(--muted, #647c70);
}
.diary-card footer span { display: inline-flex; align-items: center; gap: 4px; }

/* ---------- 识鸟小测 ---------- */
.quiz-band {
  display: grid;
  grid-template-columns: 200px minmax(0, 1fr);
  gap: 18px;
  margin-top: 30px;
  padding: 16px;
  border: 2.5px solid var(--comic-ink);
  border-radius: var(--comic-radius, 20px);
  background: var(--comic-paper-warm);
  box-shadow: 5px 5px 0 var(--comic-ink);
}
.quiz-photo {
  position: relative;
  border: 2px solid var(--comic-ink);
  border-radius: 14px;
  overflow: hidden;
  background: var(--comic-sky);
  aspect-ratio: 4 / 3;
}
.quiz-photo img { width: 100%; height: 100%; object-fit: cover; display: block; }
.quiz-noimg { display: grid; place-items: center; height: 100%; color: var(--comic-ink); opacity: .5; }
.quiz-tag {
  position: absolute;
  left: 8px;
  top: 8px;
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 2px 8px;
  border: 1.8px solid var(--comic-ink);
  border-radius: 999px;
  background: var(--comic-sun);
  font-size: 10px;
  font-weight: 900;
}
.quiz-body h2 {
  margin: 0 0 4px;
  font-size: 17px;
  color: var(--comic-ink);
}
.quiz-hint { margin: 0 0 12px; font-size: 12px; color: var(--muted, #647c70); }
.quiz-options { display: flex; flex-wrap: wrap; gap: 10px; }
.quiz-options button {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 8px 16px;
  border: 2px solid var(--comic-ink);
  border-radius: 999px;
  background: var(--comic-paper);
  color: var(--comic-ink);
  font-size: 13px;
  font-weight: 700;
  box-shadow: 3px 3px 0 var(--comic-ink);
  cursor: pointer;
  transition: transform .14s ease, box-shadow .14s ease;
}
.quiz-options button:not(:disabled):hover { transform: translate(-1px, -1px); box-shadow: 4px 4px 0 var(--comic-ink); }
.quiz-options button:not(:disabled):active { transform: translate(2px, 2px); box-shadow: 1px 1px 0 var(--comic-ink); }
.quiz-options button.correct { background: var(--comic-leaf); }
.quiz-options button.wrong { background: #ffd9d2; }
.quiz-options button:disabled { cursor: default; opacity: .95; }
.quiz-result {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
  margin: 12px 0 0;
  font-size: 12px;
  color: var(--comic-ink-soft);
}
.quiz-next {
  padding: 5px 12px;
  border: 2px solid var(--comic-ink);
  border-radius: 999px;
  background: var(--comic-cream);
  font-size: 11px;
  font-weight: 800;
  cursor: pointer;
  box-shadow: 2px 2px 0 var(--comic-ink);
}

/* ---------- 右栏 ---------- */
.home-side {
  position: sticky;
  top: calc(var(--header-h, 70px) + 16px);
  display: flex;
  flex-direction: column;
  gap: 16px;
}
.side-card {
  padding: 16px;
  border: 2.5px solid var(--comic-ink);
  border-radius: 18px;
  background: var(--comic-paper);
  box-shadow: 4px 4px 0 var(--comic-ink);
}
.side-eyebrow {
  display: block;
  font-size: 9.5px;
  font-weight: 900;
  letter-spacing: .16em;
  color: var(--brand, #2f8b56);
  margin-bottom: 6px;
}
.side-card h2 {
  margin: 0 0 6px;
  font-size: 18px;
  color: var(--comic-ink);
}
.side-card h3 { margin: 0 0 6px; font-size: 14px; color: var(--comic-ink); }
.mine-sub { margin: 0 0 14px; font-size: 12px; line-height: 1.6; color: var(--muted, #647c70); }
.mine-stats {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 10px;
  padding: 12px 0;
  border-top: 1.5px dashed rgba(22, 38, 29, .2);
  border-bottom: 1.5px dashed rgba(22, 38, 29, .2);
  margin-bottom: 14px;
}
.mine-stats strong { display: block; font-size: 22px; font-weight: 900; color: var(--comic-ink); line-height: 1.1; }
.mine-stats small { font-size: 11px; color: var(--muted, #647c70); }

.side-cta {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  width: 100%;
  padding: 10px 14px;
  border: 2px solid var(--comic-ink);
  border-radius: 999px;
  background: var(--comic-leaf);
  color: var(--comic-ink);
  font-size: 13px;
  font-weight: 800;
  text-decoration: none;
  box-shadow: 3px 3px 0 var(--comic-ink);
  cursor: pointer;
  transition: transform .14s ease, box-shadow .14s ease;
}
.side-cta:hover { transform: translate(-1px, -1px); box-shadow: 4px 4px 0 var(--comic-ink); }
.side-cta:active { transform: translate(2px, 2px); box-shadow: 1px 1px 0 var(--comic-ink); }
.side-link {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  margin-top: 12px;
  font-size: 12px;
  font-weight: 700;
  color: var(--comic-ink-soft);
  text-decoration: none;
}
.side-link:hover { color: var(--brand, #2f8b56); text-decoration: underline; }

.stat-row { display: grid; grid-template-columns: repeat(3, 1fr); gap: 8px; text-align: center; }
.stat-row strong { display: block; font-size: 20px; font-weight: 900; color: var(--comic-ink); font-variant-numeric: tabular-nums; }
.stat-row small { font-size: 10.5px; color: var(--muted, #647c70); }
.stat-note { margin: 12px 0 0; font-size: 11px; line-height: 1.6; color: var(--muted, #647c70); }
.tip-card p { margin: 0; font-size: 12px; line-height: 1.65; color: var(--comic-ink-soft); }

/* ---------- 响应式 ---------- */
@media (max-width: 1024px) {
  .home-wrap { grid-template-columns: minmax(0, 1fr); gap: 22px; }
  .home-side { position: static; flex-direction: row; flex-wrap: wrap; }
  .home-side .side-card { flex: 1 1 240px; }
  .diary-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}

@media (max-width: 768px) {
  .today-inner { gap: 6px 10px; font-size: 11px; }
  .today-season { margin-left: 0; width: 100%; justify-content: center; }
  .habitat-grid { grid-template-columns: minmax(0, 1fr); gap: 14px; }
  .habitat-photo { height: 150px; }
  .diary-grid { grid-template-columns: minmax(0, 1fr); }
  .quiz-band { grid-template-columns: minmax(0, 1fr); }
  .quiz-photo { aspect-ratio: 16 / 9; }
  .home-side { flex-direction: column; }
}

@media (max-width: 480px) {
  .home-wrap { padding: 18px var(--gutter) 0; }
  .habitat-photo { height: 132px; }
  .quiz-options button { flex: 1 1 100%; justify-content: center; }
}

.quiz-band.is-empty .quiz-body { justify-content: center; }
.quiz-band.is-empty .quiz-hint { color: #7d8d83; }

/* 首页彩蛋：走路的蘑菇 + 气泡（纯装饰，不挡点击） */
.home-main { position: relative; }

.hero-mushroom {
  position: absolute;
  top: clamp(10px, 2vw, 26px);
  right: clamp(4px, 1.4vw, 18px);
  width: clamp(150px, 16vw, 206px);
  pointer-events: none;
  z-index: 0;
  animation: mushroomBob 4.2s ease-in-out infinite;
}

.hero-mushroom img {
  display: block;
  width: 100%;
  height: auto;
  filter: drop-shadow(0 8px 12px rgba(18, 44, 34, .2));
  pointer-events: auto;
}

/* 脚下的软阴影：用渐变画，比 drop-shadow 便宜 */
.hero-mushroom::after {
  content: '';
  position: absolute;
  left: 16%;
  right: 16%;
  bottom: 2%;
  height: 12%;
  border-radius: 50%;
  background: radial-gradient(50% 50% at 50% 50%, rgba(24, 52, 40, .28), rgba(24, 52, 40, 0) 72%);
  z-index: -1;
}

.hero-mushroom__bubble {
  position: absolute;
  left: -44%;
  top: 6%;
  padding: 7px 12px;
  border-radius: 12px;
  border: 1px solid rgba(255, 255, 255, .8);
  background: rgba(255, 253, 246, .94);
  box-shadow: 0 10px 22px rgba(18, 44, 34, .14);
  color: #1f5c42;
  font-size: 13px;
  font-weight: 700;
  letter-spacing: .04em;
  white-space: nowrap;
  animation: bubbleFloat 4.2s ease-in-out infinite;
}

.hero-mushroom__bubble::after {
  content: '';
  position: absolute;
  right: 14px;
  bottom: -6px;
  width: 10px;
  height: 10px;
  background: rgba(255, 253, 246, .94);
  border-right: 1px solid rgba(255, 255, 255, .8);
  border-bottom: 1px solid rgba(255, 255, 255, .8);
  transform: rotate(45deg);
}

@keyframes mushroomBob {
  0%, 100% { transform: translateY(0) rotate(-1deg); }
  50% { transform: translateY(-6px) rotate(1.2deg); }
}

@keyframes bubbleFloat {
  0%, 100% { transform: translateY(0); }
  50% { transform: translateY(-3px); }
}

@media (max-width: 900px) {
  .hero-mushroom { width: 84px; top: 2px; right: 2px; opacity: .95; }
  .hero-mushroom__bubble { left: -54%; top: 0; font-size: 11px; padding: 5px 9px; }
}

@media (max-width: 620px) {
  .hero-mushroom { width: 64px; top: 0; right: 0; }
  .hero-mushroom__bubble { display: none; }
}

@media (prefers-reduced-motion: reduce) {
  .hero-mushroom, .hero-mushroom__bubble { animation: none; }
}
</style>
