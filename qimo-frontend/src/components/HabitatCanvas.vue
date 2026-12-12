<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { ArrowLeft, ArrowRight, Compass } from 'lucide-vue-next'
import { HABITAT_ZONES as ZONES, VIEW_W, VIEW_H } from '../utils/habitatZones'

const props = defineProps({
  live: { type: Boolean, default: false },
  counts: { type: Object, default: () => ({}) }
})
const emit = defineEmits(['select', 'exit'])

const active = ref(null)
const pinned = ref([])
const showAll = ref(false)
const railOpen = ref(false)
let railTimer = 0

const countOf = (code) => props.counts?.[code] || 0
const total = computed(() => ZONES.reduce((sum, zone) => sum + countOf(zone.code), 0))
const pinnedSet = computed(() => new Set(pinned.value))
const visiblePins = computed(() => {
  if (showAll.value) return ZONES
  return ZONES.filter((zone) => pinnedSet.value.has(zone.code) || active.value?.code === zone.code)
})

function openRail() {
  clearTimeout(railTimer)
  railOpen.value = true
}
function closeRailSoon() {
  clearTimeout(railTimer)
  railTimer = window.setTimeout(() => { railOpen.value = false }, 260)
}
function togglePin(code) {
  pinned.value = pinnedSet.value.has(code)
    ? pinned.value.filter((item) => item !== code)
    : [...pinned.value, code]
}
function pick(zone) {
  emit('select', zone.code)
}

const zoomStyle = computed(() => (props.live && active.value
  ? { '--cx': active.value.cx + 'px', '--cy': active.value.cy + 'px' }
  : {}))

const tipStyle = computed(() => {
  const zone = active.value
  if (!zone) return {}
  const raw = (zone.cx / VIEW_W) * 100
  const left = Math.min(86, Math.max(14, raw))
  const top = (zone.cy / VIEW_H) * 100
  return {
    left: left + '%',
    top: top + '%',
    '--arrow': raw === left ? '50%' : raw < left ? '16%' : '84%'
  }
})

function onKey(event) {
  if (event.key === 'Escape' && props.live) emit('exit')
}

watch(() => props.live, (value) => {
  document.documentElement.style.overflow = value ? 'hidden' : ''
  if (!value) {
    active.value = null
    pinned.value = []
    showAll.value = false
    railOpen.value = false
  }
}, { immediate: true })

onMounted(() => {
  window.addEventListener('keydown', onKey)
  const params = new URLSearchParams(location.search)
  const wanted = params.get('zone')
  if (wanted) active.value = ZONES.find((zone) => zone.code === wanted) || null
  if (params.has('rail')) railOpen.value = true
  if (params.has('all')) showAll.value = true
})

onBeforeUnmount(() => {
  window.removeEventListener('keydown', onKey)
  clearTimeout(railTimer)
  document.documentElement.style.overflow = ''
})
</script>

<template>
  <div class="habitat-canvas" :class="{ 'is-live': live }" aria-hidden="false">
    <div class="canvas-frame">
      <img class="canvas-map" src="/image/habitat-map.jpg" alt="手绘生态地图：雪山、森林、河流、湖泊、湿地、农田、荒漠、城市与海岸" decoding="async" />
      <span class="canvas-paper" aria-hidden="true"></span>
      <span class="canvas-scrim" aria-hidden="true"></span>

      <svg
        class="canvas-svg"
        :class="{ 'is-live': live }"
        :viewBox="`0 0 ${VIEW_W} ${VIEW_H}`"
        preserveAspectRatio="none"
        aria-hidden="true"
      >
        <defs>
          <template v-for="zone in ZONES" :key="'mask-' + zone.code">
            <mask :id="'canvas-mask-' + zone.code" maskUnits="userSpaceOnUse" x="0" y="0" :width="VIEW_W" :height="VIEW_H">
              <rect x="0" y="0" :width="VIEW_W" :height="VIEW_H" fill="black" />
              <template v-for="(s, i) in zone.shapes" :key="zone.code + '-m' + i">
                <ellipse
                  v-if="s.type === 'ellipse'"
                  :cx="s.cx" :cy="s.cy" :rx="s.rx" :ry="s.ry"
                  fill="white" filter="url(#canvas-soft)"
                />
                <path
                  v-else
                  :d="s.d"
                  :fill="s.w ? 'none' : 'white'"
                  :stroke="s.w ? 'white' : 'none'"
                  :stroke-width="s.w || 0"
                  stroke-linecap="round"
                  stroke-linejoin="round"
                  filter="url(#canvas-soft)"
                />
              </template>
            </mask>
          </template>
          <filter id="canvas-soft" x="-15%" y="-15%" width="130%" height="130%">
            <feGaussianBlur stdDeviation="5" />
          </filter>
        </defs>

        <g v-if="live && active" class="canvas-zoom" :mask="`url(#canvas-mask-${active.code})`" :style="zoomStyle">
          <image href="/image/habitat-map.jpg" x="0" y="0" :width="VIEW_W" :height="VIEW_H" preserveAspectRatio="none" />
        </g>

        <g v-if="live && active" class="canvas-outline">
          <template v-for="(s, i) in active.shapes" :key="'o' + i">
            <ellipse
              v-if="s.type === 'ellipse'"
              :cx="s.cx" :cy="s.cy" :rx="s.rx" :ry="s.ry"
            />
            <path
              v-else
              :d="s.d"
              :fill="s.w ? 'none' : 'none'"
              :stroke-width="s.w ? (s.w + 3) : 0"
              stroke-linecap="round"
            />
          </template>
        </g>

        <g
          v-for="zone in (live ? ZONES : [])"
          :key="zone.code"
          class="canvas-zone"
          role="button"
          tabindex="0"
          :aria-label="`${zone.name}，${countOf(zone.code)} 种，查看图鉴`"
          @mouseenter="active = zone"
          @mouseleave="active = null"
          @focus="active = zone"
          @blur="active = null"
          @click="pick(zone)"
          @keydown.enter.prevent="pick(zone)"
          @keydown.space.prevent="pick(zone)"
        >
          <template v-for="(s, i) in zone.shapes" :key="zone.code + '-h' + i">
            <ellipse v-if="s.type === 'ellipse'" class="canvas-hit" :cx="s.cx" :cy="s.cy" :rx="s.rx" :ry="s.ry" />
            <path v-else class="canvas-hit" :d="s.d" :stroke-width="s.w || 0" stroke-linecap="round" />
          </template>
        </g>

        <g
          v-for="zone in (live ? visiblePins : [])"
          :key="'pin-' + zone.code"
          class="canvas-pin"
          :class="{ 'is-active': active?.code === zone.code }"
          :transform="`translate(${zone.cx} ${zone.cy})`"
          role="button"
          tabindex="0"
          :aria-label="`打开 ${zone.name} 图鉴`"
          @mouseenter="active = zone"
          @click.stop="pick(zone)"
          @keydown.enter.prevent="pick(zone)"
        >
          <circle class="canvas-pin__halo" r="13" />
          <circle class="canvas-pin__dot" r="4.4" />
        </g>
      </svg>

      <Transition name="canvas-tip">
        <div v-if="live && active" class="canvas-tip" :style="tipStyle" aria-hidden="true">
          <p class="canvas-tip__kicker">HABITAT</p>
          <h4 class="canvas-tip__name">{{ active.name }}<span>{{ countOf(active.code) }} 种</span></h4>
          <p class="canvas-tip__desc">{{ active.desc }}</p>
          <span class="canvas-tip__go">查看图鉴 <ArrowRight :size="13" /></span>
        </div>
      </Transition>
    </div>

    <template v-if="live">
      <button type="button" class="canvas-exit" @click="emit('exit')">
        <ArrowLeft :size="15" /> 回到列表
      </button>
      <p class="canvas-hint">悬停放大 · 点击进入该栖息地图鉴 · Esc 退出</p>

      <div class="canvas-edge" aria-hidden="true" @pointerenter="openRail"></div>
      <aside class="canvas-rail" :class="{ 'is-open': railOpen }" @pointerenter="openRail" @pointerleave="closeRailSoon">
        <button type="button" class="canvas-rail__tab" aria-label="栖息地锚点" @focus="openRail">
          <Compass :size="17" />
        </button>
        <div class="canvas-rail__panel">
          <p class="canvas-rail__title">栖息地锚点<small>点亮后贴到地图上 · 共 {{ total }} 条关联</small></p>

          <button
            type="button"
            class="canvas-switch"
            :class="{ 'is-on': showAll }"
            role="switch"
            :aria-checked="showAll"
            @click="showAll = !showAll"
          >
            <span>显示全部锚点</span>
            <i aria-hidden="true"><b></b></i>
          </button>

          <ul>
            <li v-for="zone in ZONES" :key="'rail-' + zone.code">
              <button
                type="button"
                class="canvas-rail__item"
                :class="{ 'is-on': pinnedSet.has(zone.code) }"
                @click="togglePin(zone.code)"
              >
                <i :style="{ background: zone.tone }" aria-hidden="true"></i>
                <span>{{ zone.name }}</span>
                <em>{{ countOf(zone.code) }}</em>
              </button>
            </li>
          </ul>
        </div>
      </aside>
    </template>
  </div>
</template>

<style scoped>
.habitat-canvas {
  position: fixed;
  inset: 0;
  z-index: 0;
  overflow: hidden;
  pointer-events: none;
}

/* live 时只让热区、锚点、按钮接管指针，其余空白处不挡页面 */
.habitat-canvas.is-live { pointer-events: auto; }
.habitat-canvas.is-live .canvas-map,
.habitat-canvas.is-live .canvas-paper,
.habitat-canvas.is-live .canvas-scrim { pointer-events: none; }

.canvas-frame {
  position: absolute;
  left: 50%;
  top: 50%;
  transform: translate(-50%, -50%);
  width: max(100vw, calc(100vh * 1.7799));
  height: max(100vh, calc(100vw / 1.7799));
  transition: transform .8s cubic-bezier(.22, .9, .24, 1);
}

.habitat-canvas.is-live .canvas-frame { transform: translate(-50%, -50%) scale(1.015); }

.canvas-map {
  width: 100%;
  height: 100%;
  object-fit: cover;
  opacity: 1;
  transition: opacity .7s ease;
  user-select: none;
  -webkit-user-drag: none;
}

.habitat-canvas.is-live .canvas-map { opacity: 1; filter: none; }

.canvas-paper {
  position: absolute;
  inset: 0;
  background: linear-gradient(180deg, rgba(247, 243, 233, .26), rgba(247, 243, 233, .34) 40%, rgba(247, 243, 233, .42));
  transition: opacity .7s ease;
}

.habitat-canvas.is-live .canvas-paper { opacity: 0; }

.canvas-scrim {
  position: absolute;
  inset: 0;
  opacity: 0;
  background:
    radial-gradient(130% 100% at 50% 45%, rgba(6, 20, 15, 0) 46%, rgba(6, 20, 15, .38) 100%),
    linear-gradient(180deg, rgba(6, 20, 15, .46), rgba(6, 20, 15, 0) 18%, rgba(6, 20, 15, 0) 82%, rgba(6, 20, 15, .5));
  transition: opacity .7s ease;
}

.habitat-canvas.is-live .canvas-scrim { opacity: 1; }

.canvas-svg {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
}

.canvas-hit {
  fill: rgba(0, 0, 0, .001);
  stroke: rgba(0, 0, 0, .001);
  fill-rule: evenodd;
  cursor: pointer;
}

.canvas-zoom {
  transform-box: view-box;
  transform-origin: 0 0;
  pointer-events: none;
  filter: saturate(1.06) contrast(1.02);
  animation: canvasZoom .46s cubic-bezier(.22, .9, .24, 1) both;
}

.canvas-outline {
  pointer-events: none;
  fill: none;
  stroke: rgba(255, 252, 240, .55);
  stroke-width: 2.2;
  stroke-dasharray: 9 7;
  filter: drop-shadow(0 0 2px rgba(20, 60, 44, .45));
  animation: canvasOutline .5s ease both;
}

@keyframes canvasOutline {
  from { opacity: 0; }
  to { opacity: 1; }
}

@keyframes canvasZoom {
  from { transform: translate(var(--cx), var(--cy)) scale(1) translate(calc(-1 * var(--cx)), calc(-1 * var(--cy))); }
  to { transform: translate(var(--cx), var(--cy)) scale(1.26) translate(calc(-1 * var(--cx)), calc(-1 * var(--cy))); }
}

.canvas-pin { cursor: pointer; }

.canvas-pin__halo {
  fill: rgba(255, 253, 246, .62);
  stroke: rgba(30, 106, 74, .65);
  stroke-width: 1.2;
  transition: r .22s ease, fill .22s ease, stroke .22s ease;
}

.canvas-pin__dot { fill: #1e6a4a; transition: r .22s ease, fill .22s ease; }

.canvas-pin:hover .canvas-pin__halo,
.canvas-pin.is-active .canvas-pin__halo {
  r: 18;
  fill: rgba(255, 248, 228, .95);
  stroke: #b08a4a;
  stroke-width: 1.8;
}

.canvas-pin:hover .canvas-pin__dot,
.canvas-pin.is-active .canvas-pin__dot { r: 6; fill: #b08a4a; }

.canvas-tip {
  position: absolute;
  z-index: 3;
  transform: translate(-50%, calc(-100% - 22px));
  min-width: 200px;
  max-width: 250px;
  padding: 15px 17px 14px;
  border-radius: 14px;
  background: rgba(250, 247, 238, .97);
  border: 1px solid rgba(30, 106, 74, .2);
  box-shadow: 0 20px 48px rgba(4, 18, 13, .3);
  pointer-events: none;
}

.canvas-tip::after {
  content: "";
  position: absolute;
  left: var(--arrow, 50%);
  bottom: -6px;
  width: 11px;
  height: 11px;
  margin-left: -5.5px;
  background: inherit;
  border-right: 1px solid rgba(30, 106, 74, .2);
  border-bottom: 1px solid rgba(30, 106, 74, .2);
  transform: rotate(45deg);
}

.canvas-tip__kicker {
  margin: 0 0 4px;
  font-size: 10px;
  letter-spacing: .18em;
  color: #7a8a80;
}

.canvas-tip__name {
  margin: 0 0 4px;
  display: flex;
  align-items: baseline;
  gap: 8px;
  font-family: var(--font-display, "Noto Serif SC", serif);
  font-size: 20px;
  color: #12211a;
}

.canvas-tip__name span { font-family: var(--font-body, system-ui, sans-serif); font-size: 12px; color: #1e6a4a; }
.canvas-tip__desc { margin: 0 0 8px; font-size: 12px; line-height: 1.6; color: #6d7d73; }
.canvas-tip__go { display: inline-flex; align-items: center; gap: 4px; font-size: 12px; color: #1e6a4a; }

.canvas-tip-enter-active,
.canvas-tip-leave-active { transition: opacity .18s ease, transform .18s ease; }
.canvas-tip-enter-from,
.canvas-tip-leave-to { opacity: 0; transform: translate(-50%, calc(-100% - 12px)); }

.canvas-exit {
  position: fixed;
  left: clamp(18px, 3vw, 40px);
  top: clamp(88px, 11vh, 112px);
  z-index: 4;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 9px 15px;
  border-radius: 999px;
  border: 1px solid rgba(242, 239, 228, .3);
  background: rgba(12, 30, 24, .55);
  color: #f4f0e3;
  font-size: 13px;
  cursor: pointer;
  backdrop-filter: blur(10px);
  transition: background .2s ease, border-color .2s ease;
}

.canvas-exit:hover { background: rgba(18, 44, 34, .78); border-color: rgba(242, 239, 228, .55); }

.canvas-hint {
  position: fixed;
  left: 50%;
  bottom: 18px;
  z-index: 4;
  transform: translateX(-50%);
  margin: 0;
  padding: 7px 14px;
  border-radius: 999px;
  background: rgba(12, 30, 24, .5);
  color: rgba(244, 240, 227, .82);
  font-size: 12px;
  letter-spacing: .02em;
  backdrop-filter: blur(8px);
  white-space: nowrap;
}

.canvas-edge {
  position: fixed;
  top: 0;
  right: 0;
  bottom: 0;
  width: 96px;
  z-index: 4;
}

.canvas-rail {
  position: fixed;
  top: 50%;
  right: 0;
  z-index: 5;
  display: flex;
  align-items: center;
  transform: translate(100%, -50%);
  transition: transform .34s cubic-bezier(.22, .9, .24, 1);
}

.canvas-rail.is-open { transform: translate(0, -50%); }

.canvas-rail__tab {
  display: grid;
  place-items: center;
  width: 34px;
  height: 74px;
  border-radius: 14px 0 0 14px;
  border: 1px solid rgba(242, 239, 228, .22);
  border-right: none;
  background: rgba(12, 30, 24, .72);
  color: rgba(242, 239, 228, .85);
  cursor: pointer;
  backdrop-filter: blur(10px);
}

.canvas-rail__panel {
  width: 216px;
  max-height: 68vh;
  overflow-y: auto;
  padding: 14px 12px;
  border-radius: 16px 0 0 16px;
  border: 1px solid rgba(242, 239, 228, .18);
  border-right: none;
  background: rgba(12, 30, 24, .84);
  box-shadow: -18px 0 46px rgba(0, 0, 0, .35);
  backdrop-filter: blur(8px);
}

.canvas-rail__title {
  margin: 0 0 10px;
  display: flex;
  flex-direction: column;
  gap: 3px;
  font-size: 13px;
  color: rgba(242, 239, 228, .92);
}

.canvas-rail__title small { font-size: 11px; color: rgba(242, 239, 228, .5); }

.canvas-rail__panel ul { display: grid; gap: 2px; margin: 0; padding: 0; list-style: none; }

.canvas-rail__item {
  display: flex;
  align-items: center;
  gap: 8px;
  width: 100%;
  padding: 7px 9px;
  border: 1px solid transparent;
  border-radius: 9px;
  background: transparent;
  color: rgba(242, 239, 228, .84);
  font-size: 13px;
  text-align: left;
  cursor: pointer;
  transition: background .18s ease, border-color .18s ease;
}

.canvas-rail__item i { width: 8px; height: 8px; border-radius: 50%; flex: none; }
.canvas-rail__item em { margin-left: auto; font-style: normal; font-size: 12px; color: rgba(242, 239, 228, .5); }
.canvas-rail__item:hover { background: rgba(242, 239, 228, .1); }
.canvas-rail__item.is-on { background: rgba(176, 138, 74, .24); border-color: rgba(214, 186, 133, .55); color: #fdf8ea; }

.canvas-switch {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  width: 100%;
  margin: 0 0 10px;
  padding: 8px 10px;
  border-radius: 10px;
  border: 1px solid rgba(242, 239, 228, .16);
  background: rgba(242, 239, 228, .06);
  color: rgba(242, 239, 228, .88);
  font-size: 12.5px;
  cursor: pointer;
  transition: background .18s ease, border-color .18s ease;
}

.canvas-switch:hover { background: rgba(242, 239, 228, .12); }

.canvas-switch i {
  position: relative;
  flex: none;
  width: 34px;
  height: 18px;
  border-radius: 999px;
  background: rgba(242, 239, 228, .22);
  transition: background .2s ease;
}

.canvas-switch i b {
  position: absolute;
  top: 2px;
  left: 2px;
  width: 14px;
  height: 14px;
  border-radius: 50%;
  background: rgba(255, 253, 246, .9);
  transition: transform .2s cubic-bezier(.22, .9, .24, 1);
}

.canvas-switch.is-on { border-color: rgba(214, 186, 133, .55); background: rgba(176, 138, 74, .22); }
.canvas-switch.is-on i { background: #b08a4a; }
.canvas-switch.is-on i b { transform: translateX(16px); }

@media (prefers-reduced-motion: reduce) {
  .canvas-frame,
  .canvas-map,
  .canvas-paper,
  .canvas-scrim,
  .canvas-rail,
  .canvas-tip-enter-active,
  .canvas-tip-leave-active { transition: none; }
  .canvas-zoom { animation: none; }
}
</style>
