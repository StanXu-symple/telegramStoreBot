<template>
  <div class="gt-container">
    <div class="gt-page-head">
      <div class="gt-breadcrumb">
        <RouterLink to="/">首页</RouterLink>
        <span>&gt;</span>
        <RouterLink to="/me/orders">我的订单</RouterLink>
        <span>&gt;</span>
        <span>订单详情</span>
      </div>
      <h1 class="gt-serif gt-page-title">
        {{ order?.orderType === 'RECHARGE' ? '余额充值收银台' : '订单收银与凭证中心' }}
      </h1>

      <div class="gt-steps-bar">
        <span class="gt-step-pill is-done">
          <span class="gt-step-circle">✓</span>
          <span>创建订单</span>
        </span>
        <span class="gt-step-line"></span>
        <span class="gt-step-pill is-active">
          <span class="gt-step-circle">2</span>
          <span>{{ order?.orderType === 'RECHARGE' ? '完成支付与入账' : '支付与提取卡密' }}</span>
        </span>
      </div>
    </div>

    <div v-if="errorMsg" class="gt-alert gt-alert-error">{{ errorMsg }}</div>

    <div v-if="detail && detail.authorized && order" class="gt-checkout-grid">
      <div>
        <!-- 1A. 商品订单已交付卡密保险箱 -->
        <div v-if="order.deliveryContent" class="gt-secret-vault">
          <div style="display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 10px;">
            <div>
              <span class="gt-eyebrow" style="margin-bottom: 2px;">DELIVERED CREDENTIALS</span>
              <h2 class="gt-serif" style="margin: 0; font-size: 22px;">🎉 发货成功 · 您的卡密凭证</h2>
            </div>
            <span class="gt-pill-badge" style="background: var(--success-soft); color: var(--success);">已交付</span>
          </div>

          <pre class="gt-secret-body">{{ order.deliveryContent }}</pre>

          <div style="display: flex; flex-wrap: wrap; gap: 10px;">
            <button type="button" class="gt-btn-gold gt-btn-sm gt-sheen" @click="copyToClipboard(order.deliveryContent, '全部卡密已复制')">
              📋 复制内容
            </button>
            <button type="button" class="gt-btn-outline gt-btn-sm" @click="downloadKeys">
              💾 下载卡密 (.txt)
            </button>
          </div>
        </div>

        <!-- 1B. 余额充值订单已完成提示 -->
        <div v-else-if="order.orderType === 'RECHARGE' && order.status === 'COMPLETED'" class="gt-secret-vault">
          <span class="gt-eyebrow" style="margin-bottom: 4px;">WALLET CREDITED</span>
          <h2 class="gt-serif" style="margin: 0 0 8px; font-size: 22px;">✅ 余额充值已到账</h2>
          <p style="margin: 0 0 16px; color: var(--ink-2);">
            充值金额 <strong>{{ shopState.currencySymbol }}{{ order.totalAmount }} {{ shopState.storeCurrency }}</strong> 已自动计入您的个人钱包余额。
          </p>
          <div style="display: flex; gap: 10px;">
            <RouterLink to="/me/wallet" class="gt-btn-gold gt-btn-sm gt-sheen">返回我的钱包</RouterLink>
            <RouterLink to="/products" class="gt-btn-outline gt-btn-sm">去选购商品</RouterLink>
          </div>
        </div>

        <!-- 2. 待支付收银台面板 -->
        <div v-if="order.status === 'PENDING_PAYMENT'" class="gt-panel">
          <div style="display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 10px; margin-bottom: 16px;">
            <h2 class="gt-panel-title" style="margin: 0;">请完成支付</h2>
            <span v-if="remaining > 0" class="gt-countdown">
              <span>⏰ 剩余支付时间</span>
              <span>{{ formattedCountdown }}</span>
            </span>
          </div>

          <!-- USDT 精确金额转账 -->
          <div v-if="order.paymentMethod === 'USDT'">
            <div class="gt-callout-amber" style="margin-top: 0; margin-bottom: 16px;">
              <strong>⚠️ 精确金额识别提醒：</strong>
              请务必使用 <strong>{{ detail.usdtNetworkName }}</strong> 网络，严格按下方包含 4 位小数的精确金额转账（尾数用于自动匹配订单，请勿四舍五入）。
            </div>

            <div class="gt-field-title">精确应付金额（USDT）</div>
            <div class="gt-copy-field" style="margin-bottom: 14px;">
              <strong style="font-size: 18px; color: var(--gold-strong);">{{ order.payAmount }} USDT</strong>
              <button type="button" class="gt-btn-outline gt-btn-sm" @click="copyToClipboard(order.payAmount, '精确金额已复制')">复制金额</button>
            </div>

            <div class="gt-field-title">USDT 收款地址（{{ detail.usdtNetworkName }} 网络）</div>
            <div class="gt-copy-field" style="margin-bottom: 14px;">
              <span>{{ detail.usdtAddress }}</span>
              <button type="button" class="gt-btn-outline gt-btn-sm" @click="copyToClipboard(detail.usdtAddress, '收款地址已复制')">复制地址</button>
            </div>

            <p style="font-size: 13px; color: var(--ink-3); margin: 0 0 16px;">{{ detail.usdtNote }}</p>

            <form style="padding-top: 14px; border-top: 1px solid var(--border);" @submit.prevent="handleSubmitProof">
              <label class="gt-field-title" style="display: block;">已转账但未自动跳转？可手动提交交易哈希（TxHash）加速核实</label>
              <div style="display: flex; gap: 10px;">
                <input v-model.trim="proofInput" type="text" class="gt-input" required placeholder="粘贴链上交易哈希 TxHash..." />
                <button type="submit" class="gt-btn-outline" style="flex-shrink: 0;">提交凭证</button>
              </div>
            </form>
          </div>

          <!-- 第三方在线支付网关 -->
          <div v-else-if="order.paymentMethod === 'THIRD_PARTY'">
            <p style="font-size: 14px; color: var(--ink-2); margin: 0 0 18px;">
              请点击下方按钮前往在线收银台完成付款，支付成功后本页面将自动刷新并发放权益。
            </p>
            <a
              v-if="order.paymentUrl"
              :href="order.paymentUrl"
              target="_blank"
              rel="noopener"
              class="gt-btn-gold gt-sheen"
              style="width: 100%; height: 48px; margin-bottom: 12px;"
            >
              🌐 立即前往收银台支付
            </a>
            <div v-else class="gt-alert gt-alert-error">
              在线支付网关收银台地址尚未配置，请联系店铺客服或更换其他支付方式。
            </div>
          </div>

          <!-- 人工转账确认 -->
          <div v-else-if="order.paymentMethod === 'MANUAL'">
            <div class="gt-callout-amber" style="margin-top: 0; margin-bottom: 16px; white-space: pre-line;">{{ detail.manualInstructions }}</div>
            <form @submit.prevent="handleSubmitProof">
              <label class="gt-field-title" style="display: block;">提交付款单号 / 转账回执说明 *</label>
              <textarea
                v-model.trim="proofInput"
                rows="3"
                class="gt-textarea"
                required
                placeholder="请输入支付宝/微信/银行转账单号或付款人备注，提交后管理员将尽快为您核实"
              ></textarea>
              <button type="submit" class="gt-btn-gold gt-sheen" style="margin-top: 12px;">📤 提交付款凭证</button>
            </form>
          </div>

          <!-- 测试模式专属：一键挡板模拟到账 -->
          <div
            v-if="order.testOrder && detail.testModeEnabled"
            style="margin-top: 18px; padding: 16px; border-radius: 12px; border: 1px dashed var(--gold); background: var(--gold-soft);"
          >
            <div style="font-size: 13.5px; font-weight: 700; color: var(--gold-strong); margin-bottom: 6px;">
              🧪 测试模式（挡板支付订单）
            </div>
            <p style="font-size: 12.5px; color: var(--ink-2); margin: 0 0 12px;">
              当前订单为测试订单，点击下方按钮可走完整生产验签/匹配链路模拟支付成功。
            </p>
            <button type="button" class="gt-btn-gold gt-btn-sm gt-sheen" @click="handleSimulateTest">🧪 一键模拟支付到账</button>
          </div>
        </div>

        <!-- 3. 待审核 / 已支付待人工发货 -->
        <div v-if="order.status === 'PENDING_REVIEW' || order.status === 'PAID_WAITING_DELIVERY'" class="gt-panel">
          <h2 class="gt-panel-title">
            {{ order.status === 'PENDING_REVIEW' ? '⏳ 已提交凭证，等待客服核实收款' : '📦 已确认付款，等待人工/官方发货' }}
          </h2>
          <p style="color: var(--ink-2); margin: 0 0 14px;">
            店长正在加紧处理您的订单，处理完成后可在当前页或「个人中心 · 我的订单」查看交付结果。
          </p>
          <button type="button" class="gt-btn-outline gt-btn-sm" @click="fetchOrder">🔄 刷新订单状态</button>
        </div>

        <!-- 4. 已取消 / 已过期 / 已退款 -->
        <div v-if="order.status === 'CANCELLED' || order.status === 'EXPIRED' || order.status === 'REFUNDED'" class="gt-panel">
          <h2 class="gt-panel-title">订单状态：{{ order.statusLabel }}</h2>
          <p style="color: var(--ink-3); margin: 0 0 16px;">该笔订单已结束，预占库存已自动释放。</p>
          <RouterLink v-if="order.productId" :to="`/products/${order.productId}`" class="gt-btn-gold gt-btn-sm gt-sheen">
            重新选购该商品
          </RouterLink>
          <RouterLink v-else to="/me/wallet" class="gt-btn-outline gt-btn-sm">返回我的钱包</RouterLink>
        </div>
      </div>

      <!-- 右栏：订单档案与操作 -->
      <aside class="gt-checkout-aside">
        <div class="gt-panel">
          <h2 class="gt-panel-title">订单档案</h2>

          <div class="gt-summary-row">
            <span>订单编号</span>
            <button
              type="button"
              class="gt-text-btn"
              style="font-family: var(--font-mono); color: var(--ink); font-weight: 600;"
              @click="copyToClipboard(order.orderNo, '订单号已复制')"
            >
              {{ order.orderNo }} 📋
            </button>
          </div>
          <div class="gt-summary-row">
            <span>当前状态</span>
            <span class="gt-pill-badge">{{ order.statusLabel }}</span>
          </div>
          <div class="gt-summary-row">
            <span>订单内容</span>
            <span style="font-weight: 600; text-align: right;">{{ order.productName }} × {{ order.quantity }}</span>
          </div>
          <div class="gt-summary-row">
            <span>支付方式</span>
            <span>{{ order.paymentMethodLabel }}</span>
          </div>
          <div class="gt-summary-row">
            <span>交付方式</span>
            <span>{{ order.deliveryTypeLabel }}</span>
          </div>
          <div class="gt-summary-row">
            <span>下单时间</span>
            <span>{{ order.createdAt }}</span>
          </div>
          <div v-if="order.paidAt" class="gt-summary-row">
            <span>支付时间</span>
            <span>{{ order.paidAt }}</span>
          </div>
          <div class="gt-summary-total">
            <span>实付总额</span>
            <span style="font-size: 19px; color: var(--gold-strong); font-variant-numeric: tabular-nums;">
              {{ order.payAmount }} {{ order.payCurrency }}
            </span>
          </div>

          <div style="display: flex; flex-direction: column; gap: 10px; margin-top: 18px;">
            <button type="button" class="gt-btn-outline" style="width: 100%;" @click="fetchOrder">
              🔄 刷新订单状态
            </button>
            <RouterLink to="/me/orders" class="gt-btn-outline" style="width: 100%;">
              返回我的订单
            </RouterLink>
            <button
              v-if="order.status === 'PENDING_PAYMENT' || order.status === 'PENDING_REVIEW'"
              type="button"
              class="gt-btn-outline"
              style="width: 100%; color: var(--danger);"
              @click="handleCancelOrder"
            >
              取消订单
            </button>
          </div>
        </div>

        <!-- 卡密与订单专属多渠道售后面板 -->
        <div class="gt-panel" style="margin-bottom: 0;">
          <span class="gt-eyebrow">AFTER-SALES SUPPORT</span>
          <h2 class="gt-panel-title">🎧 卡密售后与客服</h2>
          <p style="margin: 0 0 14px; font-size: 13px; color: var(--ink-3);">
            如遇卡密核销疑问、代发催办或质保服务，请复制订单号联系以下任一官方客服渠道，或提交在线工单：
          </p>
          <SupportChannelsPanel />
          <div style="margin-top: 14px;">
            <RouterLink to="/me/tickets" class="gt-btn-outline" style="width: 100%;">
              💬 提交在线售后工单
            </RouterLink>
          </div>
        </div>
      </aside>
    </div>
  </div>
</template>

<script setup>
// 会员订单收银台、状态轮询与卡密保险箱视图组件
import { ref, computed, watch, onBeforeUnmount } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { shopApi } from '../api/shop'
import { shopState, showToast, copyToClipboard, loadBootstrap } from '../stores/shopState'
import SupportChannelsPanel from '../components/SupportChannelsPanel.vue'

const route = useRoute()
const router = useRouter()

const detail = ref(null)
const errorMsg = ref('')
const proofInput = ref('')
const remaining = ref(0)

let countdownTimer = null
let pollTimer = null

const order = computed(() => detail.value?.order || null)

const formattedCountdown = computed(() => {
  const sec = Math.max(0, remaining.value)
  const m = Math.floor(sec / 60)
  const s = sec % 60
  return `${m < 10 ? '0' + m : m}:${s < 10 ? '0' + s : s}`
})

function clearTimers() {
  if (countdownTimer) {
    clearInterval(countdownTimer)
    countdownTimer = null
  }
  if (pollTimer) {
    clearInterval(pollTimer)
    pollTimer = null
  }
}

function setupTimers() {
  clearTimers()
  if (!detail.value?.authorized || detail.value.order?.status !== 'PENDING_PAYMENT') return

  remaining.value = Number(detail.value.remainingSeconds || 0)
  if (remaining.value > 0) {
    countdownTimer = setInterval(() => {
      remaining.value -= 1
      if (remaining.value <= 0) {
        clearTimers()
        fetchOrder()
      }
    }, 1000)
  }

  const orderNo = detail.value.orderNo
  pollTimer = setInterval(async () => {
    try {
      const st = await shopApi.orderStatus(orderNo)
      if (st && st.authorized && st.terminalOrPaid) {
        await fetchOrder()
        loadBootstrap()
      }
    } catch (e) {}
  }, 5000)
}

async function fetchOrder() {
  const orderNo = route.params.orderNo
  if (!orderNo) return
  errorMsg.value = ''
  try {
    const res = await shopApi.orderDetail(orderNo)
    detail.value = res
    setupTimers()
  } catch (e) {
    clearTimers()
    if (e.unauthorized) {
      router.replace({ path: '/auth/login', query: { redirect: route.fullPath } })
      return
    }
    errorMsg.value = e.message || '未找到该订单或无权查看'
  }
}

watch(() => route.params.orderNo, () => fetchOrder(), { immediate: true })
onBeforeUnmount(() => clearTimers())

async function handleSubmitProof() {
  if (!proofInput.value) return
  errorMsg.value = ''
  try {
    const res = await shopApi.submitProof(route.params.orderNo, proofInput.value)
    proofInput.value = ''
    showToast(res.message || '付款凭证已提交')
    await fetchOrder()
  } catch (e) {
    errorMsg.value = e.message || '提交凭证失败'
  }
}

async function handleCancelOrder() {
  if (!window.confirm('确认取消当前订单并释放锁定库存吗？')) return
  errorMsg.value = ''
  try {
    const res = await shopApi.cancelOrder(route.params.orderNo)
    showToast(res.message || '订单已取消')
    await fetchOrder()
  } catch (e) {
    errorMsg.value = e.message || '取消订单失败'
  }
}

async function handleSimulateTest() {
  errorMsg.value = ''
  try {
    const res = await shopApi.simulateTestOrder(route.params.orderNo)
    if (res.user) {
      shopState.currentUser = res.user
    }
    showToast(res.message || '模拟支付成功')
    await fetchOrder()
  } catch (e) {
    errorMsg.value = e.message || '模拟支付失败'
  }
}

function downloadKeys() {
  if (!order.value?.deliveryContent) return
  const blob = new Blob([`${order.value.deliveryContent.trim()}\n`], { type: 'text/plain;charset=utf-8' })
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = `order-${order.value.orderNo}.txt`
  document.body.appendChild(a)
  a.click()
  document.body.removeChild(a)
  URL.revokeObjectURL(url)
  showToast('卡密凭证已开始下载')
}
</script>
