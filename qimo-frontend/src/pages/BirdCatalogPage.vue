<script setup>
import { computed, onBeforeUnmount, reactive, ref, watch } from 'vue'
import {
  ArrowLeft,
  ArrowRight,
  Bird,
  Camera,
  ChevronRight,
  Filter,
  Images,
  LoaderCircle,
  RotateCcw,
  Search,
  SlidersHorizontal,
  Trees,
  X
} from 'lucide-vue-next'
import { useRoute, useRouter } from 'vue-router'
import BirdDetailDrawer from '../components/BirdDetailDrawer.vue'
import BirdAlbumSection from '../components/BirdAlbumSection.vue'
import BirdIdentifyPanel from '../components/BirdIdentifyPanel.vue'
import BirdPhotoLightbox from '../components/BirdPhotoLightbox.vue'
import { api } from '../api.js'
import { useSessionStore } from '../stores/session.js'

const route = useRoute()
const router = useRouter()
const session = useSessionStore()
const searchInput = ref('')
const items = ref([])
const brokenThumbs = ref({})
const facets = ref({
  orders: [],
  families: [],
  habitats: [],
  protections: [],
  residencies: []
})
const total = ref(0)
const page = ref(1)
const totalPages = ref(0)
const pageInput = ref('1')
const canJump = computed(() => {
  const target = Number(pageInput.value)
  return Number.isFinite(target) && target >= 1 && target <= totalPages.value && target !== page.value
})

function jumpToPage() {
  if (!canJump.value) return
  const target = Math.floor(Number(pageInput.value))
  updateQuery({ page: target > 1 ? String(target) : '' })
}
const loading = ref(true)
const error = ref('')
const filtersOpen = ref(false)
const identifyOpen = ref(false)
const selectedBird = ref(null)
const detailLoading = ref(false)
const detailError = ref('')
const expandedSlug = ref('')
const lightboxPhotos = ref([])
const lightboxIndex = ref(0)
const filters = reactive({
  q: '',
  order: '',
  family: '',
  habitat: '',
  protection: '',
  residency: ''
})
let searchTimer

const activeFilters = computed(() => {
  const active = []
  if (filters.q) active.push({ key: 'q', label: `关键词：${filters.q}` })
  if (filters.order) active.push({
    key: 'order',
    label: `目：${facetLabel('orders', filters.order)}`
  })
  if (filters.family) active.push({
    key: 'family',
    label: `科：${facetLabel('families', filters.family)}`
  })
  if (filters.habitat) active.push({
    key: 'habitat',
    label: `栖息地：${facetLabel('habitats', filters.habitat)}`
  })
  if (filters.protection) active.push({
    key: 'protection',
    label: `保护：${filters.protection}`
  })
  if (filters.residency) active.push({
    key: 'residency',
    label: `居留：${filters.residency}`
  })
  return active
})

const hasFilters = computed(() => activeFilters.value.length > 0)
const activeSessionId = computed(() => Number(first(route.query.session)) || null)
const visibleFamilies = computed(() => {
  if (!filters.order) {
    return facets.value.families
  }
  return facets.value.families.filter((item) => item.parentKey === filters.order)
})
const currentPageLabel = computed(() => {
  if (!totalPages.value) return '0 / 0'
  return `${page.value} / ${totalPages.value}`
})

watch(() => route.query, async () => {
  hydrateFromRoute()
  await Promise.all([loadBirds(), loadSelectedBird()])
}, { immediate: true })

watch(searchInput, (value) => {
  window.clearTimeout(searchTimer)
  searchTimer = window.setTimeout(() => {
    const next = value.trim()
    if (next !== filters.q) {
      updateQuery({ q: next }, { replace: true })
    }
  }, 250)
})

onBeforeUnmount(() => window.clearTimeout(searchTimer))

function first(value) {
  return Array.isArray(value) ? String(value[0] || '') : String(value || '')
}

function hydrateFromRoute() {
  filters.q = first(route.query.q)
  filters.order = first(route.query.order)
  filters.family = first(route.query.family)
  filters.habitat = first(route.query.habitat)
  filters.protection = first(route.query.protection)
  filters.residency = first(route.query.residency)
  page.value = Math.max(1, Number(first(route.query.page)) || 1)
  pageInput.value = String(page.value)
  if (document.activeElement?.getAttribute('aria-label') !== '搜索鸟类') {
    searchInput.value = filters.q
  }
}

function cleanQuery(extra = {}) {
  const next = {
    q: filters.q,
    order: filters.order,
    family: filters.family,
    habitat: filters.habitat,
    protection: filters.protection,
    residency: filters.residency,
    page: page.value > 1 ? String(page.value) : '',
    species: first(route.query.species),
    session: first(route.query.session),
    ...extra
  }
  return Object.fromEntries(Object.entries(next).filter(([, value]) => value !== '' && value != null))
}

function updateQuery(changes, options = {}) {
  expandedSlug.value = ''
  const next = { ...changes }
  if (!Object.prototype.hasOwnProperty.call(next, 'page')) {
    next.page = ''
  }
  const query = cleanQuery(next)
  const location = { path: '/birds', query }
  if (options.replace) router.replace(location)
  else router.push(location)
}

async function loadBirds() {
  loading.value = true
  error.value = ''
  const params = new URLSearchParams({
    page: String(page.value),
    size: '12'
  })
  Object.entries(filters).forEach(([key, value]) => {
    if (value) params.set(key, value)
  })
  try {
    const result = await api.get(`/api/birds?${params}`)
    items.value = result.items || []
    facets.value = {
      orders: result.facets?.orders || [],
      families: result.facets?.families || [],
      habitats: result.facets?.habitats || [],
      protections: result.facets?.protections || [],
      residencies: result.facets?.residencies || []
    }
    total.value = Number(result.total) || 0
    page.value = Number(result.page) || 1
    totalPages.value = Number(result.totalPages) || 0
  } catch (loadError) {
    error.value = loadError.message || '鸟类数据加载失败。'
  } finally {
    loading.value = false
  }
}

async function loadSelectedBird() {
  const slug = first(route.query.species)
  if (!slug) {
    selectedBird.value = null
    detailError.value = ''
    return
  }
  if (selectedBird.value?.slug === slug) return
  detailLoading.value = true
  detailError.value = ''
  selectedBird.value = null
  try {
    const result = await api.get(`/api/birds/${encodeURIComponent(slug)}`)
    selectedBird.value = result.bird
  } catch (loadError) {
    detailError.value = loadError.message || '物种详情加载失败。'
  } finally {
    detailLoading.value = false
  }
}

function toggleFacet(key, value) {
  updateQuery({ [key]: filters[key] === value ? '' : value })
}

function removeFilter(key) {
  if (key === 'q') {
    searchInput.value = ''
    updateQuery({ q: '' })
    return
  }
  const changes = { [key]: '' }
  if (key === 'order') changes.family = ''
  updateQuery(changes)
}

function clearFilters() {
  searchInput.value = ''
  updateQuery({
    q: '', order: '', family: '', habitat: '',
    protection: '', residency: '', page: ''
  })
}

function changePage(nextPage) {
  if (nextPage < 1 || nextPage > totalPages.value || nextPage === page.value) return
  updateQuery({ page: nextPage > 1 ? String(nextPage) : '' })
  document.querySelector('.bird-results-heading')?.scrollIntoView({
    behavior: 'smooth',
    block: 'start'
  })
}

function openBird(bird) {
  expandedSlug.value = ''
  selectedBird.value = bird
  router.push({ path: '/birds', query: cleanQuery({ species: bird.slug }) })
}

function openIdentify() {
  if (!session.user) {
    session.openAuth('login')
    return
  }
  identifyOpen.value = true
}

function openIdentifiedBird(bird) {
  identifyOpen.value = false
  openBird(bird)
}

function closeBird() {
  selectedBird.value = null
  router.replace({ path: '/birds', query: cleanQuery({ species: '' }) })
}

function finishSession() {
  router.replace({ path: '/birds', query: cleanQuery({ session: '' }) })
}

function facetLabel(key, value) {
  return facets.value[key].find((item) => item.key === value)?.label || value
}

function coverUrl(bird) {
  if (bird.imageUrl) return bird.imageUrl
  const fallback = bird.previewPhotos?.[0]
  return fallback ? (fallback.thumbnailUrl || fallback.imageUrl || '') : ''
}

function imageStyle(bird) {
  const url = coverUrl(bird)
  return url ? { backgroundImage: `url("${url}")` } : {}
}

function toggleGallery(bird) {
  expandedSlug.value = expandedSlug.value === bird.slug ? '' : bird.slug
}

function markThumbBroken(photo) {
  brokenThumbs.value = { ...brokenThumbs.value, [photo.id]: true }
}

function flowPhotos(bird) {
  const previews = bird.previewPhotos || []
  return Number(bird.photoCount) > previews.length
    ? [...previews, ...previews]
    : previews
}

function openLightbox(photos, index) {
  lightboxPhotos.value = photos || []
  lightboxIndex.value = Math.max(0, Number(index) || 0)
}
</script>

<template>
  <section class="page-banner bird-search-banner">
    <div class="page-width banner-content">
      <p class="eyebrow">SEARCHABLE FIELD GUIDE</p>
      <h1>搜索身边的鸟</h1>
      <p>按目、科、栖息地和保护级别快速定位，不必逐层点击目录。</p>
    </div>
  </section>

  <section class="page-width bird-search-shell">
    <div class="bird-search-intro">
      <div>
        <span class="bird-search-mark"><Bird :size="21" /></span>
        <div>
          <p class="eyebrow">COMMON TAXONOMY COLLECTION</p>
          <h2>常见目、科与代表物种</h2>
        </div>
      </div>
      <div class="collection-stats">
        <span>{{ facets.orders.length }} 目 · {{ facets.families.length }} 科 · {{ total }} 个匹配物种</span>
      </div>
    </div>

    <div class="bird-search-tools">
      <label class="bird-main-search">
        <Search :size="20" />
        <input
          v-model="searchInput"
          type="search"
          aria-label="搜索鸟类"
          placeholder="输入中文名、学名、拼音、别名、目或科"
        />
        <button v-if="searchInput" type="button" aria-label="清空搜索" @click="searchInput = ''; updateQuery({ q: '' })"><X :size="16" /></button>
      </label>
      <button class="bird-identify-button" type="button" @click="openIdentify">
        <Camera :size="17" /> 拍照识别
      </button>
      <button class="bird-filter-toggle" type="button" @click="filtersOpen = !filtersOpen">
        <SlidersHorizontal :size="17" /> 筛选
        <span v-if="activeFilters.length">{{ activeFilters.length }}</span>
      </button>
    </div>

    <div v-if="activeFilters.length" class="active-filter-row">
      <button v-for="filter in activeFilters" :key="filter.key" type="button" class="active-filter-chip" @click="removeFilter(filter.key)">
        {{ filter.label }} <X :size="12" />
      </button>
      <button type="button" class="clear-filter-button" @click="clearFilters"><RotateCcw :size="13" /> 清除全部</button>
    </div>

    <div v-if="activeSessionId" class="active-session-row">
      <Bird :size="15" />
      <span>正在记录观鸟清单 #{{ activeSessionId }}</span>
      <button type="button" @click="finishSession">结束本次清单</button>
    </div>

    <div class="bird-search-layout" :class="{ 'filters-open': filtersOpen }">
      <aside class="bird-filter-panel" aria-label="鸟类分类筛选">
        <div class="filter-panel-heading">
          <div><Filter :size="17" /><strong>分类与属性</strong></div>
          <button type="button" @click="filtersOpen = false"><X :size="16" /></button>
        </div>

        <section class="filter-group">
          <header><span>目</span><small>ORDER</small></header>
          <select :value="filters.order" @change="updateQuery({ order: $event.target.value, family: '' })">
            <option value="">全部目</option>
            <option v-for="item in facets.orders" :key="item.key" :value="item.key">{{ item.label }}（{{ item.count }}）</option>
          </select>
        </section>

        <section class="filter-group">
          <header><span>科</span><small>{{ filters.order ? 'FILTERED FAMILIES' : 'FAMILY' }}</small></header>
          <select :value="filters.family" @change="updateQuery({ family: $event.target.value })">
            <option value="">全部科</option>
            <option v-for="item in visibleFamilies" :key="item.key" :value="item.key">{{ item.label }}（{{ item.count }}）</option>
          </select>
        </section>

        <section class="filter-group">
          <header><span>栖息地</span><small>HABITAT</small></header>
          <div class="filter-chip-grid">
            <button v-for="item in facets.habitats" :key="item.key" type="button" :class="{ selected: filters.habitat === item.key }" :disabled="!item.count" @click="toggleFacet('habitat', item.key)">
              {{ item.label }} <small>{{ item.count }}</small>
            </button>
          </div>
        </section>

        <details class="advanced-filters" :open="Boolean(filters.protection || filters.residency)">
          <summary>更多筛选</summary>
          <section class="filter-group compact-filter-group">
            <header><span>保护级别</span><small>PROTECTION</small></header>
            <select :value="filters.protection" @change="updateQuery({ protection: $event.target.value })">
              <option value="">全部级别</option>
              <option v-for="item in facets.protections" :key="item.key" :value="item.key">{{ item.label }}（{{ item.count }}）</option>
            </select>
          </section>
          <section class="filter-group compact-filter-group">
            <header><span>居留类型</span><small>RESIDENCY</small></header>
            <select :value="filters.residency" @change="updateQuery({ residency: $event.target.value })">
              <option value="">全部类型</option>
              <option v-for="item in facets.residencies" :key="item.key" :value="item.key">{{ item.label }}（{{ item.count }}）</option>
            </select>
          </section>
        </details>
      </aside>

      <main class="bird-results-panel">
        <div class="bird-results-heading">
          <div>
            <p class="eyebrow">MATCHED SPECIES</p>
            <h2>{{ filters.q ? `“${filters.q}”的搜索结果` : '常见鸟类代表物种' }}</h2>
          </div>
          <span><strong>{{ total }}</strong> 个结果</span>
        </div>

        <div v-if="loading" class="bird-result-state"><LoaderCircle class="spin" :size="21" /> 正在搜索鸟类…</div>
        <div v-else-if="error" class="bird-result-state is-error">{{ error }}</div>

        <div v-else-if="items.length" class="bird-search-grid">
          <article
            v-for="bird in items"
            :key="bird.slug"
            class="bird-result-card"
            :class="{ expanded: expandedSlug === bird.slug }"
          >
            <button type="button" class="bird-result-main" @click="openBird(bird)">
              <div
                v-if="coverUrl(bird)"
                class="bird-result-image"
                :style="imageStyle(bird)"
              >
                <span v-if="bird.representative" class="bird-result-badge">代表</span>
                <span v-if="bird.photoCount" class="bird-photo-count"><Images :size="12" />{{ bird.photoCount }}</span>
              </div>
              <div class="bird-result-copy">
                <p>{{ bird.orderName }} · {{ bird.familyName }}</p>
                <h3>{{ bird.commonName }}</h3>
                <em>{{ bird.scientificName }}</em>
                <div class="bird-result-meta">
                  <span v-for="habitat in bird.habitats.slice(0, 2)" :key="habitat"><Trees :size="11" />{{ habitat }}</span>
                </div>
                <div class="bird-result-footer">
                  <span>{{ bird.residency }}</span>
                  <span>{{ bird.protectionLevel }}</span>
                  <ChevronRight :size="16" />
                </div>
              </div>
            </button>

            <div v-if="bird.previewPhotos?.length > 1" class="bird-gallery-preview">
              <div class="bird-gallery-flow" :class="{ animated: bird.previewPhotos.length > 3 }">
                <button
                  v-for="(photo, photoIndex) in flowPhotos(bird)"
                  :key="`${photo.id}-${photoIndex}`"
                  type="button"
                  :aria-hidden="photoIndex >= bird.previewPhotos.length ? 'true' : undefined"
                  :tabindex="photoIndex >= bird.previewPhotos.length ? -1 : 0"
                  :aria-label="`查看${bird.commonName}照片${photoIndex + 1}`"
                  :class="{ 'is-broken': brokenThumbs[photo.id] }"
                  @click.stop="openLightbox(bird.previewPhotos, photoIndex % bird.previewPhotos.length)"
                >
                  <img
                    v-if="!brokenThumbs[photo.id]"
                    :src="photo.thumbnailUrl || photo.imageUrl"
                    :alt="photo.caption || bird.commonName"
                    loading="lazy"
                    decoding="async"
                    @error="markThumbBroken(photo)"
                  />
                  <Images v-else :size="14" />
                </button>
              </div>
              <button class="bird-gallery-toggle" type="button" @click.stop="toggleGallery(bird)">
                {{ expandedSlug === bird.slug ? '收起图集' : `展开全部 ${bird.photoCount}` }}
              </button>
            </div>

            <BirdAlbumSection
              v-if="expandedSlug === bird.slug"
              :bird="bird"
              compact
              @open-photo="openLightbox"
            />
          </article>
        </div>

        <div v-else class="bird-result-state empty">
          <Bird :size="25" />
          <strong>没有找到匹配的鸟类</strong>
          <p>尝试减少筛选条件，或换用更短的中文名、学名和拼音。</p>
          <button class="button button-outline" type="button" @click="clearFilters"><RotateCcw :size="15" /> 重置搜索</button>
        </div>

        <footer v-if="!loading && totalPages > 1" class="bird-pagination">
          <button class="icon-button" type="button" :disabled="page <= 1" aria-label="上一页" @click="changePage(page - 1)"><ArrowLeft :size="17" /></button>
          <span class="page-jump">
            <input
              class="page-input"
              type="number"
              min="1"
              :max="totalPages"
              inputmode="numeric"
              :value="pageInput"
              aria-label="输入页码"
              @input="pageInput = $event.target.value"
              @keyup.enter="jumpToPage"
            />
            <span class="page-total">/ {{ totalPages }}</span>
            <button class="page-go" type="button" :disabled="!canJump" @click="jumpToPage">跳转</button>
          </span>
          <button class="icon-button" type="button" :disabled="page >= totalPages" aria-label="下一页" @click="changePage(page + 1)"><ArrowRight :size="17" /></button>
        </footer>
      </main>
    </div>
  </section>

  <BirdDetailDrawer
    v-if="selectedBird || detailLoading || detailError"
    :bird="selectedBird"
    :loading="detailLoading"
    :error="detailError"
    :session-id="activeSessionId"
    @close="closeBird"
    @open-album-photo="openLightbox"
  />
  <BirdIdentifyPanel
    v-if="identifyOpen"
    @close="identifyOpen = false"
    @open-bird="openIdentifiedBird"
  />
  <BirdPhotoLightbox
    v-if="lightboxPhotos.length"
    :photos="lightboxPhotos"
    :start-index="lightboxIndex"
    @close="lightboxPhotos = []"
  />
</template>

<style scoped>
.bird-search-banner { min-height: 215px; background: #e3ede6; }
.bird-search-shell { padding-block: 28px 82px; padding-inline: clamp(0px, 1.4vw, 16px); }
.bird-search-intro { display: flex; align-items: center; justify-content: space-between; gap: 22px; padding: 18px 21px; border: 1px solid var(--line); background: #fff; }
.bird-search-intro > div:first-child { display: flex; align-items: center; gap: 13px; }
.bird-search-mark { width: 43px; height: 43px; display: grid; place-items: center; border-radius: 50%; background: #e3efe7; color: var(--forest); }
.bird-search-intro .eyebrow { margin-bottom: 4px; }
.bird-search-intro h2 { margin: 0; color: var(--ink); font-size: 19px; }
.collection-stats { display: flex; align-items: center; gap: 0; color: #77877e; font-size: 10px; }
.collection-stats span { padding-inline: 16px; color: #718279; white-space: nowrap; }
.collection-stats strong { margin-right: 3px; color: var(--forest); font-size: 17px; }
.bird-search-tools { position: sticky; z-index: 12; top: 69px; display: flex; gap: 10px; padding: 14px; border: 1px solid var(--line); border-top: 0; background: rgba(255,255,255,.97); backdrop-filter: blur(12px); }
.bird-main-search { min-height: 48px; display: flex; align-items: center; flex: 1; gap: 9px; padding: 0 14px; border: 1px solid #bacbc0; background: #f9fbf9; color: #789087; }
.bird-main-search:focus-within { border-color: #658c76; box-shadow: 0 0 0 3px rgba(79,125,99,.09); }
.bird-main-search input { width: 100%; min-width: 0; min-height: 44px; padding: 0; border: 0; background: transparent; font-size: 13px; }
.bird-main-search input:focus-visible { outline: 0; }
.bird-main-search button { width: 27px; height: 27px; display: grid; place-items: center; border: 0; background: transparent; color: #7d8c83; cursor: pointer; }
.bird-identify-button { min-width: 116px; display: inline-flex; align-items: center; justify-content: center; gap: 7px; border: 1px solid #7fa18b; background: #eaf3ed; color: var(--forest); font-size: 12px; font-weight: 700; cursor: pointer; }
.bird-identify-button:hover { border-color: var(--forest); background: #dfede4; }
.bird-filter-toggle { position: relative; min-width: 105px; display: none; align-items: center; justify-content: center; gap: 7px; border: 1px solid #bacbc0; background: #fff; color: var(--forest); font-size: 12px; cursor: pointer; }
.bird-filter-toggle span { width: 19px; height: 19px; display: grid; place-items: center; border-radius: 50%; background: var(--forest); color: #fff; font-size: 9px; }
.active-filter-row { display: flex; flex-wrap: wrap; align-items: center; gap: 7px; padding: 11px 14px; border: 1px solid var(--line); border-top: 0; background: #fbfcfb; }
.active-session-row { display: flex; align-items: center; gap: 7px; padding: 10px 14px; border: 1px solid #b8d2c1; background: #eaf4ed; color: #426a53; font-size: 10px; }
.active-session-row button { margin-left: auto; border: 0; background: transparent; color: #8b6049; font-size: 9px; cursor: pointer; }
.active-filter-chip { display: inline-flex; align-items: center; gap: 5px; padding: 5px 8px; border: 1px solid #c8d9ce; background: #eef5f0; color: #496a58; font-size: 9px; cursor: pointer; }
.clear-filter-button { display: inline-flex; align-items: center; gap: 4px; margin-left: auto; border: 0; background: transparent; color: #8b5f4b; font-size: 9px; cursor: pointer; }
.bird-search-layout { display: grid; grid-template-columns: 235px minmax(0, 1fr); gap: 18px; align-items: start; margin-top: 18px; min-width: 0; }
.bird-filter-panel { position: sticky; top: 148px; max-height: calc(100vh - 170px); overflow-y: auto; border: 1px solid var(--line); background: #fff; }
.filter-panel-heading { min-height: 53px; display: flex; align-items: center; justify-content: space-between; padding: 12px 14px; border-bottom: 1px solid var(--line); }
.filter-panel-heading > div { display: flex; align-items: center; gap: 8px; color: #40584b; font-size: 12px; }
.filter-panel-heading button { display: none; border: 0; background: transparent; color: #7b8b82; }
.filter-group { padding: 13px 11px; border-bottom: 1px solid #edf1ed; }
.filter-group header { display: flex; align-items: baseline; justify-content: space-between; gap: 8px; margin-bottom: 8px; padding-inline: 3px; }
.filter-group header span { color: #42574b; font-size: 11px; font-weight: 700; }
.filter-group header small { color: #99a49d; font-size: 7px; letter-spacing: .8px; }
.filter-group > button { width: 100%; min-height: 32px; display: flex; align-items: center; justify-content: space-between; gap: 8px; padding: 0 8px; border: 0; border-left: 2px solid transparent; background: transparent; color: #607168; font-size: 10px; text-align: left; cursor: pointer; }
.filter-group > button:hover { background: #f5f8f5; color: var(--forest); }
.filter-group > button.selected { border-left-color: #3f775b; background: #eaf3ed; color: var(--forest); font-weight: 700; }
.filter-group > button:disabled { opacity: .35; cursor: default; }
.filter-group > button small { color: #899890; font-size: 8px; }
.filter-group-hint { margin: 0 4px 7px; color: #92a097; font-size: 8px; line-height: 1.6; }
.family-filter-list { max-height: 190px; overflow-y: auto; }
.filter-chip-grid { display: flex; flex-wrap: wrap; gap: 5px; }
.filter-group .filter-chip-grid button { width: auto; min-height: 27px; gap: 4px; padding: 0 7px; border: 1px solid #dce5de; border-left-width: 1px; font-size: 9px; }
.filter-group .filter-chip-grid button.selected { border-color: #6e9a81; background: #e8f2eb; }
.filter-group select { width: 100%; min-height: 35px; padding: 0 8px; border: 1px solid #d9e2db; background: #fbfcfb; color: #586a60; font-size: 10px; }
.advanced-filters { border-bottom: 1px solid #edf1ed; }
.advanced-filters summary { padding: 12px; color: #53685c; font-size: 10px; font-weight: 700; cursor: pointer; list-style: none; }
.advanced-filters summary::after { float: right; color: #8c9991; content: '+'; }
.advanced-filters[open] summary::after { content: '−'; }
.advanced-filters .filter-group { border-bottom: 0; }
.representative-filter { width: calc(100% - 22px); min-height: 35px; display: flex; align-items: center; justify-content: center; gap: 6px; margin: 12px 11px; border: 1px solid #d6c590; background: #fffaf0; color: #8a6f2a; font-size: 10px; cursor: pointer; }
.representative-filter.selected { border-color: #c49b36; background: #f7e9bb; color: #715718; font-weight: 700; }
.bird-results-panel { min-width: 0; padding-right: 2px; }
.bird-results-heading { display: flex; align-items: end; justify-content: space-between; gap: 15px; margin-bottom: 13px; padding: 13px 2px; border-bottom: 1px solid #dbe4dd; scroll-margin-top: 155px; }
.bird-results-heading h2 { margin: 0; font-size: 21px; }
.bird-results-heading > span { color: #798a80; font-size: 10px; white-space: nowrap; }
.bird-results-heading strong { color: var(--forest); font-size: 17px; }
.bird-search-grid { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 13px; }
.bird-result-card { min-width: 0; overflow: hidden; border: 1px solid var(--line); background: #fff; transition: transform .18s, border-color .18s, box-shadow .18s; }
.bird-result-card:hover { transform: translateY(-2px); border-color: #91b19d; box-shadow: 0 9px 22px rgba(31,58,43,.09); }
.bird-result-card.expanded { grid-column: 1 / -1; transform: none; }
.bird-result-main { width: 100%; display: block; padding: 0; border: 0; background: #fff; text-align: left; cursor: pointer; }
.bird-result-image { position: relative; height: 155px; background: linear-gradient(145deg, #406c58, #213e32); background-position: center; background-size: cover; }
.bird-result-image::after { position: absolute; inset: 65% 0 0; background: linear-gradient(0deg, rgba(17,37,28,.35), transparent); content: ''; }
.bird-result-placeholder { position: absolute; inset: 0; display: flex; align-items: center; justify-content: center; gap: 5px; color: rgba(255,255,255,.74); }
.bird-result-placeholder span { font-size: 22px; font-weight: 700; opacity: .7; }
.bird-result-badge { position: absolute; z-index: 1; top: 10px; left: 10px; padding: 4px 7px; background: rgba(255,255,255,.91); color: #3f6b55; font-size: 8px; font-weight: 700; }
.bird-photo-count { position: absolute; z-index: 1; right: 9px; bottom: 9px; display: inline-flex; align-items: center; gap: 4px; padding: 4px 7px; background: rgba(15,31,24,.72); color: #fff; font-size: 8px; }
.bird-result-copy { padding: 13px; }
.bird-result-copy > p { margin: 0 0 4px; color: #829188; font-size: 8px; }
.bird-result-copy h3 { margin: 0; color: #1d3026; font-size: 17px; }
.bird-result-copy em { display: block; min-height: 15px; margin-top: 4px; color: #78897f; font-family: Georgia, serif; font-size: 9px; }
.bird-result-meta { min-height: 25px; display: flex; flex-wrap: wrap; gap: 4px; margin-top: 9px; }
.bird-result-meta span { display: inline-flex; align-items: center; gap: 3px; padding: 3px 6px; background: #edf4ef; color: #54705f; font-size: 8px; }
.bird-result-footer { display: flex; align-items: center; gap: 5px; margin-top: 10px; padding-top: 9px; border-top: 1px solid #edf1ed; color: #829087; font-size: 8px; }
.bird-result-footer span { padding-right: 6px; border-right: 1px solid #e1e7e2; }
.bird-result-footer svg { margin-left: auto; color: #6e8c7a; }
.bird-gallery-preview { padding: 0 9px 9px; background: #fff; }
.bird-gallery-flow { display: flex; gap: 5px; overflow: hidden; mask-image: linear-gradient(90deg, transparent, #000 7%, #000 93%, transparent); }
.bird-gallery-flow.animated { width: max-content; animation: bird-gallery-stream 18s linear infinite; }
.bird-gallery-flow.animated:hover, .bird-gallery-flow.animated:focus-within { animation-play-state: paused; }
.bird-gallery-flow button { width: 58px; height: 43px; flex: 0 0 58px; overflow: hidden; padding: 0; border: 0; background: #e5eee8; cursor: zoom-in; }
.bird-gallery-flow img { width: 100%; height: 100%; object-fit: cover; }
.bird-gallery-toggle { width: 100%; min-height: 27px; margin-top: 6px; border: 1px solid #d6e1d9; background: #f8fbf8; color: #547160; font-size: 8px; cursor: pointer; }
.bird-gallery-toggle:hover { border-color: #8eae99; color: var(--forest); }
.bird-result-card.expanded .bird-gallery-preview { padding-bottom: 0; }
@keyframes bird-gallery-stream { from { transform: translateX(0); } to { transform: translateX(-50%); } }
@media (prefers-reduced-motion: reduce) { .bird-gallery-flow.animated { animation: none; width: auto; } }
.bird-result-state { min-height: 320px; display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 9px; border: 1px solid var(--line); background: #fff; color: #73847a; font-size: 12px; text-align: center; }
.bird-result-state.is-error { color: #a55040; }
.bird-result-state.empty strong { color: #42584b; font-size: 14px; }
.bird-result-state.empty p { margin: 0 0 8px; color: #8a978f; font-size: 10px; }
.bird-pagination { display: flex; align-items: center; justify-content: center; gap: 15px; padding-top: 22px; color: #6f8176; font-size: 10px; }
.bird-pagination .icon-button:disabled { opacity: .35; cursor: default; }
.page-jump { display: inline-flex; align-items: center; gap: 6px; }
.page-input { width: 52px; padding: 5px 6px; border: 1px solid rgba(0, 0, 0, .16); border-radius: 8px; background: #fff; font-size: 11px; text-align: center; color: #2b3a31; }
.page-input:focus { outline: 2px solid rgba(46, 125, 87, .35); outline-offset: 1px; }
.page-total { font-size: 10px; color: #6f8176; }
.page-go { padding: 5px 10px; border: 1px solid rgba(0, 0, 0, .16); border-radius: 8px; background: #fff; font-size: 10px; cursor: pointer; color: #2b3a31; }
.page-go:disabled { opacity: .35; cursor: default; }
.page-go:not(:disabled):hover { background: #eef5f0; }
@media (max-width: 1040px) {
  .bird-search-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}
@media (max-width: 820px) {
  .bird-search-intro { align-items: start; flex-direction: column; }
  .collection-stats { width: 100%; flex-wrap: wrap; gap: 8px 0; }
  .collection-stats span:first-child { border-left: 0; padding-left: 0; }
  .bird-filter-toggle { display: flex; }
  .bird-search-layout { grid-template-columns: 1fr; }
  .bird-filter-panel { position: fixed; z-index: 45; inset: 0; max-height: none; overflow-y: auto; border: 0; box-shadow: 0 0 40px rgba(17,37,28,.2); transform: translateX(-102%); transition: transform .2s ease; }
  .filters-open .bird-filter-panel { transform: translateX(0); }
  .filter-panel-heading { position: sticky; z-index: 2; top: 0; background: #fff; }
  .filter-panel-heading button { width: 31px; height: 31px; display: grid; place-items: center; }
  .family-filter-list { max-height: none; }
}
@media (max-width: 560px) {
  .bird-search-shell { padding-block: 17px 55px; }
  .bird-search-banner { min-height: 190px; }
  .bird-search-intro { padding: 15px; }
  .bird-search-tools { top: 0; padding: 10px; overflow: visible; }
  .bird-main-search { min-height: 43px; }
  .bird-main-search input { font-size: 11px; }
  .bird-filter-toggle { min-width: 83px; font-size: 11px; }
  .bird-identify-button { min-width: 43px; padding-inline: 10px; font-size: 0; }
  .bird-identify-button svg { width: 18px; height: 18px; }
  .bird-search-layout { margin-top: 10px; }
  .bird-results-heading h2 { font-size: 18px; }
  .bird-search-grid { grid-template-columns: 1fr; gap: 12px; }
  .bird-result-image { height: 196px; }
  .bird-result-card.expanded { grid-column: auto; }
  .bird-search-tools { flex-wrap: wrap; gap: 9px; }
  .bird-main-search { flex: 1 1 100%; min-width: 0; }
  .bird-identify-button { flex: 1 1 auto; min-width: 0; justify-content: center; font-size: 12px; }
  .bird-identify-button svg { width: 16px; height: 16px; }
  .bird-filter-toggle { flex: 0 0 auto; }
  .bird-result-copy { padding: 10px; }
  .bird-result-copy h3 { font-size: 14px; }
  .bird-result-meta { min-height: auto; }
  .bird-result-meta span:nth-child(n+2) { display: none; }
  .bird-result-footer { flex-wrap: wrap; }
  .bird-result-footer svg { display: none; }
  .active-filter-row { padding-inline: 10px; }
}
</style>
