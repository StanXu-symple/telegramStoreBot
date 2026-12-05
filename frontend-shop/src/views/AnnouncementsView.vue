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

    <div v-if="items.length > 0" style="display: flex; flex-direction: column; gap: 18px; margin-top: 8px;">
      <article v-for="ann in items" :key="ann.id" :id="`ann-${ann.id}`" class="gt-panel" style="margin-bottom: 0;">
        <div class="gt-news-meta">
          <span class="gt-pill-badge">{{ ann.typeLabel }}</span>
          <span>{{ ann.createdAt }}</span>
        </div>
        <h2 class="gt-serif" style="margin: 0 0 14px; font-size: 21px;">{{ ann.title }}</h2>
        <div
          class="gt-typora gt-typora--announcement"
          @click="handleMarkdownClick"
          v-html="renderTyporaMarkdown(ann.content)"
        ></div>
      </article>
    </div>

    <div v-else-if="!loading" class="gt-empty-dashed" style="margin-top: 12px;">
      <div style="font-size: 15px; font-weight: 600;">暂无相关商城公告</div>
    </div>
  </div>
</template>

<script setup>
// 商城公告动态列表视图组件（支持 Markdown / Typora 富排版正文渲染与代码块一键复制）
import { ref, onMounted } from 'vue'
import { shopApi } from '../api/shop'
import { copyToClipboard } from '../stores/shopState'
import { renderTyporaMarkdown } from '../utils/typoraMarkdown'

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

function handleMarkdownClick(event) {
  const copyBtn = event.target.closest('[data-md-copy]')
  if (copyBtn) {
    const block = copyBtn.closest('.gt-md-codeblock')
    const codeEl = block ? block.querySelector('code') : null
    if (codeEl && codeEl.textContent) {
      copyToClipboard(codeEl.textContent, '代码内容已复制')
    }
    return
  }
  const anchorLink = event.target.closest('[data-md-anchor]')
  if (anchorLink) {
    event.preventDefault()
    const targetId = anchorLink.getAttribute('data-md-anchor')
    const headingEl = targetId ? document.getElementById(targetId) : null
    if (headingEl) {
      headingEl.scrollIntoView({ behavior: 'smooth', block: 'start' })
    }
  }
}

onMounted(() => fetchAnnouncements(''))
</script>
