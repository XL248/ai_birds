/**
 * 城市观鸟画像
 * ---------------------------------------------------------------------------
 * habitats 是 0~1 的「栖息地可达性权重」：
 *   1.0 = 这座城市几乎随处能遇到该生境
 *   0    = 本市没有这类生境（例如内陆城市的 COAST）
 * 用来把全站物种数换算成「这座城市的可期待数量」，是概率估计，不是分布事实。
 *
 * spots 是本地推荐观鸟点，仅用于文案展示。
 */
export const CITY_PROFILES = {
  beijing: {
    region: '华北',
    band: 'north',
    note: '春秋沿西山过境，猛禽与鸫类集中',
    spots: ['百望山森林公园', '奥森公园', '野鸭湖湿地'],
    habitats: { FOREST: 0.6, WETLAND: 0.55, CITY: 0.95, MOUNTAIN: 0.85, FARMLAND: 0.55, GRASSLAND: 0.15, COAST: 0, WATER: 0.5 }
  },
  shanghai: {
    region: '华东',
    band: 'east',
    note: '沿江湿地与城市绿道双线可观',
    spots: ['崇明东滩', '南汇嘴', '共青森林公园'],
    habitats: { FOREST: 0.5, WETLAND: 0.85, CITY: 0.95, MOUNTAIN: 0.1, FARMLAND: 0.6, GRASSLAND: 0.1, COAST: 0.6, WATER: 0.8 }
  },
  guangzhou: {
    region: '华南',
    band: 'south',
    note: '南亚热带林鸟丰富，冬季有大量候鸟停留',
    spots: ['白云山', '海珠湿地', '南沙湿地'],
    habitats: { FOREST: 0.85, WETLAND: 0.8, CITY: 0.95, MOUNTAIN: 0.4, FARMLAND: 0.6, GRASSLAND: 0.1, COAST: 0.5, WATER: 0.8 }
  },
  shenzhen: {
    region: '华南',
    band: 'south',
    note: '海岸与红树林是最大看点，冬候鸟密度高',
    spots: ['福田红树林', '深圳湾公园', '梧桐山'],
    habitats: { FOREST: 0.8, WETLAND: 0.75, CITY: 0.95, MOUNTAIN: 0.35, FARMLAND: 0.3, GRASSLAND: 0.05, COAST: 0.85, WATER: 0.75 }
  },
  chengdu: {
    region: '西南',
    band: 'southwest',
    note: '盆地边缘的林鸟与雉类，冬季水鸟集中',
    spots: ['青龙湖', '浣花溪公园', '龙池国家森林公园'],
    habitats: { FOREST: 0.8, WETLAND: 0.7, CITY: 0.95, MOUNTAIN: 0.75, FARMLAND: 0.7, GRASSLAND: 0.2, COAST: 0, WATER: 0.65 }
  },
  hangzhou: {
    region: '华东',
    band: 'east',
    note: '西湖水域与天目山系形成明显物种互补',
    spots: ['西溪湿地', '天目山', '钱塘江滩涂'],
    habitats: { FOREST: 0.7, WETLAND: 0.85, CITY: 0.95, MOUNTAIN: 0.5, FARMLAND: 0.6, GRASSLAND: 0.1, COAST: 0.3, WATER: 0.8 }
  },
  nanjing: {
    region: '华东',
    band: 'east',
    note: '古城林荫道与紫金山构成城市观鸟经典组合',
    spots: ['紫金山', '玄武湖', '老山国家森林公园'],
    habitats: { FOREST: 0.65, WETLAND: 0.8, CITY: 0.95, MOUNTAIN: 0.35, FARMLAND: 0.6, GRASSLAND: 0.1, COAST: 0.2, WATER: 0.75 }
  },
  wuhan: {
    region: '华中',
    band: 'central',
    note: '江湖连通，冬季水鸟与越冬雁鸭最盛',
    spots: ['沉湖湿地', '东湖', '府河湿地'],
    habitats: { FOREST: 0.6, WETLAND: 0.9, CITY: 0.95, MOUNTAIN: 0.3, FARMLAND: 0.65, GRASSLAND: 0.15, COAST: 0, WATER: 0.85 }
  },
  xian: {
    region: '西北',
    band: 'northwest',
    note: '秦岭北麓林鸟丰富，平原则以城市鸟为主',
    spots: ['秦岭太平峪', '浐灞湿地', '兴庆宫公园'],
    habitats: { FOREST: 0.6, WETLAND: 0.45, CITY: 0.95, MOUNTAIN: 0.7, FARMLAND: 0.6, GRASSLAND: 0.3, COAST: 0, WATER: 0.4 }
  },
  changsha: {
    region: '华中',
    band: 'central',
    note: '湘江洲滩是候鸟停歇带，丘陵林鸟稳定',
    spots: ['松雅湖', '浏阳河滩', '岳麓山'],
    habitats: { FOREST: 0.75, WETLAND: 0.8, CITY: 0.95, MOUNTAIN: 0.6, FARMLAND: 0.65, GRASSLAND: 0.2, COAST: 0, WATER: 0.75 }
  },
  kunming: {
    region: '西南',
    band: 'southwest',
    note: '高原湖泊越冬水鸟全国样本级，林鸟多样性极高',
    spots: ['滇池草海', '黑龙潭', '西山'],
    habitats: { FOREST: 0.9, WETLAND: 0.7, CITY: 0.9, MOUNTAIN: 0.85, FARMLAND: 0.6, GRASSLAND: 0.3, COAST: 0, WATER: 0.65 }
  },
  harbin: {
    region: '东北',
    band: 'northeast',
    note: '松花江湿地夏季繁殖水鸟集中，冬季基本无留鸟',
    spots: ['太阳岛湿地', '帽儿山', '呼兰河口'],
    habitats: { FOREST: 0.7, WETLAND: 0.85, CITY: 0.9, MOUNTAIN: 0.45, FARMLAND: 0.65, GRASSLAND: 0.5, COAST: 0, WATER: 0.8 }
  },
  urumqi: {
    region: '西北',
    band: 'northwest',
    note: '荒漠与草原鸟种为主，观鸟点分散且距离远',
    spots: ['柴窝堡湖', '南山牧场', '雅玛里克山'],
    habitats: { FOREST: 0.25, WETLAND: 0.35, CITY: 0.9, MOUNTAIN: 0.5, FARMLAND: 0.5, GRASSLAND: 0.55, COAST: 0, WATER: 0.3 }
  },
  lhasa: {
    region: '青藏',
    band: 'tibet',
    note: '高海拔特有种与河谷湿地，物种组成与内地差异大',
    spots: ['拉鲁湿地', '色拉乌孜山', '拉萨河谷'],
    habitats: { FOREST: 0.2, WETLAND: 0.55, CITY: 0.85, MOUNTAIN: 0.85, FARMLAND: 0.35, GRASSLAND: 0.6, COAST: 0, WATER: 0.55 }
  }
}

/** 新增栖息地的城市可达性缺省值（局部城市再按 band 微调） */
const HABITAT_FALLBACK = { RIVER: 0.5, LAKE: 0.5, SHRUB: 0.55, PLATEAU: 0.15, DESERT: 0.1, ISLAND: 0.15 }

const BAND_HABITAT_BOOST = {
  tibet: { PLATEAU: 0.92, DESERT: 0.25, LAKE: 0.6 },
  northwest: { DESERT: 0.6, PLATEAU: 0.35 },
  south: { ISLAND: 0.5, SHRUB: 0.7 },
  east: { ISLAND: 0.35, LAKE: 0.6 }
}

export function cityProfile(cityId) {
  const base = CITY_PROFILES[cityId] || CITY_PROFILES.beijing
  const boost = BAND_HABITAT_BOOST[base.band] || {}
  return { ...base, habitats: { ...HABITAT_FALLBACK, ...base.habitats, ...boost } }
}

/**
 * 把全站物种数按城市权重换算成「可期待数量」。
 * weight 为 0 的栖息地直接返回 0，避免出现「可期待 0 种」这种空卡。
 */
export function expectCount(total, weight) {
  if (!weight || weight <= 0) return 0
  return Math.max(1, Math.round(total * weight))
}
