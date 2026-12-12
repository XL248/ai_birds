<script setup>
import { computed } from 'vue'
import { NotebookPen, Trophy } from 'lucide-vue-next'
import { useRoute, useRouter } from 'vue-router'
import DiaryPage from './DiaryPage.vue'
import { useSessionStore } from '../stores/session.js'
import LeaderboardPage from './LeaderboardPage.vue'

const route = useRoute()
const router = useRouter()
const session = useSessionStore()
const activeTab = computed(() =>
  route.query.tab === 'leaderboard' ? 'leaderboard' : 'diary')

function selectTab(tab) {
  router.push({
    path: '/community',
    query: tab === 'leaderboard' ? { tab: 'leaderboard' } : {}
  })
}
</script>

<template>
  <section class="page-banner community-banner">
    <div class="page-width banner-content">
      <p class="eyebrow">OBSERVER COMMUNITY</p>
      <h1>观鸟社区</h1>
      <p>阅读公开观察记录，或查看同行者的长期积累。</p>
    </div>
  </section>

  <div class="page-width community-tabs" role="tablist" aria-label="社区内容">
    <button type="button" role="tab" :aria-selected="activeTab === 'diary'" :class="{ selected: activeTab === 'diary' }" @click="selectTab('diary')">
      <NotebookPen :size="16" /> 观鸟日记
    </button>
    <button type="button" role="tab" :aria-selected="activeTab === 'leaderboard'" :class="{ selected: activeTab === 'leaderboard' }" @click="selectTab('leaderboard')">
      <Trophy :size="16" /> 排行榜
    </button>
  </div>

  <DiaryPage v-if="activeTab === 'diary'" embedded :compose="!!session.user" />
  <LeaderboardPage v-else embedded />
</template>

<style scoped>
.community-banner { min-height: 225px; }
.community-tabs { display: flex; gap: 4px; padding-top: 24px; border-bottom: 1px solid var(--line); }
.community-tabs button { min-height: 43px; display: inline-flex; align-items: center; gap: 7px; padding: 0 16px; border: 0; border-bottom: 2px solid transparent; background: transparent; color: #718279; font-size: 12px; cursor: pointer; }
.community-tabs button.selected { border-bottom-color: var(--forest); color: var(--forest); font-weight: 700; }
:deep(.content-section.is-embedded) { padding-top: 28px; padding-bottom: 70px; }
:deep(.diary-layout.is-embedded) { grid-template-columns: 1fr; }
@media (max-width: 560px) {
  .community-banner { min-height: 190px; }
  .community-tabs { padding-top: 15px; }
  .community-tabs button { flex: 1; justify-content: center; }
}
</style>
