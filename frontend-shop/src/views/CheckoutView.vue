<template>
  <div class="gt-container">
    <div class="gt-page-head">
      <div class="gt-breadcrumb">
        <RouterLink to="/">首页</RouterLink>
        <span>&gt;</span>
        <span>订单结算</span>
      </div>
      <h1 class="gt-serif gt-page-title">订单结算</h1>
      <p class="gt-page-sub">确认订单信息并选择支付通道提交</p>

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
      <!-- 左栏：商品预览 + 游客免登凭证 -->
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
          <h2 class="gt-panel-title">购买方式</h2>
          <div style="margin-bottom: 16px;">
            <span class="gt-btn-gold gt-btn-sm" style="cursor: default;">游客免登购买</span>
          </div>

          <div class="gt-form-grid-2">
            <div>
              <label class="gt-field-title" style="display: block;">邮箱（用于查询订单） *</label>
              <input v-model.trim="email" type="email" class="gt-input" required maxlength="120" placeholder="例如：you@example.com" />
            </div>
            <div>
              <label class="gt-field-title" style="display: block;">订单查询密码（6~64位） *</label>
              <input v-model="queryPassword" type="password" class="gt-input" required minlength="6" maxlength="64" placeholder="设置提取卡密的专属密码" />
            </div>
          </div>

          <div>
            <label class="gt-field-title" style="display: block;">买家备注 / 充值账号说明（可选）</label>
            <input v-model.trim="buyerNote" type="text" class="gt-input" maxlength="300" placeholder="如购买人工代充/邀请类商品，可在此填写目标账号或备注" />
          </div>

          <div class="gt-callout-amber">
            <strong>填写说明：</strong>
            <ul>
              <li><strong>邮箱：</strong>请填写真实可用的邮箱地址，作为您名下历史订单的检索标识。</li>
              <li><strong>订单查询密码：</strong>密码经高强度 BCrypt 不可逆加密存储；后续在任意设备打开「游客查单」，凭邮箱 + 订单密码即可提取卡密。</li>
            </ul>
          </div>
        </div>
      </div>

      <!-- 右栏：应付汇总与流金奶油单选支付卡 -->
      <aside class="gt-checkout-aside">
        <div class="gt-panel">
          <h2 class="gt-panel-title">提交订单</h2>

          <div class="gt-reassure-bar" style="margin-bottom: 14px; font-size: 12px;">
            <span>🔒</span>
            <span>订单金额以服务端实时计算为准，提交后将为您原子预占库存。</span>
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
            <span style="font-size: 22px; color: var(--gold-strong);">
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
            当前商城暂未开启任何外部支付渠道，请联系管理员在后台开启支付方式。
          </div>

          <button
            type="submit"
            class="gt-btn-gold gt-sheen"
            style="width: 100%; height: 48px; font-size: 15px;"
            :disabled="submitting || payOptions.length === 0"
          >
            {{ submitting ? '正在锁定库存并创建订单...' : '提交订单并支付' }}
          </button>
        </div>
      </aside>
    </form>
  </div>
</template>

<script setup>
// 订单结算视图组件
import { ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { shopApi } from '../api/shop'
import { shopState, showToast, loadBootstrap } from '../stores/shopState'

const route = useRoute()
const router = useRouter()

const productCard = ref(null)
const quantity = ref(1)
const subtotal = ref('0.00')
const payOptions = ref([])
const selectedPayOption = ref('')
const email = ref('')
const queryPassword = ref('')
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
    payOptions.value = data.payOptions || []
    selectedPayOption.value = data.defaultPayOption || ''
    email.value = data.prefillEmail || ''
  } catch (e) {
    errorMsg.value = e.message || '加载结算信息失败'
  }
})

async function submitOrder() {
  if (!productCard.value || submitting.value) return
  submitting.value = true
  errorMsg.value = ''
  try {
    const res = await shopApi.submitCheckout({
      productId: productCard.value.id,
      quantity: quantity.value,
      email: email.value,
      queryPassword: queryPassword.value,
      buyerNote: buyerNote.value,
      payOption: selectedPayOption.value
    })
    loadBootstrap()
    showToast(res.message || '订单创建成功')
    router.push(`/orders/${res.orderNo}`)
  } catch (e) {
    errorMsg.value = e.message || '提交订单失败'
  } finally {
    submitting.value = false
  }
}
</script>
