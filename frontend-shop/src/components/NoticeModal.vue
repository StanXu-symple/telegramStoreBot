<template>
  <div v-if="visible && notice" class="gt-modal-backdrop" role="dialog" aria-modal="true" @click.self="close">
    <div class="gt-modal-dialog gt-modal-dialog--notice">
      <button type="button" class="gt-modal-close" aria-label="关闭" @click="close">&times;</button>
      <div class="gt-modal-head">
        <span class="gt-modal-icon">📢</span>
        <div>
          <div class="gt-eyebrow" style="margin-bottom: 2px;">SHOPPING NOTICE</div>
          <h3 class="gt-serif gt-gold-text" style="margin: 0; font-size: 20px;">{{ notice.title }}</h3>
        </div>
      </div>
      <div
        class="gt-modal-body gt-typora gt-typora--modal"
        @click="handleMarkdownClick"
        v-html="renderedNoticeHtml"
      ></div>
      <div class="gt-modal-foot">
        <div class="gt-modal-links">
          <button type="button" class="gt-text-btn" @click="muteToday">今日不再提示</button>
          <button type="button" class="gt-text-btn" @click="muteForever">不再提示</button>
        </div>
        <button type="button" class="gt-btn-gold gt-btn-sm gt-sheen" @click="close">我知道了</button>
      </div>
    </div>
  </div>
</template>

<script setup>
// 首页置顶购物提示弹窗组件（支持 Markdown 富排版渲染及今日/永久不再提示本地记忆）
import { computed, ref, watch } from 'vue'
import { copyToClipboard } from '../stores/shopState'
import { renderTyporaMarkdown } from '../utils/typoraMarkdown'

// 记录本次页面生命周期内已手动关闭的公告 ID，防止分类筛选或路由往返时同一条公告反复弹出
const dismissedNoticeIds = new Set()

const props = defineProps({
  notice: { type: Object, default: null }
})

const visible = ref(false)

const renderedNoticeHtml = computed(() => {
  if (!props.notice || !props.notice.content) return ''
  return renderTyporaMarkdown(props.notice.content)
})

function checkShouldShow(n) {
  if (!n || !n.id) {
    visible.value = false
    return
  }
  if (dismissedNoticeIds.has(n.id)) {
    visible.value = false
    return
  }
  const today = new Date().toISOString().slice(0, 10)
  try {
    if (localStorage.getItem(`tg_shop_notice_forever_${n.id}`) === '1') {
      visible.value = false
      return
    }
    if (localStorage.getItem(`tg_shop_notice_today_${n.id}`) === today) {
      visible.value = false
      return
    }
  } catch (e) {}
  visible.value = true
}

// 仅按公告主键 ID 变化触发判断，避免父组件重拉接口生成新对象引用时重复弹出
watch(() => props.notice?.id, () => checkShouldShow(props.notice), { immediate: true })

function handleMarkdownClick(event) {
  const copyBtn = event.target.closest('[data-md-copy]')
  if (copyBtn) {
    const block = copyBtn.closest('.gt-md-codeblock')
    const codeEl = block ? block.querySelector('code') : null
    if (codeEl && codeEl.textContent) {
      copyToClipboard(codeEl.textContent, '代码内容已复制')
    }
  }
}

function close() {
  if (props.notice?.id) {
    dismissedNoticeIds.add(props.notice.id)
  }
  visible.value = false
}

function muteToday() {
  if (props.notice?.id) {
    try {
      localStorage.setItem(`tg_shop_notice_today_${props.notice.id}`, new Date().toISOString().slice(0, 10))
    } catch (e) {}
  }
  close()
}

function muteForever() {
  if (props.notice?.id) {
    try {
      localStorage.setItem(`tg_shop_notice_forever_${props.notice.id}`, '1')
    } catch (e) {}
  }
  close()
}
</script>
