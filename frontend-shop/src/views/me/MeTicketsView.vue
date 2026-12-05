<template>
  <div>
    <div class="gt-me-head">
      <div class="gt-me-head-left">
        <div class="gt-me-head-icon">💬</div>
        <div>
          <h2 class="gt-serif" style="margin: 0; font-size: 24px;">售后工单</h2>
          <div style="font-size: 13px; color: var(--ink-3);">提交订单咨询或质保问题，客服回复将在此实时更新</div>
        </div>
      </div>
      <button type="button" class="gt-btn-outline gt-btn-sm" @click="loadTickets">刷新列表</button>
    </div>

    <div v-if="errorMsg" class="gt-alert gt-alert-error">{{ errorMsg }}</div>

    <!-- 即时多渠道人工售后联系方式（后台配置开启后同步生效） -->
    <div
      v-if="shopState.supportChannels.length > 0 || shopState.supportNote"
      class="gt-panel"
    >
      <div style="display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 10px; margin-bottom: 12px;">
        <h3 class="gt-panel-title" style="margin: 0;">🎧 官方即时售后渠道</h3>
        <span style="font-size: 12.5px; color: var(--ink-3);">除在线工单外，您也可复制账号或扫码直联客服</span>
      </div>
      <SupportChannelsPanel variant="compact" />
    </div>

    <!-- 新建工单表单 -->
    <div class="gt-panel">
      <h3 class="gt-panel-title">发起新工单</h3>
      <form @submit.prevent="handleCreate">
        <div class="gt-form-group">
          <label class="gt-field-title" style="display: block;">工单主题 *</label>
          <input
            v-model.trim="subject"
            type="text"
            class="gt-input"
            required
            maxlength="80"
            placeholder="例如：订单 ORD... 账号登录协助 / 充值咨询"
          />
        </div>
        <div class="gt-form-group">
          <label class="gt-field-title" style="display: block;">详细问题描述 *</label>
          <textarea
            v-model.trim="content"
            rows="3"
            class="gt-textarea"
            required
            placeholder="请附上相关订单号与具体现象，方便客服第一时间为您核查处理"
          ></textarea>
        </div>
        <HumanVerifyBox ref="captchaRef" v-model="captchaPayload" />
        <button type="submit" class="gt-btn-gold gt-sheen" :disabled="creating">
          {{ creating ? '正在提交...' : '📨 提交工单' }}
        </button>
      </form>
    </div>

    <!-- 当前选中的工单对话详情 -->
    <div v-if="activeDetail" class="gt-order-card" style="margin-top: 0;">
      <div style="display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 10px; margin-bottom: 14px;">
        <div>
          <span class="gt-eyebrow" style="margin-bottom: 2px;">TICKET {{ activeDetail.ticket.ticketNo }}</span>
          <h3 class="gt-serif" style="margin: 0; font-size: 20px;">{{ activeDetail.ticket.subject }}</h3>
        </div>
        <div style="display: flex; align-items: center; gap: 8px;">
          <span class="gt-pill-badge">{{ activeDetail.ticket.statusLabel }}</span>
          <button
            v-if="activeDetail.ticket.status !== 'CLOSED'"
            type="button"
            class="gt-btn-outline gt-btn-sm"
            style="color: var(--danger);"
            @click="handleCloseTicket(activeDetail.ticket.bareTicketNo)"
          >
            关闭工单
          </button>
          <button type="button" class="gt-btn-outline gt-btn-sm" @click="activeDetail = null">收起</button>
        </div>
      </div>

      <div style="display: flex; flex-direction: column; gap: 10px; margin-bottom: 16px;">
        <div
          v-for="r in activeDetail.replies"
          :key="r.id"
          style="padding: 12px 15px; border-radius: 12px; border: 1px solid var(--border);"
          :style="{ background: r.authorType === 'ADMIN' ? 'var(--confirm-box-bg)' : 'var(--surface)' }"
        >
          <div style="display: flex; justify-content: space-between; font-size: 12px; color: var(--ink-3); margin-bottom: 4px;">
            <strong :style="{ color: r.authorType === 'ADMIN' ? 'var(--gold-strong)' : 'var(--ink)' }">
              {{ r.authorType === 'ADMIN' ? '🎧 官方客服' : '👤 我' }}
            </strong>
            <span>{{ r.createdAt }}</span>
          </div>
          <div style="font-size: 14px; white-space: pre-line; color: var(--ink);">{{ r.content }}</div>
        </div>
      </div>

      <form v-if="activeDetail.ticket.status !== 'CLOSED'" @submit.prevent="handleReply">
        <div style="display: flex; gap: 10px;">
          <input v-model.trim="replyText" type="text" class="gt-input" required placeholder="输入补充说明或追问内容..." />
          <button type="submit" class="gt-btn-gold gt-btn-sm gt-sheen" style="height: 44px; padding: 0 18px; flex-shrink: 0;">
            发送回复
          </button>
        </div>
      </form>
    </div>

    <!-- 工单列表 -->
    <div class="gt-panel" style="margin-bottom: 0;">
      <h3 class="gt-panel-title">我的工单记录</h3>
      <div v-if="tickets.length > 0" style="display: flex; flex-direction: column; gap: 10px;">
        <div v-for="t in tickets" :key="t.id" class="gt-lookup-row" style="padding: 14px 18px;">
          <div>
            <div style="display: flex; align-items: center; gap: 8px; margin-bottom: 4px;">
              <code style="color: var(--gold-strong); font-weight: 700;">{{ t.ticketNo }}</code>
              <strong>{{ t.subject }}</strong>
              <span class="gt-pill-badge">{{ t.statusLabel }}</span>
            </div>
            <div style="font-size: 12px; color: var(--ink-3); font-family: var(--font-mono);">
              更新于 {{ t.updatedAt }}
            </div>
          </div>
          <button type="button" class="gt-btn-outline gt-btn-sm" @click="openTicket(t.bareTicketNo)">查看对话</button>
        </div>
      </div>
      <div v-else class="gt-empty-dashed" style="margin-bottom: 0; padding: 36px 20px;">
        暂无售后工单记录
      </div>
    </div>
  </div>
</template>

<script setup>
// 个人中心「售后工单」子视图
import { ref, onMounted } from 'vue'
import { shopApi } from '../../api/shop'
import { shopState, showToast } from '../../stores/shopState'
import HumanVerifyBox from '../../components/HumanVerifyBox.vue'
import SupportChannelsPanel from '../../components/SupportChannelsPanel.vue'

const tickets = ref([])
const activeDetail = ref(null)
const subject = ref('')
const content = ref('')
const replyText = ref('')
const creating = ref(false)
const errorMsg = ref('')
const captchaRef = ref(null)
const captchaPayload = ref({ captchaToken: '', honeypot: '' })

async function loadTickets() {
  errorMsg.value = ''
  try {
    tickets.value = await shopApi.meTickets()
  } catch (e) {
    errorMsg.value = e.message || '加载工单失败'
  }
}

async function openTicket(bareNo) {
  errorMsg.value = ''
  try {
    activeDetail.value = await shopApi.ticketDetail(bareNo)
  } catch (e) {
    errorMsg.value = e.message || '加载工单详情失败'
  }
}

async function handleCreate() {
  if (creating.value) return
  creating.value = true
  errorMsg.value = ''
  try {
    const humanCheck = captchaRef.value ? await captchaRef.value.ensurePayload() : captchaPayload.value
    const created = await shopApi.createTicket({
      subject: subject.value,
      content: content.value,
      captchaToken: humanCheck.captchaToken,
      honeypot: humanCheck.honeypot
    })
    subject.value = ''
    content.value = ''
    showToast('工单已提交，客服将尽快回复')
    captchaRef.value?.reset()
    await loadTickets()
    await openTicket(created.bareTicketNo)
  } catch (e) {
    errorMsg.value = e.message || '提交工单失败'
    captchaRef.value?.reset()
  } finally {
    creating.value = false
  }
}

async function handleReply() {
  if (!activeDetail.value || !replyText.value) return
  try {
    const bareNo = activeDetail.value.ticket.bareTicketNo
    activeDetail.value = await shopApi.replyTicket(bareNo, replyText.value)
    replyText.value = ''
    showToast('回复已发送')
    await loadTickets()
  } catch (e) {
    errorMsg.value = e.message || '发送回复失败'
  }
}

async function handleCloseTicket(bareNo) {
  if (!window.confirm('确认关闭该工单吗？')) return
  try {
    await shopApi.closeTicket(bareNo)
    showToast('工单已关闭')
    await openTicket(bareNo)
    await loadTickets()
  } catch (e) {
    errorMsg.value = e.message || '关闭工单失败'
  }
}

onMounted(() => {
  loadTickets()
})
</script>
