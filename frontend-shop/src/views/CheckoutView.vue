<template>
  <div class="gt-container">
    <div class="gt-page-head">
      <div class="gt-breadcrumb">
        <RouterLink to="/">首页</RouterLink>
        <span>&gt;</span>
        <span>订单结算</span>
      </div>
      <h1 class="gt-serif gt-page-title">订单结算</h1>
      <p class="gt-page-sub">确认购买信息并选择支付方式完成结算</p>

      <div class="gt-steps-bar">
        <span class="gt-step-pill is-active">
          <span class="gt-step-circle">1</span>
          <span>订单结算</span>
        </span>
        <span class="gt-step-line"></span>
        <span class="gt-step-pill">
          <span class="gt-step-circle">2</span>
          <span>发起支付</span>
        </span>
      </div>
    </div>

    <div v-if="errorMsg" class="gt-alert gt-alert-error">{{ errorMsg }}</div>

    <form v-if="productCard" class="gt-checkout-grid" @submit.prevent="submitOrder">
      <!-- 左栏：商品核对与会员订单备注 -->
      <div>
        <div class="gt-panel">
          <h2 class="gt-panel-title">订单商品</h2>
          <div class="gt-order-item-box">
            <div class="gt-order-item-left">
              <div class="gt-mini-card" :class="productCard.finishClass">{{ productCard.cardHeadline }}</div>
              <div>
                <RouterLink :to="`/products/${productCard.id}`" style="font-size: 15.5px; font-weight: 700;">
                  {{ productCard.name }}
                </RouterLink>
                <div style="font-size: 12.5px; color: var(--ink-3); margin-top: 4px;">
                  数量：{{ quantity }} · 交付：{{ productCard.deliveryTypeLabel }}
                </div>
                <div style="font-size: 12px; color: var(--ink-3);">
                  该规格当前剩余 {{ productCard.availableStock }} 件
                </div>
              </div>
            </div>

            <div style="text-align: right; flex-shrink: 0;">
              <div style="font-size: 20px; font-weight: 800; font-variant-numeric: tabular-nums;">
                {{ subtotal }} <span style="font-size: 12.5px;">{{ shopState.storeCurrency }}</span>
              </div>
            </div>
          </div>
        </div>

        <div class="gt-panel">
          <h2 class="gt-panel-title">会员归属与交付备注</h2>
          <div style="display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 10px; padding: 12px 14px; border-radius: 12px; background: var(--surface-2); border: 1px solid var(--border); margin-bottom: 16px;">
            <div>
              <div style="font-size: 12px; color: var(--ink-3);">当前归属会员账号</div>
              <div style="font-size: 14.5px; font-weight: 700;">{{ memberEmail }}</div>
            </div>
            <span class="gt-pill-badge">👑 已登录会员</span>
          </div>

          <div>
            <label class="gt-field-title" style="display: block;">买家备注 / 充值目标账号说明（可选）</label>
            <input
              v-model.trim="buyerNote"
              type="text"
              class="gt-input"
              maxlength="300"
              placeholder="如购买人工代充或邀请类商品，可在此填写目标账号或备注说明"
            />
          </div>
        </div>
      </div>

      <!-- 右栏：钱包余额优先抵扣与外部支付通道 -->
      <aside class="gt-checkout-aside">
        <div class="gt-panel">
          <h2 class="gt-panel-title">提交订单</h2>

          <!-- 钱包余额状态条（对齐 shop.malong.site 会员结算页） -->
          <div v-if="balancePayEnabled" class="gt-wallet-balance-bar">
            <div>
              <div style="font-size: 13px; font-weight: 700; color: var(--ink);">
                💰 钱包余额：{{ shopState.currencySymbol }}{{ walletBalance }} {{ shopState.storeCurrency }}
              </div>
              <div style="font-size: 12px; color: var(--ink-3);">
                {{ canPayWithBalance ? '余额充足，勾选即可即时扣款秒发卡密' : '余额不足全额抵扣，可前往「我的钱包」充值或选下方渠道' }}
              </div>
            </div>
            <label v-if="canPayWithBalance" style="display: inline-flex; align-items: center; gap: 6px; font-size: 12.5px; font-weight: 700; color: var(--gold-strong); cursor: pointer; flex-shrink: 0;">
              <input
                type="checkbox"
                :checked="selectedPayOption === 'BALANCE'"
                style="width: 16px; height: 16px; accent-color: var(--gold);"
                @change="togglePreferBalance($event.target.checked)"
              />
              <span>优先余额支付</span>
            </label>
            <RouterLink v-else to="/me/wallet" class="gt-btn-outline gt-btn-sm" style="flex-shrink: 0;">去充值</RouterLink>
          </div>

          <div class="gt-summary-row">
            <span>商品单价</span>
            <span>{{ shopState.currencySymbol }}{{ productCard.price }} {{ shopState.storeCurrency }}</span>
          </div>
          <div class="gt-summary-row">
            <span>购买数量</span>
            <span>{{ quantity }} 件</span>
          </div>
          <div class="gt-summary-total">
            <span>应付金额</span>
            <span style="font-size: 22px; color: var(--gold-strong); font-variant-numeric: tabular-nums;">
              {{ shopState.currencySymbol }}{{ subtotal }} {{ shopState.storeCurrency }}
            </span>
          </div>

          <div class="gt-field-title" style="margin-top: 18px;">支付方式</div>

          <div v-if="payOptions.length > 0" class="gt-pay-list">
            <label
              v-for="opt in payOptions"
              :key="opt.code"
              class="gt-pay-option"
              :class="{ 'is-selected': selectedPayOption === opt.code }"
            >
              <div>
                <div class="gt-pay-title">{{ opt.title }}</div>
                <div class="gt-pay-sub">{{ opt.subtitle }}</div>
                <div class="gt-pay-sub" style="margin-top: 2px; font-weight: 600; color: var(--gold-strong);">{{ opt.badge }}</div>
              </div>
              <input v-model="selectedPayOption" type="radio" name="payOption" :value="opt.code" required />
            </label>
          </div>

          <div v-else class="gt-alert gt-alert-error">
            当前商城暂未开启可用支付渠道，请联系客服或先通过礼品卡充入余额。
          </div>

          <button
            type="submit"
            class="gt-btn-gold gt-sheen"
            style="width: 100%; height: 48px; font-size: 15px;"
            :disabled="submitting || payOptions.length === 0"
          >
            {{ submitting ? '正在处理订单...' : (selectedPayOption === 'BALANCE' ? '⚡ 确认使用余额立即支付' : '提交订单并支付') }}
          </button>
        </div>
      </aside>
    </form>
  </div>
</template>

<script setup>
// 会员订单结算视图组件（支持钱包余额即时抵扣与多通道支付）
import { ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { shopApi } from '../api/shop'
import { shopState, showToast } from '../stores/shopState'

const route = useRoute()
const router = useRouter()

const productCard = ref(null)
const quantity = ref(1)
const subtotal = ref('0.00')
const walletBalance = ref('0.00')
const balancePayEnabled = ref(false)
const canPayWithBalance = ref(false)
const memberEmail = ref('')
const payOptions = ref([])
const selectedPayOption = ref('')
const buyerNote = ref('')
const errorMsg = ref('')
const submitting = ref(false)

onMounted(async () => {
  errorMsg.value = ''
  try {
    const data = await shopApi.checkoutPreview({
      productId: route.query.productId,
      quantity: route.query.quantity
    })
    productCard.value = data.productCard
    quantity.value = data.quantity
    subtotal.value = data.subtotal
    walletBalance.value = data.walletBalance || '0.00'
    balancePayEnabled.value = !!data.balancePayEnabled
    canPayWithBalance.value = !!data.canPayWithBalance
    memberEmail.value = data.memberEmail || shopState.currentUser?.email || ''
    payOptions.value = data.payOptions || []
    selectedPayOption.value = data.defaultPayOption || ''
  } catch (e) {
    if (e.unauthorized) {
      router.replace({ path: '/auth/login', query: { redirect: route.fullPath } })
      return
    }
    errorMsg.value = e.message || '加载结算信息失败'
  }
})

function togglePreferBalance(checked) {
  if (checked && canPayWithBalance.value) {
    selectedPayOption.value = 'BALANCE'
  } else {
    const nonBal = payOptions.value.find((o) => o.code !== 'BALANCE')
    selectedPayOption.value = nonBal ? nonBal.code : ''
  }
}

async function submitOrder() {
  if (!productCard.value || submitting.value) return
  submitting.value = true
  errorMsg.value = ''
  try {
    const res = await shopApi.submitCheckout({
      productId: productCard.value.id,
      quantity: quantity.value,
      buyerNote: buyerNote.value,
      payOption: selectedPayOption.value
    })
    if (res.user) {
      shopState.currentUser = res.user
    }
    showToast(res.completed ? '🎉 余额支付成功，卡密已自动发放！' : (res.message || '订单创建成功'))
    router.push(`/orders/${res.orderNo}`)
  } catch (e) {
    if (e.unauthorized) {
      router.replace({ path: '/auth/login', query: { redirect: route.fullPath } })
      return
    }
    errorMsg.value = e.message || '提交订单失败'
  } finally {
    submitting.value = false
  }
}
</script>
