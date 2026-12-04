<template>
  <div class="gt-container" style="padding-bottom: 56px;">
    <div class="gt-page-head">
      <div class="gt-breadcrumb">
        <RouterLink to="/">首页</RouterLink>
        <span>&gt;</span>
        <span>公告动态</span>
      </div>
      <h1 class="gt-serif gt-page-title">商城公告与上新动态</h1>
      <p class="gt-page-sub">第一时间了解新品上架、库存补货、限时闪购与重要通知</p>
    </div>

    <div class="gt-cat-pills">
      <button type="button" class="gt-cat-pill" :class="{ 'is-active': !selectedType }" @click="selectType('')">
        全部动态
      </button>
      <button
        v-for="t in types"
        :key="t.code"
        type="button"
        class="gt-cat-pill"
        :class="{ 'is-active': selectedType === t.code }"
        @click="selectType(t.code)"
      >
        {{ t.label }}
      </button>
    </div>

    <div v-if="items.length > 0" style="display: flex; flex-direction: column; gap: 16px; margin-top: 8px;">
      <article v-for="ann in items" :key="ann.id" class="gt-panel" style="margin-bottom: 0;">
        <div class="gt-news-meta">
          <span class="gt-pill-badge">{{ ann.typeLabel }}</span>
          <span>{{ ann.createdAt }}</span>
        </div>
        <h2 class="gt-serif" style="margin: 0 0 10px; font-size: 20px;">{{ ann.title }}</h2>
        <div style="white-space: pre-line; color: var(--ink-2); line-height: 1.75;">{{ ann.content }}</div>
      </article>
    </div>

    <div v-else-if="!loading" class="gt-empty-dashed" style="margin-top: 12px;">
      <div style="font-size: 15px; font-weight: 600;">暂无相关商城公告</div>
    </div>
  </div>
</template>

<script setup>
// 商城公告动态列表视图组件
import { ref, onMounted } from 'vue'
import { shopApi } from '../api/shop'

const loading = ref(true)
const selectedType = ref('')
const types = ref([])
const items = ref([])

async function fetchAnnouncements(type = '') {
  loading.value = true
  try {
    const res = await shopApi.announcements(type)
    types.value = res.types || []
    items.value = res.announcements || []
  } finally {
    loading.value = false
  }
}

function selectType(code) {
  selectedType.value = code
  fetchAnnouncements(code)
}

onMounted(() => fetchAnnouncements(''))
</script>
