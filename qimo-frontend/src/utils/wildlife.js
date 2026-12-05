import { SOLAR_TERM_TABLE } from './solarTermTable.js'

/* ---------------------------------------------------------------------------
 * 城市坐标预设
 * 只用固定 UTC+8，国内无夏令时，不引入时区库。
 * ------------------------------------------------------------------------- */
export const CITIES = [
  { id: 'beijing', name: '北京', lat: 39.9042, lon: 116.4074 },
  { id: 'shanghai', name: '上海', lat: 31.2304, lon: 121.4737 },
  { id: 'guangzhou', name: '广州', lat: 23.1291, lon: 113.2644 },
  { id: 'shenzhen', name: '深圳', lat: 22.5431, lon: 114.0579 },
  { id: 'chengdu', name: '成都', lat: 30.5728, lon: 104.0668 },
  { id: 'hangzhou', name: '杭州', lat: 30.2741, lon: 120.1551 },
  { id: 'nanjing', name: '南京', lat: 32.0603, lon: 118.7969 },
  { id: 'wuhan', name: '武汉', lat: 30.5928, lon: 114.3055 },
  { id: 'xian', name: '西安', lat: 34.3416, lon: 108.9398 },
  { id: 'changsha', name: '长沙', lat: 28.2282, lon: 112.9388 },
  { id: 'kunming', name: '昆明', lat: 25.0389, lon: 102.7183 },
  { id: 'harbin', name: '哈尔滨', lat: 45.8038, lon: 126.5349 },
  { id: 'urumqi', name: '乌鲁木齐', lat: 43.8256, lon: 87.6168 },
  { id: 'lhasa', name: '拉萨', lat: 29.6520, lon: 91.1721 }
]

const CITY_KEY = 'bird-atlas:city'

export function readCity() {
  try {
    const saved = localStorage.getItem(CITY_KEY)
    const found = CITIES.find((item) => item.id === saved)
    if (found) return found
  } catch {
    /* 隐私模式下 localStorage 不可用，退回默认城市 */
  }
  return CITIES[0]
}

export function saveCity(id) {
  try {
    localStorage.setItem(CITY_KEY, id)
  } catch {
    /* 忽略写入失败 */
  }
  return CITIES.find((item) => item.id === id) || CITIES[0]
}

/* ---------------------------------------------------------------------------
 * 日出日落 —— NOAA 太阳位置算法，误差 1~2 分钟
 * zenith 90.833° 含大气折射与日面半径修正
 * ------------------------------------------------------------------------- */
const DEG = Math.PI / 180

function dayOfYear(date) {
  const start = Date.UTC(date.getUTCFullYear(), 0, 0)
  return Math.floor((date.getTime() - start) / 86400000)
}

function sunEvent(date, lat, lon, isSunrise) {
  const n = dayOfYear(date)
  const lngHour = lon / 15
  const t = n + ((isSunrise ? 6 : 18) - lngHour) / 24
  const m = 0.9856 * t - 3.289
  let l = m + 1.916 * Math.sin(m * DEG) + 0.02 * Math.sin(2 * m * DEG) + 282.634
  l = ((l % 360) + 360) % 360

  let ra = (Math.atan(0.91764 * Math.tan(l * DEG)) / DEG + 360) % 360
  const lQuadrant = Math.floor(l / 90) * 90
  const raQuadrant = Math.floor(ra / 90) * 90
  ra = (ra + (lQuadrant - raQuadrant)) / 15

  const sinDec = 0.39782 * Math.sin(l * DEG)
  const cosDec = Math.cos(Math.asin(sinDec))
  const cosH = (Math.cos(90.833 * DEG) - sinDec * Math.sin(lat * DEG))
    / (cosDec * Math.cos(lat * DEG))
  if (cosH > 1 || cosH < -1) return null // 极昼或极夜

  let h = isSunrise ? 360 - Math.acos(cosH) / DEG : Math.acos(cosH) / DEG
  h /= 15

  let ut = h + ra - 0.06571 * t - 6.622
  ut = ((ut - lngHour) % 24 + 24) % 24
  return ut // 小时（UTC）
}

function padTwo(value) {
  return String(value).padStart(2, '0')
}

export function sunTimes(date = new Date(), lat = 39.9042, lon = 116.4074) {
  const rise = sunEvent(date, lat, lon, true)
  const set = sunEvent(date, lat, lon, false)
  const tz = 8 // 北京时间，国内无夏令时
  const toClock = (ut) => {
    if (ut === null) return '--:--'
    const minutes = Math.round(((ut + tz) % 24) * 60)
    const hh = Math.floor(minutes / 60) % 24
    const mm = minutes % 60
    return `${padTwo(hh)}:${padTwo(mm)}`
  }
  let daylight = ''
  if (rise !== null && set !== null) {
    const span = (set - rise + 24) % 24
    daylight = `${Math.floor(span)} 小时 ${Math.round((span % 1) * 60)} 分`
  }
  return {
    sunrise: toClock(rise),
    sunset: toClock(set),
    daylight
  }
}

/* ---------------------------------------------------------------------------
 * 节气 —— 用离线表查询，全年任意一天都能拿到「当前节气 + 下一个节气」
 * ------------------------------------------------------------------------- */
function parseTerm(text) {
  const [stamp, ...rest] = text.split(' ')
  const [y, mo, d] = stamp.slice(0, 10).split('-').map(Number)
  const [hh, mm] = stamp.slice(11, 16).split(':').map(Number)
  return {
    name: rest.join(' '),
    // 转成「北京时间墙上时间」对应的 epoch，便于跨时区比较
    epoch: Date.UTC(y, mo - 1, d, hh, mm) - 8 * 3600 * 1000,
    date: new Date(Date.UTC(y, mo - 1, d, hh, mm))
  }
}

function buildTermList(year) {
  const list = []
  for (const y of [year - 1, year, year + 1]) {
    const row = SOLAR_TERM_TABLE[y]
    if (row) list.push(...row.map(parseTerm))
  }
  return list.sort((a, b) => a.epoch - b.epoch)
}

export function solarTerm(now = Date.now()) {
  const year = new Date(now).getUTCFullYear()
  const list = buildTermList(year)
  let current = list[0]
  let next = list[1]
  for (let i = 0; i < list.length; i += 1) {
    if (list[i].epoch <= now) {
      current = list[i]
      next = list[i + 1] || list[i]
    } else {
      break
    }
  }
  return {
    name: current.name,
    at: current.date,
    nextName: next.name,
    nextDays: Math.max(0, Math.ceil((next.epoch - now) / 86400000))
  }
}

/* ---------------------------------------------------------------------------
 * 候鸟迁徙季 —— 纯业务推导，不依赖外部数据
 * ------------------------------------------------------------------------- */
const SEASONS = [
  { months: [3, 4, 5], label: '春迁', focus: '旅鸟', detail: '候鸟北上，过境停歇' },
  { months: [6, 7, 8], label: '繁殖季', focus: '夏候鸟', detail: '夏候鸟在此繁殖育雏' },
  { months: [9, 10, 11], label: '秋迁', focus: '旅鸟', detail: '候鸟南下，集群过境' },
  { months: [12, 1, 2], label: '越冬', focus: '冬候鸟', detail: '冬候鸟在此越冬' }
]

export function seasonHint(month) {
  return SEASONS.find((item) => item.months.includes(month)) || SEASONS[3]
}

/* ---------------------------------------------------------------------------
 * 识鸟小测 —— 从物种表里就地生成题目
 * ------------------------------------------------------------------------- */
export function buildQuiz(birds) {
  // 优先选有封面图的物种，保证题目配图不空
  const withPhoto = birds.filter((bird) => bird.commonName && bird.imageUrl)
  const pool = withPhoto.length >= 4
    ? withPhoto
    : birds.filter((bird) => bird.commonName)
  if (pool.length < 4) return null
  const answer = pool[Math.floor(Math.random() * pool.length)]
  const others = pool
    .filter((bird) => bird.familyName !== answer.familyName && bird.id !== answer.id)
    .slice(0, 12)
  const shuffled = others.sort(() => Math.random() - 0.5).slice(0, 2)
  const options = [answer, ...shuffled]
    .map((bird) => bird.commonName)
    .sort(() => Math.random() - 0.5)
  return {
    bird: answer,
    options,
    answer: answer.commonName,
    hint: `${answer.orderName} · ${answer.familyName}`
  }
}
