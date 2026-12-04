<template>
  <div>
    <div class="gt-me-head">
      <div class="gt-me-head-left">
        <div class="gt-me-head-icon">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="1" y="4" width="22" height="16" rx="2" ry="2"></rect><line x1="1" y1="10" x2="23" y2="10"></line></svg>
        </div>
        <div>
          <h2 class="gt-serif" style="margin: 0; font-size: 24px;">我的钱包</h2>
          <div style="font-size: 13px; color: var(--ink-3);">管理站内余额、在线充值与资金变动明细</div>
        </div>
      </div>
      <RouterLink to="/me/gift-cards" class="gt-btn-outline gt-btn-sm">🎁 礼品卡兑换</RouterLink>
    </div>

    <div v-if="errorMsg" class="gt-alert gt-alert-error">{{ errorMsg }}</div>

    <!-- 3 个钱包统计卡 -->
    <div class="gt-stat-grid gt-stat-grid--3">
      <div class="gt-stat-card">
        <div>
          <div class="gt-stat-label">当前余额</div>
          <div class="gt-stat-val" style="color: var(--gold-strong);">
            {{ shopState.currencySymbol }}{{ wallet.balance }} {{ shopState.storeCurrency }}
          </div>
        </div>
        <div class="gt-stat-icon">💰</div>
      </div>
      <div class="gt-stat-card">
        <div>
          <div class="gt-stat-label">明细总数</div>
          <div class="gt-stat-val">{{ wallet.balanceLogs.length }}</div>
        </div>
        <div class="gt-stat-icon">📊</div>
      </div>
      <div class="gt-stat-card">
        <div>
          <div class="gt-stat-label">历史充值单数</div>
          <div class="gt-stat-val">{{ wallet.rechargeOrderCount }}</div>
        </div>
        <div class="gt-stat-icon">⚡</div>
      </div>
    </div>

    <!-- 余额充值表单卡 -->
    <div class="gt-panel">
      <span class="gt-eyebrow">BALANCE TOP-UP</span>
      <h3 class="gt-panel-title" style="margin-bottom: 6px;">余额充值</h3>
      <p style="font-size: 13px; color: var(--ink-3); margin: 0 0 16px;">
        充值到账后可在结算商品时勾选「优先余额支付」即时扣款秒出卡密（单笔限额 {{ wallet.minRechargeAmount }} ~ {{ wallet.maxRechargeAmount }} {{ shopState.storeCurrency }}）。
      </p>

      <!-- 快捷金额胶囊 -->
      <div class="gt-cat-pills" style="padding-bottom: 12px;">
        <button
          v-for="preset in presetAmounts"
          :key="preset"
          type="button"
          class="gt-cat-pill"
          :class="{ 'is-active': Number(rechargeAmount) === preset }"
          @click="rechargeAmount = String(preset)"
        >
          {{ shopState.currencySymbol }}{{ preset }}
        </button>
      </div>

      <form @submit.prevent="handleRecharge">
        <div class="gt-form-grid-2">
          <div>
            <label class="gt-field-title" style="display: block;">充值金额（{{ shopState.storeCurrency }}） *</label>
            <input
              v-model.trim="rechargeAmount"
              type="number"
              step="0.01"
              min="0.01"
              class="gt-input"
              required
              placeholder="请输入充值金额"
            />
          </div>
          <div>
            <label class="gt-field-title" style="display: block;">支付渠道 *</label>
            <select v-model="selectedPayOption" class="gt-input" required>
              <option v-if="wallet.payOptions.length === 0" value="" disabled>暂未开启外部充值渠道</option>
              <option v-for="opt in wallet.payOptions" :key="opt.code" :value="opt.code">
                {{ opt.title }}
              </option>
            </select>
          </div>
        </div>

        <div class="gt-form-group">
          <label class="gt-field-title" style="display: block;">备注（可选）</label>
          <input v-model.trim="remark" type="text" class="gt-input" maxlength="120" placeholder="可选充值备注说明" />
        </div>

        <button
          type="submit"
          class="gt-btn-gold gt-sheen"
          :disabled="submitting || wallet.payOptions.length === 0"
        >
          {{ submitting ? '正在创建充值单...' : '确认充值' }}
        </button>
      </form>
    </div>

    <!-- 钱包资金明细列表 -->
    <div class="gt-panel" style="margin-bottom: 0;">
      <div style="display: flex; align-items: center; justify-content: space-between; margin-bottom: 14px;">
        <h3 class="gt-panel-title" style="margin: 0;">钱包明细</h3>
        <button type="button" class="gt-btn-outline gt-btn-sm" @click="loadWallet">刷新</button>
      </div>

      <div v-if="wallet.balanceLogs.length > 0" style="display: flex; flex-direction: column; gap: 10px;">
        <div
          v-for="item in wallet.balanceLogs"
          :key="item.id"
          class="gt-lookup-row"
          style="padding: 14px 18px;"
        >
          <div>
            <div style="display: flex; align-items: center; gap: 8px; margin-bottom: 4px;">
              <span class="gt-pill-badge">{{ item.typeLabel }}</span>
              <span style="font-size: 13.5px; font-weight: 600;">{{ item.remark || item.referenceNo || '-' }}</span>
            </div>
            <div style="font-size: 12px; color: var(--ink-3); font-family: var(--font-mono);">
              {{ item.createdAt }}{{ item.referenceNo ? ` · 单号 ${item.referenceNo}` : '' }}
            </div>
          </div>

          <div style="text-align: right; font-variant-numeric: tabular-nums; flex-shrink: 0;">
            <div
              style="font-size: 16px; font-weight: 800;"
              :style="{ color: item.positive ? 'var(--success)' : 'var(--ink)' }"
            >
              {{ item.positive ? '+' : '' }}{{ item.changeAmount }} {{ shopState.storeCurrency }}
            </div>
            <div style="font-size: 12px; color: var(--ink-3);">
              变动后余额：{{ item.balanceAfter }}
            </div>
          </div>
        </div>
      </div>

      <div v-else class="gt-empty-dashed" style="margin-bottom: 0; padding: 38px 20px;">
        <div style="font-size: 14.5px; font-weight: 600;">暂无钱包明细</div>
      </div>
    </div>
  </div>
</template>

<script setup>
// 个人中心「我的钱包」子视图
import { ref, reactive, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { shopApi } from '../../api/shop'
import { shopState, showToast } from '../../stores/shopState'

const router = useRouter()

const presetAmounts = [10, 20, 50, 100, 200]
const rechargeAmount = ref('50')
const selectedPayOption = ref('')
const remark = ref('')
const submitting = ref(false)
const errorMsg = ref('')

const wallet = reactive({
  balance: '0.00',
  minRechargeAmount: '0.00',
  maxRechargeAmount: '500.00',
  payOptions: [],
  rechargeOrderCount: 0,
  balanceLogs: []
})

async function loadWallet() {
  errorMsg.value = ''
  try {
    const res = await shopApi.meWallet()
    wallet.balance = res.balance || '0.00'
    wallet.minRechargeAmount = res.minRechargeAmount || '0.00'
    wallet.maxRechargeAmount = res.maxRechargeAmount || '500.00'
    wallet.payOptions = res.payOptions || []
    wallet.rechargeOrderCount = res.rechargeOrderCount || 0
    wallet.balanceLogs = res.balanceLogs || []
    if (!selectedPayOption.value && res.defaultPayOption) {
      selectedPayOption.value = res.defaultPayOption
    }
    if (shopState.currentUser) {
      shopState.currentUser.balance = wallet.balance
    }
  } catch (e) {
    errorMsg.value = e.message || '加载钱包数据失败'
  }
}

async function handleRecharge() {
  if (submitting.value) return
  submitting.value = true
  errorMsg.value = ''
  try {
    const res = await shopApi.createRechargeOrder({
      amount: Number(rechargeAmount.value),
      payOption: selectedPayOption.value,
      remark: remark.value
    })
    showToast(res.message || '充值订单已生成')
    router.push(`/orders/${res.orderNo}`)
  } catch (e) {
    errorMsg.value = e.message || '创建充值订单失败'
  } finally {
    submitting.value = false
  }
}

onMounted(() => {
  loadWallet()
})
</script>
