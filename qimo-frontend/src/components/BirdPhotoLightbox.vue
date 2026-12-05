<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { ChevronLeft, ChevronRight, X } from 'lucide-vue-next'

const props = defineProps({
  photos: { type: Array, default: () => [] },
  startIndex: { type: Number, default: 0 }
})
const emit = defineEmits(['close'])
const index = ref(0)

const current = computed(() => props.photos[index.value] || null)
const hasMany = computed(() => props.photos.length > 1)

onMounted(() => {
  index.value = Math.min(
    Math.max(0, Number(props.startIndex) || 0),
    Math.max(0, props.photos.length - 1))
  document.body.style.overflow = 'hidden'
  window.addEventListener('keydown', onKeydown)
})

onBeforeUnmount(() => {
  document.body.style.overflow = ''
  window.removeEventListener('keydown', onKeydown)
})

function onKeydown(event) {
  if (event.key === 'Escape') emit('close')
  if (event.key === 'ArrowLeft') move(-1)
  if (event.key === 'ArrowRight') move(1)
}

function move(step) {
  if (!props.photos.length) return
  index.value = (index.value + step + props.photos.length) % props.photos.length
}
</script>

<template>
  <Teleport to="body">
    <div class="photo-lightbox" @click.self="emit('close')">
      <button class="photo-lightbox-close" type="button" aria-label="关闭照片" @click="emit('close')"><X :size="22" /></button>
      <button v-if="hasMany" class="photo-lightbox-nav previous" type="button" aria-label="上一张" @click="move(-1)"><ChevronLeft :size="28" /></button>
      <figure v-if="current">
        <img :src="current.imageUrl" :alt="current.caption || current.speciesName || '鸟类照片'" />
        <figcaption>
          <strong>{{ current.caption || current.speciesName }}</strong>
          <span>
            {{ current.photographer || '观鸟者投稿' }}
            <template v-if="current.observedAt"> · {{ current.observedAt }}</template>
            · {{ index + 1 }} / {{ photos.length }}
          </span>
        </figcaption>
      </figure>
      <button v-if="hasMany" class="photo-lightbox-nav next" type="button" aria-label="下一张" @click="move(1)"><ChevronRight :size="28" /></button>
    </div>
  </Teleport>
</template>

<style scoped>
.photo-lightbox { position: fixed; z-index: 2600; inset: 0; display: grid; grid-template-columns: 64px minmax(0, 1fr) 64px; align-items: center; padding: 28px; background: rgba(4,13,9,.91); backdrop-filter: blur(8px); }
.photo-lightbox figure { min-width: 0; max-height: calc(100vh - 56px); display: flex; flex-direction: column; align-items: center; gap: 12px; margin: 0; }
.photo-lightbox img { max-width: 100%; max-height: calc(100vh - 135px); object-fit: contain; box-shadow: 0 24px 80px rgba(0,0,0,.45); }
.photo-lightbox figcaption { display: flex; flex-direction: column; align-items: center; gap: 4px; color: #fff; text-align: center; }
.photo-lightbox figcaption strong { font-size: 13px; }
.photo-lightbox figcaption span { color: #aebdb5; font-size: 9px; }
.photo-lightbox-close, .photo-lightbox-nav { display: grid; place-items: center; border: 1px solid rgba(255,255,255,.22); background: rgba(255,255,255,.09); color: #fff; cursor: pointer; }
.photo-lightbox-close { position: fixed; top: 18px; right: 18px; width: 39px; height: 39px; border-radius: 50%; }
.photo-lightbox-nav { width: 48px; height: 48px; border-radius: 50%; }
.photo-lightbox-nav.previous { justify-self: start; }
.photo-lightbox-nav.next { justify-self: end; }
@media (max-width: 640px) {
  .photo-lightbox { grid-template-columns: 1fr; padding: 14px; }
  .photo-lightbox-nav { position: fixed; bottom: 18px; z-index: 1; }
  .photo-lightbox-nav.previous { left: 18px; }
  .photo-lightbox-nav.next { right: 18px; }
  .photo-lightbox img { max-height: calc(100vh - 145px); }
}
</style>
