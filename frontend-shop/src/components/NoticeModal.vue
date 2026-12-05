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

<script>
// 模块级单例集合：跨组件实例与全站路由切换持久记录本次访问已展示/关闭过的公告 ID
const sessionHandledNoticeIds = new Set()
</script>

<script setup>
/**
 * 全站首次访问购物提示弹窗组件（由 App.vue 全局唯一挂载）。
 * 规则：
 * 1. 用户从任意路由首次进入站点时检测并弹出一次置顶公告，不再绑定或锁定在首页；
 * 2. 关闭后同步写入模块级内存集合与 sessionStorage，确保切换导航（如全部商品 <-> 首页）及同会话内绝不重复弹出；
 * 3. 支持「今日不再提示」与「不再提示」跨会话 localStorage 记忆。
 */
import { computed, ref, watch } from 'vue'
import { copyToClipboard } from '../stores/shopState'
import { renderTyporaMarkdown } from '../utils/typoraMarkdown'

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
  if (sessionHandledNoticeIds.has(n.id)) {
    visible.value = false
    return
  }
  const today = new Date().toISOString().slice(0, 10)
  try {
    if (sessionStorage.getItem(`tg_shop_notice_session_${n.id}`) === '1') {
      sessionHandledNoticeIds.add(n.id)
      visible.value = false
      return
    }
    if (localStorage.getItem(`tg_shop_notice_forever_${n.id}`) === '1') {
      sessionHandledNoticeIds.add(n.id)
      visible.value = false
      return
    }
    if (localStorage.getItem(`tg_shop_notice_today_${n.id}`) === today) {
      sessionHandledNoticeIds.add(n.id)
      visible.value = false
      return
    }
  } catch (e) {}

  // 一旦首次进站判定弹出，立即标记本次访问会话已触发，避免后续任何状态刷新再次唤醒
  sessionHandledNoticeIds.add(n.id)
  try {
    sessionStorage.setItem(`tg_shop_notice_session_${n.id}`, '1')
  } catch (e) {}
  visible.value = true
}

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
    sessionHandledNoticeIds.add(props.notice.id)
    try {
      sessionStorage.setItem(`tg_shop_notice_session_${props.notice.id}`, '1')
    } catch (e) {}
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
