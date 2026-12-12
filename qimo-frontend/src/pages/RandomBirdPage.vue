<script setup>
import { computed, onBeforeUnmount, onMounted, ref, shallowRef } from 'vue'
import { useRouter } from 'vue-router'
import { ArrowRight, Bird, RefreshCw, Shuffle, Sparkles, X } from 'lucide-vue-next'
import { api } from '../api.js'

const router = useRouter()

const stage = ref(null)
const canvas = ref(null)
const tooltip = ref(null)
const loading = ref(true)
const errorText = ref('')
const pool = shallowRef([])
const hovered = ref(null)
const jumping = ref(false)
const dragging = ref(false)

/* 选中态：节点卡片 + 详情面板 */
const cardEl = ref(null)
const selectedNode = shallowRef(null)
const selectedBird = shallowRef(null)
const detailOpen = ref(false)

/* 重组动画：idle → out（解体）→ in（重组） */
const morph = { state: 'idle', t: 0, pending: null, frozen: false }
const morphing = ref(false)

const cardImage = computed(() => {
  const bird = selectedBird.value
  if (!bird) return ''
  const shot = bird.imageUrl || bird.previewPhotos?.[0]?.url || ''
  return shot || ''
})

function overview(bird) {
  if (!bird) return ''
  const text = (bird.description || '').replace(/\s+/g, ' ').trim()
  if (!text) return `${bird.orderName || ''}${bird.familyName || ''}的一种鸟。`
  return text.length > 58 ? `${text.slice(0, 58)}…` : text
}

function selectNode(node) {
  if (!node) return
  if (!node.bird) node.bird = randomBird()
  selectedNode.value = node
  selectedBird.value = node.bird
  detailOpen.value = false
}

function clearSelection() {
  selectedNode.value = null
  selectedBird.value = null
  detailOpen.value = false
}

function openDetail() {
  if (selectedBird.value) detailOpen.value = true
}

function closeDetail() {
  detailOpen.value = false
}

function goDetailPage() {
  const bird = selectedBird.value
  if (bird) goBird(bird)
}

/** 把小卡贴到节点的屏幕位置，超出边界时换到另一侧 */
function placeCard(p) {
  const el = cardEl.value
  if (!el) return
  const cw = el.offsetWidth || 300
  const ch = el.offsetHeight || 190
  let x = p.x + 26
  let y = p.y - ch * 0.45
  if (x + cw > W - 16) x = p.x - cw - 26
  x = Math.max(14, Math.min(W - cw - 14, x))
  y = Math.max(14, Math.min(H - ch - 14, y))
  el.style.transform = `translate3d(${x.toFixed(1)}px, ${y.toFixed(1)}px, 0)`
}

const counts = ref(0)

/* ---------------- 三维世界 ---------------- */
let ctx = null
let raf = 0
let ro = null
let dpr = 1
let W = 0
let H = 0
let nodes = []
let edges = []
let pulses = []
let ripples = []
let lastTs = 0
let paused = false

const cam = {
  yaw: -0.72,
  pitch: 0.46,
  yawT: -0.72,
  pitchT: 0.46,
  dist: 980,
  distT: 980,
  fov: 900
}

const pointer = { x: -9999, y: -9999, active: false, down: false, moved: 0, lastX: 0, lastY: 0 }
let hoverNode = null

const reduceMotion = typeof window !== 'undefined'
  && window.matchMedia
  && window.matchMedia('(prefers-reduced-motion: reduce)').matches

const COLORS = { mint: '124, 231, 196', gold: '231, 212, 172', sea: '152, 214, 196' }

function birdByIndex(i) {
  const list = pool.value
  if (!list.length) return null
  return list[i % list.length]
}

function randomUnit() {
  const u = Math.random() * 2 - 1
  const theta = Math.random() * Math.PI * 2
  const r = Math.sqrt(Math.max(0, 1 - u * u))
  return { x: Math.cos(theta) * r, y: u, z: Math.sin(theta) * r }
}

function randomBird() {
  const list = pool.value
  if (!list.length) return null
  return list[Math.floor(Math.random() * list.length)]
}

/** 斐波那契球面：让每层节点均匀铺在球壳上，看起来才有立体感 */
function fibSphere(count, radius, yScale = 1) {
  const out = []
  const golden = Math.PI * (3 - Math.sqrt(5))
  for (let i = 0; i < count; i += 1) {
    const y = 1 - (i / Math.max(1, count - 1)) * 2
    const r = Math.sqrt(Math.max(0, 1 - y * y))
    const theta = golden * i
    out.push({
      x: Math.cos(theta) * r * radius,
      y: y * radius * yScale,
      z: Math.sin(theta) * r * radius
    })
  }
  return out
}

const orderRing = ref([])
const hoverOrder = ref('')
const focusOrder = ref('')

function build() {
  const compact = W < 760
  const scale = compact ? 0.62 : 1
  const base = Math.min(W, H) * (compact ? 0.30 : 0.42)

  nodes = []
  edges = []
  pulses = []
  ripples = []

  // 三层球壳：内层 = 目（枢纽），中层 = 科，外层 = 种 / 遇见（鸟）
  const shells = [
    { count: compact ? 7 : 11, radius: base * 0.42, bird: false, hub: true },
    { count: compact ? 10 : 17, radius: base * 0.72, bird: false, hub: false },
    { count: compact ? 16 : 24, radius: base * 1.02, bird: true, hub: false },
    { count: compact ? 12 : 18, radius: base * 1.24, bird: true, hub: false }
  ]

  shells.forEach((shell, si) => {
    const pts = fibSphere(shell.count, shell.radius, 0.92)
    pts.forEach((p, i) => {
      const jitter = shell.hub ? 0 : 10 * scale
      const bird = shell.bird ? birdByIndex(nodes.length) : null
      nodes.push({
        x: p.x + (Math.random() - 0.5) * jitter,
        y: p.y + (Math.random() - 0.5) * jitter,
        z: p.z + (Math.random() - 0.5) * jitter,
        ax: p.x,
        ay: p.y,
        az: p.z,
        ox: 0,
        oy: 0,
        oz: 0,
        shell: si,
        r: (shell.bird ? 4.4 : shell.hub ? 5.2 : 3.2) * (compact ? 0.92 : 1),
        bird,
        order: bird?.orderName || '',
        seed: Math.random() * Math.PI * 2,
        hue: shell.hub ? 'mint' : shell.bird ? 'gold' : 'sea',
        dir: randomUnit(),
        delay: Math.random() * 0.18,
        spread: 0.9 + Math.random() * 0.7
      })
    })
  })

  const orderCount = new Map()
  nodes.forEach((n) => {
    if (!n.order) return
    orderCount.set(n.order, (orderCount.get(n.order) || 0) + 1)
  })
  orderRing.value = [...orderCount.entries()]
    .map(([name, count]) => ({ name, count }))
    .sort((a, b) => b.count - a.count)
    .slice(0, 14)

  const byShell = shells.map((_, si) => nodes.filter((n) => n.shell === si))

  // 层内近邻连线
  byShell.forEach((group, si) => {
    group.forEach((n) => {
      const near = group
        .filter((m) => m !== n)
        .map((m) => ({ m, d: Math.hypot(m.ax - n.ax, m.ay - n.ay, m.az - n.az) }))
        .sort((a, b) => a.d - b.d)
        .slice(0, si === 0 ? 3 : 2)
      near.forEach(({ m, d }) => {
        if (edges.some((e) => (e.a === n && e.b === m) || (e.a === m && e.b === n))) return
        edges.push({ a: n, b: m, w: 0.5, len: d })
      })
    })
  })

  // 跨层连线：内层枢纽向中层辐射，中层向鸟层辐射
  for (let si = 0; si < byShell.length - 1; si += 1) {
    const inner = byShell[si]
    const outer = byShell[si + 1]
    inner.forEach((n, idx) => {
      const links = si === 0 ? 4 : 2
      for (let k = 0; k < links; k += 1) {
        const m = outer[(idx * 3 + k * 5) % outer.length]
        if (!m) continue
        if (edges.some((e) => (e.a === n && e.b === m) || (e.a === m && e.b === n))) continue
        edges.push({
          a: n,
          b: m,
          w: 0.75,
          len: Math.hypot(m.ax - n.ax, m.ay - n.ay, m.az - n.az)
        })
      }
    })
  }

  // 少量长程连线，让拓扑更像神经网
  const longCount = compact ? 6 : 16
  for (let i = 0; i < longCount; i += 1) {
    const a = nodes[Math.floor(Math.random() * nodes.length)]
    const b = nodes[Math.floor(Math.random() * nodes.length)]
    if (a === b || Math.abs(a.shell - b.shell) < 2) continue
    edges.push({
      a,
      b,
      w: 0.22,
      long: true,
      len: Math.hypot(b.ax - a.ax, b.ay - a.ay, b.az - a.az)
    })
  }

  counts.value = nodes.filter((n) => n.bird).length

  if (!reduceMotion) {
    const total = compact ? 10 : 20
    for (let i = 0; i < total; i += 1) spawnPulse()
  }
}

function spawnPulse() {
  if (!edges.length) return
  const edge = edges[Math.floor(Math.random() * edges.length)]
  pulses.push({ edge, t: Math.random(), speed: 0.0035 + Math.random() * 0.007 })
}

function resize() {
  const el = stage.value
  const cvs = canvas.value
  if (!el || !cvs) return
  dpr = Math.min(2, window.devicePixelRatio || 1)
  W = el.clientWidth
  H = el.clientHeight
  cvs.width = Math.round(W * dpr)
  cvs.height = Math.round(H * dpr)
  cvs.style.width = `${W}px`
  cvs.style.height = `${H}px`
  ctx = cvs.getContext('2d')
  ctx.setTransform(dpr, 0, 0, dpr, 0, 0)
  build()
  render(0, true)
}

/* 3D → 屏幕：先偏航/俯仰旋转，再做透视投影 */
function project(x, y, z) {
  const cy = Math.cos(cam.yaw)
  const sy = Math.sin(cam.yaw)
  const cp = Math.cos(cam.pitch)
  const sp = Math.sin(cam.pitch)

  const x1 = x * cy - z * sy
  const z1 = x * sy + z * cy
  const y2 = y * cp - z1 * sp
  const z2 = y * sp + z1 * cp

  const depth = z2 + cam.dist
  const persp = cam.fov / Math.max(120, depth)
  return {
    x: W / 2 + x1 * persp,
    y: H / 2 + y2 * persp,
    z: z2,
    s: persp,
    depth
  }
}

/** 变形进度：out 时向外炸开并淡出，in 时从外面收拢并淡入 */
function morphState(n) {
  if (morph.state === 'idle') return { k: 0, alpha: 1 }
  const local = Math.min(1, Math.max(0, (morph.t - n.delay) / (1 - n.delay)))
  const eased = local * local * (3 - 2 * local)
  if (morph.state === 'out') return { k: eased, alpha: 1 - eased }
  return { k: 1 - eased, alpha: eased }
}

function render(ts, still) {
  if (!ctx) return
  const t = ts / 1000
  ctx.clearRect(0, 0, W, H)

  // 背景：中心微亮、边缘压暗，强化球体的体积感
  const vign = ctx.createRadialGradient(W * 0.52, H * 0.5, 40, W * 0.52, H * 0.5, Math.max(W, H) * 0.62)
  vign.addColorStop(0, 'rgba(36, 92, 82, 0.20)')
  vign.addColorStop(0.55, 'rgba(8, 30, 28, 0.10)')
  vign.addColorStop(1, 'rgba(2, 10, 9, 0)')
  ctx.fillStyle = vign
  ctx.fillRect(0, 0, W, H)

  // 背景：极轻的经纬弧线，帮忙看出球体
  ctx.save()
  ctx.strokeStyle = 'rgba(124, 231, 196, 0.08)'
  ctx.lineWidth = 1
  const R = Math.min(W, H) * 0.48
  for (let k = 1; k <= 3; k += 1) {
    ctx.beginPath()
    for (let a = 0; a <= Math.PI * 2 + 0.01; a += 0.12) {
      const p = project(Math.cos(a) * R * k * 0.36, 0, Math.sin(a) * R * k * 0.36)
      if (a === 0) ctx.moveTo(p.x, p.y)
      else ctx.lineTo(p.x, p.y)
    }
    ctx.stroke()
  }
  ctx.restore()

  // 节点轻微呼吸
  if (!still) {
    const amp = reduceMotion ? 0 : 3.2
    nodes.forEach((n) => {
      n.ox = Math.sin(t * 0.5 + n.seed) * amp
      n.oy = Math.cos(t * 0.44 + n.seed * 1.3) * amp
      n.oz = Math.sin(t * 0.38 + n.seed * 0.7) * amp
    })
  }

  const spreadR = Math.min(W, H) * 0.34
  const projected = nodes.map((n) => {
    const m = morphState(n)
    const amp = spreadR * n.spread * m.k * (morph.state === 'out' ? 1.9 : 1.35)
    const p = project(
      n.ax + n.ox + n.dir.x * amp,
      n.ay + n.oy + n.dir.y * amp,
      n.az + n.oz + n.dir.z * amp
    )
    return { n, p, alpha: m.alpha }
  })
  const map = new Map(projected.map((item) => [item.n, item.p]))

  // 连线：远的先画、近的后画
  const edgeList = edges
    .map((e) => {
      const pa = map.get(e.a)
      const pb = map.get(e.b)
      return { e, pa, pb, z: (pa.z + pb.z) / 2 }
    })
    .sort((a, b) => a.z - b.z)

  const morphFade = morph.state === 'idle'
    ? 1
    : (morph.state === 'out' ? Math.max(0, 1 - morph.t * 1.25) : Math.min(1, morph.t * 1.25))
  const near = hoverNode
  edgeList.forEach(({ e, pa, pb }) => {
    if (!pa || !pb) return
    let alpha = (e.long ? 0.07 : 0.15) * (e.w + 0.35)
    // 越近越亮；被高亮节点牵动的边更亮
    alpha *= 0.6 + Math.min(1, Math.max(0, (pa.depth - 300) / 1400)) * 0.8
    if (near && (e.a === near || e.b === near)) alpha *= 3.4
    alpha *= morphFade
    ctx.beginPath()
    ctx.moveTo(pa.x, pa.y)
    ctx.lineTo(pb.x, pb.y)
    ctx.strokeStyle = `rgba(${COLORS.sea}, ${Math.min(0.62, alpha).toFixed(3)})`
    ctx.lineWidth = e.long ? 0.55 : 0.8
    ctx.stroke()
  })

  // 脉冲信号
  if (!reduceMotion) {
    pulses.forEach((p) => {
      const pa = map.get(p.edge.a)
      const pb = map.get(p.edge.b)
      if (!pa || !pb) return
      const x = pa.x + (pb.x - pa.x) * p.t
      const y = pa.y + (pb.y - pa.y) * p.t
      const a = Math.sin(p.t * Math.PI) * 0.75 * Math.min(1, pa.s * 1.4)
      ctx.beginPath()
      ctx.arc(x, y, 1.7, 0, Math.PI * 2)
      ctx.fillStyle = `rgba(${COLORS.mint}, ${a.toFixed(3)})`
      ctx.fill()
    })
  }

  // 点击涟漪（屏幕空间）
  ripples.forEach((r) => {
    ctx.beginPath()
    ctx.arc(r.x, r.y, 10 + r.t * 110, 0, Math.PI * 2)
    ctx.strokeStyle = `rgba(${COLORS.gold}, ${(1 - r.t) * 0.5})`
    ctx.lineWidth = 1.3
    ctx.stroke()
  })

  // 节点：按深度排序，后画近的
  projected
    .sort((a, b) => b.p.z - a.p.z)
    .forEach(({ n, p, alpha }) => drawNode(n, p, n === hoverNode || n === selectedNode.value, alpha * orderDim(n)))

  drawRing()

  // 选中节点：小卡跟随
  if (selectedNode.value && cardEl.value && !detailOpen.value) {
    const n = selectedNode.value
    const p = project(n.ax + n.ox, n.ay + n.oy, n.az + n.oz)
    placeCard(p)
  }

  // 悬停牵引虚线
  if (hoverNode) {
    const p = map.get(hoverNode)
    if (p) {
      ctx.beginPath()
      ctx.moveTo(p.x, p.y)
      ctx.lineTo(pointer.x, pointer.y)
      ctx.strokeStyle = 'rgba(231, 212, 172, 0.3)'
      ctx.setLineDash([3, 5])
      ctx.stroke()
      ctx.setLineDash([])
    }
  }
}

function drawNode(n, p, highlight, alphaMul = 1) {
  const tint = COLORS[n.hue]
  const depthFade = Math.min(1, Math.max(0.18, (p.depth - 240) / 1200))
  const baseR = n.r * p.s * 1.9
  const glowR = baseR * (highlight ? 6 : 4)

  const g = ctx.createRadialGradient(p.x, p.y, 0, p.x, p.y, glowR)
  g.addColorStop(0, `rgba(${tint}, ${(highlight ? 0.55 : 0.26) * depthFade * alphaMul})`)
  g.addColorStop(0.5, `rgba(${tint}, ${0.1 * depthFade * alphaMul})`)
  g.addColorStop(1, `rgba(${tint}, 0)`)
  ctx.fillStyle = g
  ctx.beginPath()
  ctx.arc(p.x, p.y, glowR, 0, Math.PI * 2)
  ctx.fill()

  ctx.beginPath()
  ctx.arc(p.x, p.y, Math.max(0.8, baseR), 0, Math.PI * 2)
  ctx.fillStyle = highlight
    ? `rgba(252, 248, 238, ${0.95 * alphaMul})`
    : `rgba(${tint}, ${((0.55 + 0.45 * depthFade) * alphaMul).toFixed(3)})`
  ctx.fill()

  if (n.bird) {
    ctx.beginPath()
    ctx.arc(p.x, p.y, Math.max(1.6, baseR + 3.4), 0, Math.PI * 2)
    ctx.strokeStyle = highlight
      ? 'rgba(252, 248, 238, 0.85)'
      : `rgba(${COLORS.gold}, ${0.3 * depthFade})`
    ctx.lineWidth = 1
    ctx.stroke()
  }
}

function ringGeom() {
  const r = Math.min(W * 0.40, H * 0.44)
  return { cx: W / 2, cy: H * 0.53, rx: r, ry: Math.min(r * 0.86, H * 0.40) }
}

/** 标题区 / 顶栏 / 底部 dock 的位置不放标签，免得压字 */
function ringLabelHidden(x, y) {
  if (y < H * 0.15) return true
  if (x < Math.min(W * 0.42, 470) && y < H * 0.34) return true
  if (y > H - 150) return true
  return false
}

function ringLabels() {
  const g = ringGeom()
  const list = orderRing.value
  return list.map((item, i) => {
    const a = -Math.PI / 2 + (i / Math.max(1, list.length)) * Math.PI * 2
    return { ...item, a, x: g.cx + Math.cos(a) * g.rx, y: g.cy + Math.sin(a) * g.ry }
  })
}

function pickOrderLabel(x, y) {
  if (W < 760) return null
  let best = null
  let bestD = 34
  ringLabels().forEach((l) => {
    const d = Math.hypot(l.x - x, l.y - y)
    if (d < bestD) {
      bestD = d
      best = l
    }
  })
  return best
}

function orderDim(n) {
  const f = focusOrder.value
  const h = hoverOrder.value
  if (f) return n.order === f ? 1 : 0.22
  if (h) return n.order === h ? 1 : 0.3
  return 1
}

function drawRing() {
  if (W < 760 || !orderRing.value.length) return
  const labels = ringLabels()
  const focus = focusOrder.value
  const small = W < 1180
  const g = ringGeom()

  // 一圈虚线刻度：让标签读起来像「目」的刻度盘，而不是漂浮的字
  ctx.save()
  ctx.beginPath()
  ctx.ellipse(g.cx, g.cy, g.rx, g.ry, 0, 0, Math.PI * 2)
  ctx.strokeStyle = 'rgba(198, 220, 204, 0.13)'
  ctx.lineWidth = 1
  ctx.setLineDash([2, 6])
  ctx.stroke()
  ctx.setLineDash([])
  labels.forEach((l) => {
    const inner = 0.985
    ctx.beginPath()
    ctx.moveTo(l.x * inner + g.cx * (1 - inner), l.y * inner + g.cy * (1 - inner))
    ctx.lineTo(g.cx + Math.cos(l.a) * g.rx * 1.015, g.cy + Math.sin(l.a) * g.ry * 1.015)
    ctx.strokeStyle = focus === l.name ? 'rgba(240, 203, 127, .5)' : 'rgba(198, 220, 204, .18)'
    ctx.stroke()
  })
  ctx.restore()
  labels.forEach((l) => {
    if (ringLabelHidden(l.x, l.y)) return
    const active = focus === l.name
    const hot = hoverOrder.value === l.name || active
    ctx.save()
    if (focus && !active) ctx.globalAlpha = 0.3
    ctx.beginPath()
    ctx.arc(l.x, l.y, hot ? 3.2 : 1.9, 0, Math.PI * 2)
    ctx.fillStyle = active ? 'rgba(240, 203, 127, .95)' : `rgba(196, 214, 199, ${hot ? 0.9 : 0.34})`
    ctx.fill()

    const toRight = Math.cos(l.a) >= 0
    ctx.font = `${hot ? 600 : 400} ${small ? 10 : 11}px "Songti SC", "Noto Serif SC", serif`
    ctx.textAlign = toRight ? 'left' : 'right'
    ctx.textBaseline = 'middle'
    ctx.fillStyle = active ? 'rgba(246, 228, 186, .96)' : `rgba(215, 229, 216, ${hot ? 0.86 : 0.42})`
    ctx.fillText(l.name, l.x + (toRight ? 11 : -11), l.y)
    ctx.restore()
  })
}

function pickNode(x, y) {
  let best = null
  let bestScore = Infinity
  nodes.forEach((n) => {
    const p = project(n.ax + n.ox, n.ay + n.oy, n.az + n.oz)
    const d = Math.hypot(p.x - x, p.y - y)
    const hitR = Math.max(12, n.r * p.s * 2.4)
    if (d < hitR) {
      // 深度优先：越近的越容易被选中
      const score = d + Math.max(0, p.z) * 0.05
      if (score < bestScore) {
        bestScore = score
        best = n
      }
    }
  })
  return best
}

function localPoint(evt) {
  const rect = canvas.value.getBoundingClientRect()
  return { x: evt.clientX - rect.left, y: evt.clientY - rect.top }
}

function updateTooltip(evt) {
  if (!tooltip.value || !stage.value) return
  const box = stage.value.getBoundingClientRect()
  tooltip.value.style.transform =
    `translate3d(${evt.clientX - box.left + 18}px, ${evt.clientY - box.top - 10}px, 0)`
}

function onDown(evt) {
  pointer.down = true
  pointer.moved = 0
  pointer.lastX = evt.clientX
  pointer.lastY = evt.clientY
  dragging.value = true
  canvas.value?.setPointerCapture?.(evt.pointerId)
}

function onMove(evt) {
  const p = localPoint(evt)
  pointer.x = p.x
  pointer.y = p.y
  pointer.active = true

  if (pointer.down) {
    const dx = evt.clientX - pointer.lastX
    const dy = evt.clientY - pointer.lastY
    pointer.moved += Math.abs(dx) + Math.abs(dy)
    pointer.lastX = evt.clientX
    pointer.lastY = evt.clientY
    cam.yawT += dx * 0.006
    cam.pitchT = Math.max(-1.15, Math.min(1.15, cam.pitchT + dy * 0.005))
    return
  }

  const label = pickOrderLabel(p.x, p.y)
  hoverOrder.value = label ? label.name : ''
  if (label) {
    hoverNode = null
    hovered.value = null
    updateTooltip(evt)
    if (canvas.value) canvas.value.style.cursor = 'pointer'
    return
  }

  const n = pickNode(p.x, p.y)
  hoverNode = n
  hovered.value = n && n.bird ? n.bird : null
  updateTooltip(evt)
  if (canvas.value) canvas.value.style.cursor = n ? 'pointer' : 'grab'
}

function onUp(evt) {
  if (!pointer.down) return
  pointer.down = false
  dragging.value = false
  canvas.value?.releasePointerCapture?.(evt.pointerId)
  if (pointer.moved < 6) onClick(evt)
}

function onLeave() {
  pointer.active = false
  pointer.x = -9999
  pointer.y = -9999
  if (!pointer.down) {
    hoverNode = null
    hovered.value = null
  }
}

function onWheel(evt) {
  evt.preventDefault()
  cam.distT = Math.max(560, Math.min(1800, cam.distT + evt.deltaY * 0.9))
}

function goBird(bird) {
  if (!bird || jumping.value) return
  jumping.value = true
  router.push({ path: '/birds', query: { species: bird.slug } })
  window.setTimeout(() => { jumping.value = false }, 900)
}

function onClick(evt) {
  const p = localPoint(evt)
  const label = pickOrderLabel(p.x, p.y)
  ripples.push({ x: p.x, y: p.y, t: 0 })
  if (label) {
    focusOrder.value = focusOrder.value === label.name ? '' : label.name
    return
  }
  const n = pickNode(p.x, p.y)
  if (n) {
    selectNode(n)
    return
  }
  // 点空白：收起卡片与目筛选
  clearSelection()
  focusOrder.value = ''
}

function step(ts) {
  raf = requestAnimationFrame(step)
  if (paused) return
  if (!lastTs) lastTs = ts
  const dt = Math.min(40, ts - lastTs)
  lastTs = ts

  // 重组动画推进
  if (morph.state !== 'idle') {
    morph.t += dt / (morph.state === 'out' ? 620 : 900)
    if (morph.t >= 1) {
      if (morph.state === 'out') {
        if (morph.pending) {
          pool.value = morph.pending
          morph.pending = null
          build()
          morph.state = 'in'
          morph.t = 0
        } else {
          morph.t = 1
        }
      } else {
        morph.state = 'idle'
        morph.t = 0
        morphing.value = false
      }
    }
  }

  // 自动慢转 + 惯性（重组时转得更快一点，像在换一盘星）
  if (!reduceMotion && !pointer.down) {
    const spin = morph.state === 'idle' ? 0.0016 : morph.state === 'out' ? 0.006 : 0.009
    cam.yawT += spin * (dt / 16)
  }
  cam.yaw += (cam.yawT - cam.yaw) * 0.08
  cam.pitch += (cam.pitchT - cam.pitch) * 0.08
  cam.dist += (cam.distT - cam.dist) * 0.08

  pulses.forEach((p) => {
    p.t += p.speed * (dt / 16)
    if (p.t >= 1) {
      p.t = 0
      const list = edges
      p.edge = list[Math.floor(Math.random() * list.length)] || p.edge
    }
  })

  for (let i = ripples.length - 1; i >= 0; i -= 1) {
    ripples[i].t += 0.025
    if (ripples[i].t >= 1) ripples.splice(i, 1)
  }

  render(ts, false)
}

const DEMO_BIRDS = [
  { slug: 'otis-tarda', commonName: '大鸨', scientificName: 'Otis tarda', englishName: 'Great Bustard',
    genusName: '鸨属', orderName: '鸨形目', familyName: '鸨科',
    description: '大鸨（Otis tarda）属于鸨形目鸨科鸨属，是欧亚草原上体型最重的飞鸟之一，雄鸟颈侧翻出白色羽束，求偶时几乎把身体翻成一朵白花。',
    imageUrl: '/image/species/otis-tarda/1.jpg', commonLevel: '罕见', residency: '冬候鸟',
    protectionLevel: '国家一级', representative: true, habitats: ['草原', '农田'], photoCount: 3, previewPhotos: [] },
  { slug: 'cyanoptila-cumatilis', commonName: '琉璃蓝鹟', scientificName: 'Cyanoptila cumatilis', englishName: "Zappey's Flycatcher",
    genusName: '蓝鹟属', orderName: '雀形目', familyName: '鹟科',
    description: '琉璃蓝鹟（Cyanoptila cumatilis）属雀形目鹟科蓝鹟属，雄鸟上身泛着琉璃般的青蓝光泽，脸与胸侧却是纯黑，是 2014 年才从白腹蓝姬鹟中分出的中国繁殖鸟。',
    imageUrl: '/image/species/cyanoptila-cumatilis/1.jpg', commonLevel: '常见', residency: '夏候鸟',
    protectionLevel: '三有名录', representative: false, habitats: ['森林'], photoCount: 3, previewPhotos: [] },
  { slug: 'rhipidura-albicollis', commonName: '白喉扇尾鹟', scientificName: 'Rhipidura albicollis', englishName: 'White-throated Fantail',
    genusName: '扇尾鹟属', orderName: '雀形目', familyName: '扇尾鹟科',
    description: '白喉扇尾鹟（Rhipidura albicollis）属雀形目扇尾鹟科，尾羽像一把随时展开的折扇，在林中不停转身扇尾，把飞虫惊起来再叼走。',
    imageUrl: '/image/species/rhipidura-albicollis/1.jpg', commonLevel: '较常见', residency: '留鸟',
    protectionLevel: '三有名录', representative: false, habitats: ['森林', '灌丛'], photoCount: 2, previewPhotos: [] },
  { slug: 'heterophasia-annectans', commonName: '白耳奇鹛', scientificName: 'Heterophasia annectans', englishName: 'White-eared Sibia',
    genusName: '奇鹛属', orderName: '雀形目', familyName: '噪鹛科',
    description: '白耳奇鹛（Heterophasia annectans）属雀形目噪鹛科，白色耳羽像贴了两片小纸片，常在高山常绿林的树冠层结小群活动。',
    imageUrl: '/image/species/heterophasia-annectans/1.jpg', commonLevel: '少见', residency: '留鸟',
    protectionLevel: '三有名录', representative: false, habitats: ['森林'], photoCount: 2, previewPhotos: [] }
]

async function loadPool() {
  loading.value = true
  errorText.value = ''
  try {
    const demo = new URLSearchParams(location.search).has('demo')
    const items = demo
      ? DEMO_BIRDS
      : ((await api.get('/api/birds/random?count=42'))?.items || [])
    if (!items.length) throw new Error('empty')
    pool.value = items
    resize()
  } catch (err) {
    errorText.value = '星图暂时连不上图鉴数据，稍后再试一次。'
  } finally {
    loading.value = false
  }
}

/** 重新洗牌：先把星图炸散成点，取到新数据后再收拢重组 */
function reshuffle() {
  if (morphing.value) return
  clearSelection()
  hoverNode = null
  hovered.value = null
  morphing.value = true
  morph.state = 'out'
  morph.t = 0
  morph.pending = null

  const demoMode = new URLSearchParams(location.search).has('demo')
  const req = demoMode
    ? Promise.resolve({ items: DEMO_BIRDS })
    : api.get('/api/birds/random?count=42')
  req
    .then((payload) => {
      const items = payload?.items || []
      if (!items.length) throw new Error('empty')
      morph.pending = items
    })
    .catch(() => {
      // 拉取失败：用旧数据重新组装，动画照走，只是没换鸟
      morph.pending = pool.value.length ? pool.value.slice() : null
      if (!morph.pending) {
        morph.state = 'idle'
        morph.t = 0
        morphing.value = false
      }
    })
}

function jumpRandom() {
  const birdNodes = nodes.filter((item) => item.bird)
  if (!birdNodes.length) return
  selectNode(birdNodes[Math.floor(Math.random() * birdNodes.length)])
}

function onKey(evt) {
  if (evt.key !== 'Escape') return
  if (detailOpen.value) closeDetail()
  else clearSelection()
}

function onVisibility() {
  paused = document.hidden
  if (!paused) lastTs = 0
}

/** 调试：?selftest=1 校验「节点命中 → 路由跳转」链路 */
function runSelfTest() {
  const birdNodes = nodes.filter((n) => n.bird)
  let hit = 0
  birdNodes.forEach((n) => {
    const p = project(n.ax + n.ox, n.ay + n.oy, n.az + n.oz)
    if (pickNode(p.x, p.y) === n) hit += 1
  })
  const root = document.documentElement
  root.dataset.selftest = `${hit}/${birdNodes.length}`
  setTimeout(() => {
    const node = birdNodes[0]
    if (!node) return
    selectNode(node)
    root.dataset.card = node.bird?.slug || ''
    setTimeout(() => {
      openDetail()
      root.dataset.detail = detailOpen.value ? '1' : '0'
      setTimeout(() => {
        goDetailPage()
        setTimeout(() => { root.dataset.nav = `${location.pathname}${location.search}` }, 350)
      }, 120)
    }, 260)
  }, 300)
}

onMounted(() => {
  resize()
  loadPool()
  ro = new ResizeObserver(() => resize())
  if (stage.value) ro.observe(stage.value)
  raf = requestAnimationFrame(step)
  document.addEventListener('visibilitychange', onVisibility)
  window.addEventListener('keydown', onKey)
  const params = new URLSearchParams(location.search)
  if (params.has('selftest')) {
    window.setTimeout(runSelfTest, 900)
  } else if (params.has('morphat')) {
    window.setTimeout(() => {
      morph.state = params.get('mstate') === 'in' ? 'in' : 'out'
      morph.t = Math.max(0, Math.min(1, Number(params.get('morphat')) || 0.5))
      morph.frozen = true
      morphing.value = true
    }, 900)
  } else if (params.has('morph')) {
    window.setTimeout(() => reshuffle(), 900)
  } else if (params.has('detail')) {
    window.setTimeout(() => {
      const birdNodes = nodes.filter((n) => n.bird)
      if (birdNodes.length) selectNode(birdNodes[0])
      window.setTimeout(() => openDetail(), 150)
    }, 900)
  } else if (params.get('focus')) {
    // 调试：?focus=雀形目 直接冻结某一目的筛选态
    window.setTimeout(() => { focusOrder.value = params.get('focus') }, 900)
  } else if (params.has('pick')) {
    window.setTimeout(() => {
      const birdNodes = nodes.filter((n) => n.bird)
      if (birdNodes.length) selectNode(birdNodes[Math.floor(birdNodes.length / 2)])
    }, 900)
  }
})

onBeforeUnmount(() => {
  cancelAnimationFrame(raf)
  if (ro) ro.disconnect()
  document.removeEventListener('visibilitychange', onVisibility)
  window.removeEventListener('keydown', onKey)
})
</script>

<template>
  <section class="star-map" aria-labelledby="star-title">
    <div class="star-map__bg" aria-hidden="true"></div>
    <div ref="stage" class="star-map__stage">
      <canvas
        ref="canvas"
        class="star-map__canvas"
        :class="{ 'is-dragging': dragging }"
        role="img"
        aria-label="三维鸟类关系星图：每个光点连着一只鸟，拖动旋转，点击任意节点进入图鉴"
        @pointerdown="onDown"
        @pointermove="onMove"
        @pointerup="onUp"
        @pointercancel="onUp"
        @pointerleave="onLeave"
        @wheel="onWheel"
      ></canvas>

      <header class="star-map__head">
        <p class="star-eyebrow">RANDOM · 羽翼星图</p>
        <h1 id="star-title">随手一按，<em>遇见</em>一只鸟</h1>
        <p class="lead">
          目、科、种与观察记录在一颗三维球体里彼此相连。<br />
          拖动旋转、滚轮缩放；外侧一圈是「目」，点一下只看这一目。
        </p>
      </header>

      <div class="star-map__tools">
        <button type="button" class="tool-btn" :disabled="loading || morphing" @click="reshuffle">
          <RefreshCw :size="14" /> 重新洗牌
        </button>
        <button type="button" class="tool-btn tool-btn--solid" :disabled="loading || morphing" @click="jumpRandom">
          <Shuffle :size="14" /> 随便一只
        </button>
      </div>

      <p class="star-map__hint">
        <Sparkles :size="13" />
        {{ loading ? '正在接入图鉴星图…' : `${counts} 只鸟 · 拖动旋转 · ${focusOrder ? `只看「${focusOrder}」` : '点目名筛选'} · 点空白收起` }}
      </p>

      <p class="star-map__legend">
        <span><i class="dot dot--order"></i>目</span>
        <span><i class="dot dot--family"></i>科</span>
        <span><i class="dot dot--species"></i>种</span>
        <span><i class="dot dot--meet"></i>遇见</span>
      </p>

      <p v-if="errorText" class="star-map__error">{{ errorText }}</p>

      <div
        v-show="hovered && !selectedBird"
        ref="tooltip"
        class="star-tip"
        :class="{ 'is-visible': !!hovered && !selectedBird }"
      >
        <span class="star-tip__name">{{ hovered?.commonName }}</span>
        <span class="star-tip__sci">{{ hovered?.scientificName }}</span>
        <span class="star-tip__meta">
          {{ hovered?.orderName }} · {{ hovered?.familyName }}
          <ArrowRight :size="12" />
        </span>
      </div>

      <!-- 点击节点后：贴着节点弹出的小卡槽 -->
      <article
        v-show="selectedBird && !detailOpen"
        ref="cardEl"
        class="node-card"
        @pointerdown.stop
      >
        <button type="button" class="node-card__close" aria-label="关闭" @click="clearSelection">
          <X :size="13" />
        </button>
        <div class="node-card__media">
          <img v-if="cardImage" :src="cardImage" :alt="selectedBird?.commonName" loading="lazy" />
          <span v-else class="node-card__media-empty"><Bird :size="18" /></span>
        </div>
        <div class="node-card__body">
          <p class="node-card__name">{{ selectedBird?.commonName }}</p>
          <p class="node-card__sci">{{ selectedBird?.scientificName }}</p>
          <p class="node-card__tags">
            {{ selectedBird?.orderName }} · {{ selectedBird?.familyName }}
            <template v-if="selectedBird?.residency"> · {{ selectedBird.residency }}</template>
          </p>
          <p class="node-card__desc">{{ overview(selectedBird) }}</p>
          <button type="button" class="node-card__more" @click="openDetail">
            展开详情 <ArrowRight :size="13" />
          </button>
        </div>
      </article>

      <!-- 放大后的详情 -->
      <div v-if="detailOpen" class="bird-detail" @pointerdown.self="closeDetail">
        <article class="bird-detail__panel">
          <button type="button" class="bird-detail__close" aria-label="关闭详情" @click="closeDetail">
            <X :size="15" />
          </button>
          <div class="bird-detail__hero">
            <img v-if="cardImage" :src="cardImage" :alt="selectedBird?.commonName" />
          </div>
          <div class="bird-detail__body">
            <p class="star-eyebrow">ENCOUNTER · 偶遇</p>
            <h2>{{ selectedBird?.commonName }}</h2>
            <p class="bird-detail__sci">{{ selectedBird?.scientificName }}</p>
            <ul class="bird-detail__facts">
              <li><span>目</span>{{ selectedBird?.orderName }}</li>
              <li><span>科</span>{{ selectedBird?.familyName }}</li>
              <li v-if="selectedBird?.genusName"><span>属</span>{{ selectedBird.genusName }}</li>
              <li v-if="selectedBird?.protectionLevel"><span>保护</span>{{ selectedBird.protectionLevel }}</li>
              <li v-if="selectedBird?.habitats?.length"><span>栖息地</span>{{ selectedBird.habitats.join('、') }}</li>
            </ul>
            <p class="bird-detail__desc">{{ selectedBird?.description || overview(selectedBird) }}</p>
            <div class="bird-detail__actions">
              <button type="button" class="tool-btn" @click="closeDetail">再看看星图</button>
              <button type="button" class="tool-btn tool-btn--solid" @click="goDetailPage">
                在图鉴中打开 <ArrowRight :size="14" />
              </button>
            </div>
          </div>
        </article>
      </div>
    </div>
  </section>
</template>

<style scoped>
.star-map {
  position: relative;
  /* 暗色满幅：向上顶到视口顶，让玻璃胶囊真正浮在星图上 */
  margin-top: -76px;
  padding-top: 76px;
  min-height: 100vh;
  background: #04100f;
  color: #eef6f1;
  overflow: hidden;
}

.star-map__bg {
  position: absolute;
  inset: 0;
  background:
    radial-gradient(50% 44% at 16% 6%, rgba(46, 120, 104, 0.42), transparent 70%),
    radial-gradient(44% 40% at 86% 16%, rgba(180, 148, 84, 0.26), transparent 72%),
    radial-gradient(62% 54% at 58% 98%, rgba(28, 76, 92, 0.5), transparent 74%);
  pointer-events: none;
}

.star-map__stage {
  position: relative;
  height: calc(100vh - var(--header-h, 70px));
  min-height: 560px;
  margin: 0 auto;
  max-width: 1680px;
}

.star-map__canvas {
  position: absolute;
  inset: 0;
  display: block;
  cursor: grab;
  touch-action: none;
}

.star-map__canvas.is-dragging { cursor: grabbing; }

.star-map__head {
  position: absolute;
  left: clamp(20px, 4vw, 64px);
  top: clamp(26px, 5.5vh, 66px);
  max-width: min(520px, 60vw);
  pointer-events: none;
}

.star-map__head::before {
  content: "";
  position: absolute;
  inset: -36px -70px -40px -56px;
  z-index: -1;
  border-radius: 60px;
  background: radial-gradient(58% 62% at 26% 40%, rgba(3, 14, 12, 0.84), rgba(3, 14, 12, 0) 72%);
  pointer-events: none;
}

.star-eyebrow {
  display: inline-block;
  margin: 0 0 14px;
  padding: 0;
  background: none;
  border: 0;
  font-size: 11px;
  letter-spacing: 0.34em;
  text-transform: uppercase;
  color: rgba(231, 212, 172, 0.82);
}

.star-map__head h1 {
  margin: 0;
  color: #f3f8f4;
  font-family: var(--serif, "Songti SC", "Noto Serif SC", serif);
  font-weight: 500;
  font-size: clamp(26px, 3.4vw, 44px);
  line-height: 1.22;
  letter-spacing: 0.02em;
}

.star-map__head h1 em {
  font-style: normal;
  color: #ecd9ae;
}

.lead {
  margin: 16px 0 0;
  font-size: 13.5px;
  line-height: 1.9;
  color: rgba(235, 245, 239, 0.62);
}

.star-map__tools {
  position: absolute;
  right: clamp(18px, 4vw, 64px);
  top: clamp(24px, 5vh, 60px);
  display: flex;
  gap: 10px;
  z-index: 2;
}

.tool-btn {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  height: 38px;
  padding: 0 16px;
  border-radius: 999px;
  border: 1px solid rgba(231, 212, 172, 0.32);
  background: rgba(8, 26, 24, 0.55);
  color: rgba(238, 246, 241, 0.86);
  font-size: 13px;
  cursor: pointer;
  backdrop-filter: blur(10px);
  transition: border-color 0.25s, background 0.25s, transform 0.25s;
}

.tool-btn:hover:not(:disabled) {
  border-color: rgba(231, 212, 172, 0.7);
  background: rgba(16, 42, 38, 0.7);
  transform: translateY(-1px);
}

.tool-btn:disabled { opacity: 0.5; cursor: default; }

.tool-btn--solid {
  background: #ecd9ae;
  border-color: #ecd9ae;
  color: #14251f;
  font-weight: 600;
}

.tool-btn--solid:hover:not(:disabled) {
  background: #f4e6c6;
  border-color: #f4e6c6;
}

.star-map__legend {
  position: absolute;
  left: clamp(20px, 4vw, 64px);
  bottom: 26px;
  display: flex;
  gap: 18px;
  margin: 0;
  font-size: 11px;
  letter-spacing: 0.16em;
  color: rgba(235, 245, 239, 0.5);
  pointer-events: none;
}

.star-map__legend span { display: inline-flex; align-items: center; gap: 6px; }

.dot { width: 6px; height: 6px; border-radius: 50%; display: inline-block; }
.dot--order { background: rgba(124, 231, 196, 0.85); }
.dot--family { background: rgba(152, 214, 196, 0.85); }
.dot--species { background: rgba(231, 212, 172, 0.9); box-shadow: 0 0 0 3px rgba(231, 212, 172, 0.16); }
.dot--meet { background: #f6e7c3; box-shadow: 0 0 0 3px rgba(246, 231, 195, 0.16); }

.star-map__hint {
  position: absolute;
  right: clamp(18px, 4vw, 64px);
  bottom: 24px;
  display: inline-flex;
  align-items: center;
  gap: 8px;
  margin: 0;
  font-size: 11.5px;
  letter-spacing: 0.06em;
  color: rgba(231, 212, 172, 0.66);
  pointer-events: none;
}

.star-map__error {
  position: absolute;
  left: 50%;
  top: 52%;
  transform: translate(-50%, -50%);
  margin: 0;
  padding: 10px 18px;
  border-radius: 10px;
  background: rgba(120, 40, 32, 0.35);
  border: 1px solid rgba(255, 160, 140, 0.35);
  font-size: 13px;
}

.star-tip {
  position: absolute;
  left: 0;
  top: 0;
  display: grid;
  gap: 3px;
  padding: 10px 14px 11px;
  border-radius: 12px;
  border: 1px solid rgba(231, 212, 172, 0.34);
  background: rgba(6, 22, 20, 0.84);
  backdrop-filter: blur(14px);
  box-shadow: 0 18px 40px -22px rgba(0, 0, 0, 0.9);
  pointer-events: none;
  opacity: 0;
  transition: opacity 0.18s;
  will-change: transform;
}

.star-tip.is-visible { opacity: 1; }

.star-tip__name {
  font-family: var(--serif, "Songti SC", serif);
  font-size: 16px;
  letter-spacing: 0.06em;
}

.star-tip__sci {
  font-size: 10.5px;
  font-style: italic;
  letter-spacing: 0.12em;
  color: rgba(231, 212, 172, 0.72);
}

.star-tip__meta {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: 10.5px;
  color: rgba(235, 245, 239, 0.55);
}

/* ---------- 节点小卡 ---------- */
.node-card {
  position: absolute;
  left: 0;
  top: 0;
  z-index: 6;
  display: grid;
  grid-template-columns: 86px minmax(0, 1fr);
  gap: 12px;
  width: 306px;
  padding: 12px;
  border-radius: 16px;
  border: 1px solid rgba(231, 212, 172, 0.34);
  background: rgba(5, 20, 18, 0.88);
  backdrop-filter: blur(16px) saturate(120%);
  box-shadow: 0 26px 60px -30px rgba(0, 0, 0, 0.95), inset 0 1px 0 rgba(255, 255, 255, 0.06);
  will-change: transform;
  animation: cardIn 0.32s cubic-bezier(0.22, 1, 0.36, 1);
}

@keyframes cardIn {
  from { opacity: 0; transform-origin: left center; }
  to { opacity: 1; }
}

.node-card__media {
  width: 86px;
  height: 118px;
  border-radius: 10px;
  overflow: hidden;
  background: rgba(255, 255, 255, 0.05);
  display: grid;
  place-items: center;
}

.node-card__media img { width: 100%; height: 100%; object-fit: cover; display: block; }
.node-card__media-empty { color: rgba(231, 212, 172, 0.5); }

.node-card__body { min-width: 0; }

.node-card__name {
  margin: 0 0 2px;
  font-family: var(--serif, "Songti SC", serif);
  font-size: 17px;
  letter-spacing: 0.05em;
  color: #f4f9f5;
}

.node-card__sci {
  margin: 0 0 5px;
  font-size: 10px;
  font-style: italic;
  letter-spacing: 0.1em;
  color: rgba(231, 212, 172, 0.7);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.node-card__tags {
  margin: 0 0 6px;
  font-size: 10.5px;
  color: rgba(235, 245, 239, 0.5);
}

.node-card__desc {
  margin: 0;
  font-size: 11.5px;
  line-height: 1.75;
  color: rgba(235, 245, 239, 0.66);
  display: -webkit-box;
  -webkit-line-clamp: 3;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.node-card__more {
  margin-top: 8px;
  padding: 0;
  border: 0;
  background: none;
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: 11.5px;
  letter-spacing: 0.08em;
  color: #ecd9ae;
  cursor: pointer;
}

.node-card__more:hover { color: #f7ead0; }

.node-card__close,
.bird-detail__close {
  position: absolute;
  top: 8px;
  right: 8px;
  width: 24px;
  height: 24px;
  display: grid;
  place-items: center;
  border-radius: 50%;
  border: 1px solid rgba(255, 255, 255, 0.12);
  background: rgba(10, 26, 24, 0.7);
  color: rgba(235, 245, 239, 0.6);
  cursor: pointer;
}

.node-card__close:hover,
.bird-detail__close:hover { color: #fff; border-color: rgba(255, 255, 255, 0.3); }

/* ---------- 放大详情 ---------- */
.bird-detail {
  position: absolute;
  inset: 0;
  z-index: 9;
  display: flex;
  align-items: center;
  justify-content: flex-end;
  padding: clamp(16px, 4vw, 48px);
  background: rgba(2, 10, 9, 0.52);
  backdrop-filter: blur(7px);
  animation: fadeIn 0.24s ease;
}

@keyframes fadeIn { from { opacity: 0 } to { opacity: 1 } }

.bird-detail__panel {
  position: relative;
  width: min(432px, 94vw);
  max-height: calc(100% - 8px);
  overflow: auto;
  border-radius: 20px;
  border: 1px solid rgba(231, 212, 172, 0.3);
  background: linear-gradient(168deg, rgba(14, 40, 36, 0.96), rgba(5, 18, 17, 0.96));
  box-shadow: 0 40px 90px -40px rgba(0, 0, 0, 0.95);
  animation: panelIn 0.34s cubic-bezier(0.22, 1, 0.36, 1);
}

@keyframes panelIn {
  from { opacity: 0; transform: translateY(16px) scale(0.98); }
  to { opacity: 1; transform: none; }
}

.bird-detail__hero {
  height: 210px;
  background: rgba(255, 255, 255, 0.04);
  overflow: hidden;
}

.bird-detail__hero img { width: 100%; height: 100%; object-fit: cover; display: block; }

.bird-detail__body { padding: 20px 22px 22px; }

.bird-detail__body h2 {
  margin: 4px 0 2px;
  font-family: var(--serif, "Songti SC", serif);
  font-size: 26px;
  font-weight: 500;
  letter-spacing: 0.05em;
  color: #f6faf7;
}

.bird-detail__sci {
  margin: 0 0 14px;
  font-size: 11px;
  font-style: italic;
  letter-spacing: 0.12em;
  color: rgba(231, 212, 172, 0.72);
}

.bird-detail__facts {
  list-style: none;
  margin: 0 0 16px;
  padding: 12px 0;
  border-top: 1px solid rgba(255, 255, 255, 0.08);
  border-bottom: 1px solid rgba(255, 255, 255, 0.08);
  display: grid;
  gap: 8px;
}

.bird-detail__facts li {
  display: flex;
  gap: 10px;
  font-size: 12.5px;
  color: rgba(235, 245, 239, 0.82);
}

.bird-detail__facts span {
  flex: 0 0 46px;
  font-size: 10.5px;
  letter-spacing: 0.14em;
  color: rgba(231, 212, 172, 0.6);
  padding-top: 2px;
}

.bird-detail__desc {
  margin: 0;
  font-size: 13px;
  line-height: 1.95;
  color: rgba(235, 245, 239, 0.72);
}

.bird-detail__actions {
  display: flex;
  gap: 10px;
  margin-top: 20px;
  flex-wrap: wrap;
}

.bird-detail__close { top: 12px; right: 12px; width: 30px; height: 30px; z-index: 2; }

@media (max-width: 760px) {
  .star-map__head { max-width: 88vw; }
  .lead { display: none; }
  .star-map__tools { top: auto; bottom: 54px; right: 50%; transform: translateX(50%); }
  .star-map__legend { bottom: 16px; }
  .star-map__hint { display: none; }
  .node-card { width: min(300px, 82vw); grid-template-columns: 72px minmax(0, 1fr); }
  .node-card__media { width: 72px; height: 104px; }
  .bird-detail { align-items: flex-end; padding: 12px; }
  .bird-detail__panel { width: 100%; max-height: 82%; }
  .bird-detail__hero { height: 168px; }
}
</style>
