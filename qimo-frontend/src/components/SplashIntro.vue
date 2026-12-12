<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { splashState } from '../utils/splash'

const route = useRoute()
const router = useRouter()

const MIN_MS = 1900
const progress = ref(0)
const armed = ref(false)
const leaving = ref(false)
const loaded = ref(false)
const reduced = matchMedia('(prefers-reduced-motion: reduce)').matches

let rafId = 0
let startAt = 0
let lastPaint = 0
let finishTimer = 0
let enterTimer = 0

const stage = computed(() => {
  const p = progress.value
  if (p >= 100) return '已就绪'
  if (p >= 72) return '整理羽毛'
  if (p >= 42) return '展开翅膀'
  return '唤醒晨光'
})

function stopLoop() {
  if (rafId) cancelAnimationFrame(rafId)
  rafId = 0
}

function paint(pct) {
  const next = Math.min(100, Math.max(0, pct))
  progress.value = Math.round(next)
  if (progress.value >= 100 && !armed.value) armed.value = true
}

function tick(now) {
  if (document.hidden) {
    rafId = requestAnimationFrame(tick)
    return
  }
  if (!lastPaint) lastPaint = now
  // 30fps 足够：进度条只需要肉眼顺滑，不必吃满 60fps
  if (now - lastPaint >= 32) {
    lastPaint = now
    const elapsed = now - startAt
    let next = Math.min(100, (elapsed / MIN_MS) * 100)
    // 资源没就绪就先卡在 92%，就绪后自然走完
    if (!loaded.value) next = Math.min(next, 92)
    paint(Math.max(progress.value, next))
  }
  if (progress.value < 100) rafId = requestAnimationFrame(tick)
  else rafId = 0
}

let loadedAt = 0

function start() {
  stopLoop()
  clearTimeout(finishTimer)
  clearTimeout(enterTimer)
  leaving.value = false
  armed.value = false
  loaded.value = false
  progress.value = 0
  lastPaint = 0
  loadedAt = performance.now()
  startAt = performance.now()
  document.documentElement.style.overflow = 'hidden'
  rafId = requestAnimationFrame(tick)

  // 资源就绪只是“允许到 100”，真正满格仍由时间线推进
  const img = new Image()
  img.src = '/image/splash-orb.webp'
  const settle = () => {
    if (!loaded.value) loadedAt = performance.now()
    loaded.value = true
  }
  Promise.all([
    img.decode ? img.decode().catch(() => {}) : Promise.resolve(),
    document.fonts ? document.fonts.ready.catch(() => {}) : Promise.resolve()
  ]).then(settle)
  // 兜底：2.4s 后无论如何都允许满格
  finishTimer = window.setTimeout(settle, 2400)
}

function enter(force = false) {
  if (leaving.value) return
  if (!armed.value && !force) {
    // 未满：先瞬间补满再进
    loaded.value = true
    paint(100)
    enterTimer = window.setTimeout(() => finishEnter(), 180)
    return
  }
  finishEnter()
}

function finishEnter() {
  leaving.value = true
  document.documentElement.style.overflow = ''
  window.setTimeout(() => {
    splashState.visible = false
    leaving.value = false
    // 开屏过完落在首页
    if (route.path !== '/') router.push('/')
  }, 760)
}

function onTap() {
  if (leaving.value) return
  enter()
}

function onKey(event) {
  if (event.key === 'Escape' || event.key === 'Enter' || event.key === ' ') {
    event.preventDefault()
    onTap()
  }
}

watch(() => splashState.runId, () => {
  if (splashState.visible) start()
})

onMounted(() => {
  window.addEventListener('keydown', onKey)
  if (splashState.visible) start()
})

onBeforeUnmount(() => {
  window.removeEventListener('keydown', onKey)
  stopLoop()
  clearTimeout(finishTimer)
  clearTimeout(enterTimer)
  document.documentElement.style.overflow = ''
})
</script>

<template>
  <div
    v-if="splashState.visible"
    class="splash"
    :class="{ 'is-armed': armed, 'is-leaving': leaving, 'is-reduced': reduced }"
    role="dialog"
    aria-label="进入羽翼守望者"
    tabindex="0"
    @click="onTap"
  >
    <div class="splash-veil" aria-hidden="true"></div>

    <div class="splash-inner">
      <div class="lens">
        <span class="ring ring-a" aria-hidden="true"></span>
        <span class="ring ring-b" aria-hidden="true"></span>
        <div class="lens-frame">
          <img src="/image/splash-orb.webp" alt="珠颈斑鸠" decoding="async" />
        </div>
      </div>

      <h1 class="splash-title">羽翼守望者</h1>
      <p class="splash-sub">WINGWATCH · FIELD NOTES</p>

      <div class="splash-bar" role="progressbar" :aria-valuenow="progress" aria-valuemin="0" aria-valuemax="100">
        <i :style="{ transform: `scaleX(${progress / 100})` }"></i>
      </div>
      <div class="splash-meta"><span>{{ stage }}</span><span>{{ progress }}%</span></div>

      <p class="splash-hint">{{ armed ? '点击任意处进入' : '点击任意处可加速进入' }}</p>
    </div>
  </div>
</template>

<style scoped>
.splash {
  position: fixed;
  inset: 0;
  z-index: 3000;
  display: grid;
  place-items: center;
  cursor: pointer;
  background:
    radial-gradient(58% 52% at 50% 42%, rgba(18, 56, 47, .78) 0%, rgba(5, 16, 18, .94) 72%),
    #05100e;
  transition: opacity .7s cubic-bezier(.22, .9, .24, 1), transform .7s cubic-bezier(.22, .9, .24, 1);
  contain: strict;
}

.splash.is-leaving { opacity: 0; transform: scale(1.035); pointer-events: none; }

.splash-veil {
  position: absolute;
  inset: 0;
  background:
    radial-gradient(46% 34% at 50% 46%, rgba(255, 208, 152, .16), transparent 70%),
    radial-gradient(70% 60% at 50% 50%, transparent 40%, rgba(2, 10, 9, .55) 100%);
  pointer-events: none;
}

.splash-inner {
  position: relative;
  display: grid;
  justify-items: center;
  gap: 18px;
  padding: 24px;
  text-align: center;
  color: #f6efe2;
}

.lens { position: relative; width: min(46vw, 272px); aspect-ratio: 1; display: grid; place-items: center; }

.lens-frame {
  position: absolute;
  inset: 0;
  display: grid;
  place-items: center;
  border-radius: 50%;
  overflow: hidden;
  border: 1px solid rgba(255, 255, 255, .5);
  box-shadow: 0 26px 64px -24px rgba(2, 16, 14, .9), inset 0 1px 0 rgba(255, 255, 255, .55);
  animation: lensIn 1.4s cubic-bezier(.22, .9, .24, 1) both;
  will-change: transform, opacity;
  isolation: isolate;
}

.lens-frame img {
  width: 88%;
  height: 88%;
  object-fit: contain;
  object-position: 50% 50%;
  display: block;
}

.ring {
  position: absolute;
  border-radius: 50%;
  pointer-events: none;
}

.ring-a {
  inset: -18px;
  border: 1px solid rgba(255, 255, 255, .14);
  animation: pulseRing 6s ease-in-out infinite;
}

.ring-b {
  inset: -40px;
  border: 1px dashed rgba(255, 233, 190, .22);
  animation: spin 120s linear infinite;
}

.splash-title {
  margin: 4px 0 0;
  font-family: "Noto Serif SC", "Songti SC", serif;
  font-weight: 400;
  color: #f7f0e3 !important;
  font-size: clamp(26px, 3.4vw, 38px);
  letter-spacing: .18em;
  text-indent: .18em;
  text-shadow: 0 2px 30px rgba(4, 20, 16, .5);
}

.splash-sub {
  margin: 0;
  font-size: 10px;
  letter-spacing: .44em;
  text-indent: .44em;
  text-transform: uppercase;
  color: rgba(255, 246, 228, .58);
}

.splash-bar {
  width: min(64vw, 292px);
  height: 3px;
  border-radius: 2px;
  background: rgba(255, 255, 255, .16);
  overflow: hidden;
}

.splash-bar i {
  display: block;
  height: 100%;
  transform-origin: 0 50%;
  background: linear-gradient(90deg, rgba(255, 214, 168, .25), #f2c98a 45%, #fff1d4);
  will-change: transform;
}

.splash-meta {
  display: flex;
  justify-content: space-between;
  width: min(64vw, 292px);
  margin-top: -8px;
  font-size: 10px;
  letter-spacing: .22em;
  color: rgba(255, 246, 228, .55);
  font-variant-numeric: tabular-nums;
}

.splash-hint {
  margin: 6px 0 0;
  font-size: 11px;
  letter-spacing: .2em;
  color: rgba(255, 246, 228, .46);
  transition: color .3s;
}

.splash.is-armed .splash-hint { color: rgba(255, 240, 214, .82); }

@keyframes lensIn {
  from { opacity: 0; transform: scale(.88) rotate(-5deg); }
  to { opacity: 1; transform: none; }
}

@keyframes pulseRing {
  0%, 100% { transform: scale(1); opacity: .55; }
  50% { transform: scale(1.028); opacity: 1; }
}

@keyframes spin { to { transform: rotate(360deg); } }

.is-reduced .ring-a,
.is-reduced .ring-b,
.is-reduced .lens-frame { animation: none; }

@media (max-width: 560px) {
  .splash-inner { gap: 14px; }
  .lens { width: min(58vw, 232px); }
  .splash-hint { letter-spacing: .14em; }
}
</style>
