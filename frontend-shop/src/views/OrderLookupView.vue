<template>
  <div class="gt-container">
    <div class="gt-page-head">
      <span class="gt-pill-badge" style="margin-bottom: 12px;">📋 游客订单查询</span>
      <h1 class="gt-serif gt-page-title">游客订单查询</h1>
      <p class="gt-page-sub">输入下单邮箱与订单查询密码查看历史订单与提取卡密</p>
    </div>

    <hr class="gt-gold-rule" />

    <div v-if="errorMsg" class="gt-alert gt-alert-error" style="margin-top: 18px;">{{ errorMsg }}</div>

    <!-- 流金描边查单面板 -->
    <section class="gt-order-card">
      <form @submit.prevent="handleLookup">
        <div class="gt-lookup-grid">
          <input v-model.trim="email" type="email" class="gt-input" required placeholder="邮箱" />
          <input v-model="queryPassword" type="password" class="gt-input" required placeholder="订单密码" />
          <input v-model.trim="orderNo" type="text" class="gt-input" placeholder="订单号（可选）" />
          <button type="submit" class="gt-btn-gold gt-sheen" style="height: 44px; width: 100%;" :disabled="searching">
            🔍 {{ searching ? '正在查询...' : '查询订单' }}
          </button>
        </div>
        <div style="font-size: 12.5px; color: var(--ink-3); margin-top: 12px;">
          请输入下单时填写的邮箱与订单查询密码；若不同订单设置了不同密码，可配合订单号精确检索。
        </div>
      </form>
    </section>

    <!-- 命中结果 -->
    <div v-if="orders.length > 0" class="gt-lookup-result-list">
      <RouterLink
        v-for="item in orders"
        :key="item.orderNo"
        :to="`/orders/${item.orderNo}`"
        class="gt-lookup-row"
      >
        <div>
          <div style="display: flex; flex-wrap: wrap; align-items: center; gap: 8px; margin-bottom: 6px;">
            <code style="font-size: 13.5px; font-weight: 700;">{{ item.orderNo }}</code>
            <span class="gt-pill-badge">{{ item.statusLabel }}</span>
          </div>
          <div style="font-size: 15.5px; font-weight: 700;">{{ item.productName }} × {{ item.quantity }}</div>
          <div style="font-size: 12.5px; color: var(--ink-3); margin-top: 3px;">
            下单时间：{{ item.createdAt }} · {{ item.paymentMethodLabel }}
          </div>
        </div>

        <div style="display: flex; align-items: center; gap: 16px; flex-shrink: 0;">
          <div style="font-size: 17px; font-weight: 800; color: var(--gold-strong);">
            {{ item.payAmount }} {{ item.payCurrency }}
          </div>
          <span class="gt-btn-gold gt-btn-sm gt-sheen">查看详情 / 提卡 &gt;</span>
        </div>
      </RouterLink>
    </div>

    <!-- 空状态 -->
    <div v-else class="gt-empty-dashed">
      <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round">
        <rect x="8" y="2" width="8" height="4" rx="1" ry="1"></rect>
        <path d="M16 4h2a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2h2"></path>
        <line x1="9" y1="12" x2="15" y2="12"></line>
        <line x1="9" y1="16" x2="13" y2="16"></line>
      </svg>
      <div style="font-size: 15px; font-weight: 600;">
        {{ searched ? '未查到匹配的订单记录，请确认邮箱与密码是否正确' : '暂无订单记录' }}
      </div>
    </div>
  </div>
</template>

<script setup>
// 游客订单查询视图组件
import { ref } from 'vue'
import { shopApi } from '../api/shop'

const email = ref('')
const queryPassword = ref('')
const orderNo = ref('')
const orders = ref([])
const searched = ref(false)
const searching = ref(false)
const errorMsg = ref('')

async function handleLookup() {
  if (searching.value) return
  searching.value = true
  errorMsg.value = ''
  searched.value = true
  try {
    const res = await shopApi.lookupOrders({
      email: email.value,
      queryPassword: queryPassword.value,
      orderNo: orderNo.value
    })
    orders.value = res.orders || []
  } catch (e) {
    orders.value = []
    errorMsg.value = e.message || '查询失败'
  } finally {
    searching.value = false
  }
}
</script>
