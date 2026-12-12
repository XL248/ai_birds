<script setup>
/**
 * 登录弹窗左侧主视觉：主人给的那段珠颈斑鸠 GIF。
 * 原文件是 202×359、97 帧、80ms/帧、5.4MB 的 GIF；
 * 这里转成同帧率的动图 WebP（2.1MB）以免首屏拖慢，另留首帧 poster 供
 * 「减少动态效果」的用户静态显示。
 */
const gateImage = '/image/gate-dove-anim.webp'
</script>

<template>
  <div class="ab-panel" aria-hidden="true">
    <img class="ab-photo" :src="gateImage" alt="" decoding="async" />
    <div class="ab-scrim"></div>
    <div class="ab-grain"></div>
  </div>
</template>

<style scoped>
.ab-panel {
  position: relative;
  overflow: hidden;
  background: #0b1d16;
}

/* 竖屏动图放进横向比它宽的栏位：两侧用同一帧虚化填满，中间完整显示，不裁鸟 */
.ab-panel::before {
  content: '';
  position: absolute;
  inset: -10%;
  background: url('/image/gate-dove-poster.jpg') center 42% / cover no-repeat;
  filter: blur(18px) saturate(.85) brightness(.62);
}

.ab-photo {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  object-fit: cover;
  object-position: 50% 46%;
  filter: saturate(.92) contrast(1.03) brightness(.97);
}

.ab-scrim {
  position: absolute;
  inset: 0;
  background:
    linear-gradient(180deg, rgba(8, 24, 18, .42) 0%, rgba(8, 24, 18, .06) 38%, rgba(6, 20, 15, .46) 82%, rgba(5, 17, 13, .62) 100%),
    radial-gradient(120% 90% at 20% 10%, rgba(9, 30, 22, .55), transparent 62%);
}

.ab-grain {
  position: absolute;
  inset: 0;
  opacity: .18;
  mix-blend-mode: overlay;
  background-image: radial-gradient(rgba(255, 255, 255, .55) .5px, transparent .6px);
  background-size: 3px 3px;
}

@media (prefers-reduced-motion: reduce) {
  .ab-photo { display: none; }
}
</style>
