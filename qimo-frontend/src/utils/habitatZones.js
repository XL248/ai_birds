/* 手绘生态地图的 14 个栖息地热区（坐标系 1000×562，对应 public/image/habitat-map.jpg 2200×1236） */
export const VIEW_W = 1000
export const VIEW_H = 562

export const HABITAT_ZONES = [
  {
    code: 'PLATEAU',
    name: '高原',
    desc: '雪线之上的裸岩与高山草甸',
    tone: '#b9cbd6',
    cx: 150, cy: 78,
    shapes: [{ type: 'path', d: 'M0 0 L304 0 L330 50 L276 112 L176 148 L54 158 L0 154 Z' }]
  },
  {
    code: 'MOUNTAIN',
    name: '山地',
    desc: '褐色山脊与林线之间的过渡带',
    tone: '#b08a5a',
    cx: 236, cy: 140,
    shapes: [{ type: 'path', d: 'M62 148 L246 126 L328 88 L388 88 L406 124 L352 158 L252 186 L140 194 L62 178 Z' }]
  },
  {
    code: 'FOREST',
    name: '森林',
    desc: '针阔混交的树冠层',
    tone: '#3f7a52',
    cx: 96, cy: 330,
    shapes: [{ type: 'path', d: 'M0 176 L140 194 L192 246 L192 376 L146 468 L88 528 L0 562 Z' }]
  },
  {
    code: 'SHRUB',
    name: '灌丛',
    desc: '低矮枝桠与花丛间的藏身客',
    tone: '#8fa84a',
    cx: 143, cy: 402,
    shapes: [{ type: 'path', d: 'M86 356 L176 350 L204 404 L188 470 L126 496 L86 452 Z' }]
  },
  {
    code: 'GRASSLAND',
    name: '草原',
    desc: '风一吹就翻浪的开阔草甸',
    tone: '#c2b451',
    cx: 306, cy: 430,
    shapes: [{ type: 'path', d: 'M176 386 L328 356 L412 382 L434 446 L362 504 L234 514 L180 462 Z' }]
  },
  {
    code: 'FARMLAND',
    name: '农田',
    desc: '条播的田垄与灌溉渠',
    tone: '#c9a54a',
    cx: 570, cy: 168,
    shapes: [{ type: 'path', d: 'M446 100 L674 88 L704 194 L592 246 L486 222 L452 176 Z' }]
  },
  {
    code: 'DESERT',
    name: '荒漠',
    desc: '沙丘、砾石与稀疏旱生植物',
    tone: '#d2a86a',
    cx: 828, cy: 214,
    shapes: [{ type: 'path', d: 'M690 94 L878 76 L1000 88 L1000 304 L820 352 L720 304 L678 210 Z' }]
  },
  {
    code: 'LAKE',
    name: '湖泊',
    desc: '开阔水面的浮游与潜行',
    tone: '#4f9ec4',
    cx: 422, cy: 281,
    shapes: [{ type: 'ellipse', cx: 422, cy: 281, rx: 152, ry: 82 }]
  },
  {
    code: 'WETLAND',
    name: '湿地',
    desc: '浅滩、芦苇与泡沼组成的迷宫',
    tone: '#5aa08a',
    cx: 410, cy: 340,
    shapes: [{ type: 'ellipse', cx: 410, cy: 340, rx: 112, ry: 36 }]
  },
  {
    code: 'RIVER',
    name: '河流',
    desc: '沿水线来回的翠色身影',
    tone: '#57a6c8',
    cx: 290, cy: 240,
    shapes: [
      { type: 'path', d: 'M410 47 C 360 96, 306 120, 293 136 C 268 168, 258 176, 252 194 C 238 226, 232 240, 234 252 C 224 282, 200 296, 193 304 C 176 322, 172 336, 170 352 C 172 372, 178 386, 176 400 C 170 418, 166 426, 164 434', w: 20 },
      { type: 'path', d: 'M503 304 C 530 326, 552 340, 562 352 C 582 366, 596 378, 604 386 C 620 394, 630 400, 638 406', w: 16 }
    ]
  },
  {
    code: 'WATER',
    name: '水域',
    desc: '开阔水面与近岸浮游带',
    tone: '#3d86b6',
    cx: 820, cy: 480,
    shapes: [{ type: 'path', d: 'M634 380 L762 350 L878 344 L1000 362 L1000 562 L586 562 L580 458 L604 410 Z' }]
  },
  {
    code: 'COAST',
    name: '海岸',
    desc: '潮线上下往返的旅鸟',
    tone: '#d9c08a',
    cx: 640, cy: 480,
    shapes: [{ type: 'path', d: 'M592 402 C 634 446, 658 500, 668 562', w: 26 }]
  },
  {
    code: 'ISLAND',
    name: '岛屿',
    desc: '海面上被海流围住的孤岛',
    tone: '#7bab6d',
    cx: 784, cy: 438,
    shapes: [
      { type: 'ellipse', cx: 756, cy: 410, rx: 44, ry: 22 },
      { type: 'ellipse', cx: 814, cy: 468, rx: 32, ry: 16 }
    ]
  },
  {
    code: 'CITY',
    name: '城市',
    desc: '阳台、行道树与屋顶的空隙',
    tone: '#8f8f88',
    cx: 516, cy: 458,
    shapes: [
      { type: 'ellipse', cx: 732, cy: 326, rx: 47, ry: 32 },
      { type: 'ellipse', cx: 516, cy: 458, rx: 64, ry: 35 }
    ]
  }
]
