<template>
  <div>
    <div class="gt-me-head">
      <div class="gt-me-head-left">
        <div class="gt-me-head-icon">🎁</div>
        <div>
          <h2 class="gt-serif" style="margin: 0; font-size: 24px;">礼品卡兑换</h2>
          <div style="font-size: 13px; color: var(--ink-3);">输入礼品卡卡密，卡面金额将即时充入您的钱包余额</div>
        </div>
      </div>
      <span class="gt-pill-badge">当前余额 {{ shopState.currencySymbol }}{{ balance }}</span>
    </div>

    <div v-if="errorMsg" class="gt-alert gt-alert-error">{{ errorMsg }}</div>

    <div class="gt-order-card" style="margin-top: 0;">
      <span class="gt-eyebrow">GIFT CARD REDEMPTION</span>
      <h3 class="gt-serif" style="margin: 0 0 14px; font-size: 20px;">核销充值礼品卡</h3>

      <form @submit.prevent="handleRedeem">
        <div class="gt-form-group">
          <label class="gt-field-title" style="display: block;">礼品卡卡密 *</label>
          <input
            v-model.trim="cardCode"
            type="text"
            class="gt-input"
            style="font-family: var(--font-mono); letter-spacing: 0.04em;"
            required
            placeholder="请输入礼品卡卡密（例如 GIFT-XXXX-XXXX-XXXX）"
          />
        </div>

        <HumanVerifyBox ref="captchaRef" v-model="captchaPayload" />

        <div style="display: flex; gap: 10px;">
          <button type="submit" class="gt-btn-gold gt-sheen" :disabled="submitting">
            {{ submitting ? '正在核销...' : '⚡ 立即兑换' }}
          </button>
          <button type="button" class="gt-btn-outline" @click="cardCode = ''; errorMsg = ''; captchaRef?.reset()">重置</button>
        </div>
      </form>
    </div>

    <div class="gt-panel" style="margin-bottom: 0;">
      <h3 class="gt-panel-title">已兑换记录</h3>
      <div v-if="redeemedCards.length > 0" style="display: flex; flex-direction: column; gap: 10px;">
        <div v-for="item in redeemedCards" :key="item.id" class="gt-lookup-row" style="padding: 14px 18px;">
          <div>
            <div style="font-family: var(--font-mono); font-weight: 700;">{{ item.cardCode }}</div>
            <div style="font-size: 12px; color: var(--ink-3);">兑换时间：{{ item.redeemedAt }}</div>
          </div>
          <strong style="font-size: 16px; color: var(--success); font-variant-numeric: tabular-nums;">
            +{{ item.amount }} {{ shopState.storeCurrency }}
          </strong>
        </div>
      </div>
      <div v-else class="gt-empty-dashed" style="margin-bottom: 0; padding: 36px 20px;">
        <div style="font-size: 14px;">暂无礼品卡兑换记录</div>
      </div>
    </div>
  </div>
</template>

<script setup>
// 个人中心「礼品卡兑换」子视图
import { ref, onMounted } from 'vue'
import { shopApi } from '../../api/shop'
import { shopState, showToast } from '../../stores/shopState'
import HumanVerifyBox from '../../components/HumanVerifyBox.vue'

const cardCode = ref('')
const balance = ref('0.00')
const redeemedCards = ref([])
const submitting = ref(false)
const errorMsg = ref('')
const captchaRef = ref(null)
const captchaPayload = ref({ captchaToken: '', honeypot: '' })

async function loadData() {
  try {
    const res = await shopApi.meGiftCards()
    balance.value = res.balance || '0.00'
    redeemedCards.value = res.redeemedCards || []
  } catch (e) {
    errorMsg.value = e.message || '加载礼品卡记录失败'
  }
}

async function handleRedeem() {
  if (!cardCode.value || submitting.value) return
  submitting.value = true
  errorMsg.value = ''
  try {
    const humanCheck = captchaRef.value ? await captchaRef.value.ensurePayload() : captchaPayload.value
    const res = await shopApi.redeemGiftCard(cardCode.value, humanCheck)
    if (res.user) {
      shopState.currentUser = res.user
      balance.value = res.user.balance
    }
    cardCode.value = ''
    showToast(res.message || '礼品卡兑换成功')
    captchaRef.value?.reset()
    await loadData()
  } catch (e) {
    errorMsg.value = e.message || '兑换失败'
    captchaRef.value?.reset()
  } finally {
    submitting.value = false
  }
}

onMounted(() => {
  loadData()
})
</script>
