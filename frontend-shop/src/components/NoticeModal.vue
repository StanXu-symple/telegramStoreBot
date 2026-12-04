<template>
  <div v-if="visible && notice" class="gt-modal-backdrop" role="dialog" aria-modal="true" @click.self="close">
    <div class="gt-modal-dialog">
      <button type="button" class="gt-modal-close" aria-label="关闭" @click="close">&times;</button>
      <div class="gt-modal-head">
        <span class="gt-modal-icon">📢</span>
        <div>
          <div class="gt-eyebrow" style="margin-bottom: 2px;">SHOPPING NOTICE</div>
          <h3 class="gt-serif gt-gold-text" style="margin: 0; font-size: 20px;">{{ notice.title }}</h3>
        </div>
      </div>
      <div class="gt-modal-body">{{ notice.content }}</div>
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
// 首页置顶购物提示弹窗组件（支持今日不再提示与永久不再提示本地记忆）
import { ref, watch } from 'vue'

const props = defineProps({
  notice: { type: Object, default: null }
})

const visible = ref(false)

function checkShouldShow(n) {
  if (!n || !n.id) {
    visible.value = false
    return
  }
  const today = new Date().toISOString().slice(0, 10)
  try {
    if (localStorage.getItem(`tg_shop_notice_forever_${n.id}`) === '1') return
    if (localStorage.getItem(`tg_shop_notice_today_${n.id}`) === today) return
  } catch (e) {}
  visible.value = true
}

watch(() => props.notice, (val) => checkShouldShow(val), { immediate: true })

function close() {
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
