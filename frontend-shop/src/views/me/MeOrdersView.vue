<template>
  <div>
    <div class="gt-me-head">
      <div class="gt-me-head-left">
        <div class="gt-me-head-icon">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M6 2L3 6v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2V6l-3-4z"></path><line x1="3" y1="6" x2="21" y2="6"></line><path d="M16 10a4 4 0 0 1-8 0"></path></svg>
        </div>
        <div>
          <h2 class="gt-serif" style="margin: 0; font-size: 24px;">我的订单</h2>
          <div style="font-size: 13px; color: var(--ink-3);">查看商品购买订单、余额充值记录与卡密交付进度</div>
        </div>
      </div>
      <RouterLink to="/products" class="gt-btn-outline gt-btn-sm">继续购物</RouterLink>
    </div>

    <!-- 普通订单 | 余额充值订单 分段切换（对齐 shop.malong.site/me/orders） -->
    <div class="gt-seg-tabs">
      <button
        type="button"
        class="gt-seg-tab"
        :class="{ 'is-active': activeOrderType === 'PRODUCT' }"
        @click="switchOrderType('PRODUCT')"
      >
        普通订单
      </button>
      <button
        type="button"
        class="gt-seg-tab"
        :class="{ 'is-active': activeOrderType === 'RECHARGE' }"
        @click="switchOrderType('RECHARGE')"
      >
        余额充值订单
      </button>
    </div>

    <div v-if="errorMsg" class="gt-alert gt-alert-error">{{ errorMsg }}</div>

    <!-- 4 个订单统计卡 -->
    <div class="gt-stat-grid">
      <div class="gt-stat-card">
        <div>
          <div class="gt-stat-label">匹配订单总数</div>
          <div class="gt-stat-val">{{ stats.totalMatched }}</div>
        </div>
        <div class="gt-stat-icon">📦</div>
      </div>
      <div class="gt-stat-card">
        <div>
          <div class="gt-stat-label">当前展示数</div>
          <div class="gt-stat-val">{{ orders.length }}</div>
        </div>
        <div class="gt-stat-icon">📄</div>
      </div>
      <div class="gt-stat-card">
        <div>
          <div class="gt-stat-label">待支付 / 审核中</div>
          <div class="gt-stat-val">{{ stats.pendingCount }}</div>
        </div>
        <div class="gt-stat-icon">⏰</div>
      </div>
      <div class="gt-stat-card">
        <div>
          <div class="gt-stat-label">已完成 / 已交付</div>
          <div class="gt-stat-val" style="color: var(--success);">{{ stats.completedCount }}</div>
        </div>
        <div class="gt-stat-icon">✓</div>
      </div>
    </div>

    <!-- 筛选栏 -->
    <form class="gt-panel" @submit.prevent="loadOrders">
      <div class="gt-filter-bar">
        <div>
          <label class="gt-field-title" style="display: block;">{{ activeOrderType === 'RECHARGE' ? '充值单号' : '订单号' }}</label>
          <input
            v-model.trim="filterOrderNo"
            type="text"
            class="gt-input"
            :placeholder="activeOrderType === 'RECHARGE' ? '输入 TOP 充值单号筛选' : '输入 ORD 订单号筛选'"
          />
        </div>
        <div>
          <label class="gt-field-title" style="display: block;">订单状态</label>
          <select v-model="filterStatus" class="gt-input">
            <option value="">全部状态</option>
            <option v-for="st in statusOptions" :key="st.code" :value="st.code">{{ st.label }}</option>
          </select>
        </div>
        <div style="display: flex; gap: 8px; flex-wrap: wrap;">
          <button type="submit" class="gt-btn-gold gt-btn-sm gt-sheen" style="height: 44px; padding: 0 18px;">筛选</button>
          <button type="button" class="gt-btn-outline gt-btn-sm" style="height: 44px;" @click="resetFilters">重置</button>
          <button type="button" class="gt-btn-outline gt-btn-sm" style="height: 44px;" @click="loadOrders">刷新</button>
        </div>
      </div>
    </form>

    <!-- 订单列表 -->
    <div v-if="orders.length > 0" class="gt-lookup-result-list" style="margin-bottom: 0;">
      <div v-for="ord in orders" :key="ord.orderNo" class="gt-lookup-row">
        <div>
          <div style="display: flex; flex-wrap: wrap; align-items: center; gap: 8px; margin-bottom: 6px;">
            <strong style="font-size: 15.5px;">{{ ord.productName }} × {{ ord.quantity }}</strong>
            <span class="gt-pill-badge">{{ ord.statusLabel }}</span>
            <span style="font-size: 12px; color: var(--ink-3);">{{ ord.paymentMethodLabel }}</span>
          </div>
          <div style="font-size: 12.5px; color: var(--ink-3); font-family: var(--font-mono);">
            单号：{{ ord.orderNo }} · 下单时间：{{ ord.createdAt }}
          </div>
        </div>

        <div style="display: flex; align-items: center; gap: 14px; flex-shrink: 0;">
          <strong style="font-size: 17px; color: var(--gold-strong); font-variant-numeric: tabular-nums;">
            {{ ord.payAmount }} {{ ord.payCurrency }}
          </strong>
          <RouterLink :to="`/orders/${ord.orderNo}`" class="gt-btn-gold gt-btn-sm gt-sheen">
            {{ ord.deliveryContent ? '提取卡密' : (ord.status === 'PENDING_PAYMENT' ? '去支付' : '查看详情') }}
          </RouterLink>
        </div>
      </div>
    </div>

    <div v-else class="gt-empty-dashed" style="margin-bottom: 0;">
      <div style="font-size: 15px; font-weight: 600; margin-bottom: 6px;">暂无符合条件的订单记录</div>
      <div style="font-size: 13px;">切换筛选条件或前往商品中心选购心仪会员卡</div>
    </div>
  </div>
</template>

<script setup>
// 个人中心「我的订单」子视图（普通订单与余额充值订单双标签切换）
import { ref, reactive, onMounted } from 'vue'
import { shopApi } from '../../api/shop'

const activeOrderType = ref('PRODUCT')
const filterOrderNo = ref('')
const filterStatus = ref('')
const statusOptions = ref([])
const orders = ref([])
const errorMsg = ref('')

const stats = reactive({
  totalMatched: 0,
  pendingCount: 0,
  processingCount: 0,
  completedCount: 0
})

async function loadOrders() {
  errorMsg.value = ''
  try {
    const res = await shopApi.meOrders({
      orderType: activeOrderType.value,
      orderNo: filterOrderNo.value,
      status: filterStatus.value
    })
    stats.totalMatched = res.totalMatched || 0
    stats.pendingCount = res.pendingCount || 0
    stats.processingCount = res.processingCount || 0
    stats.completedCount = res.completedCount || 0
    statusOptions.value = res.statuses || []
    orders.value = res.orders || []
  } catch (e) {
    errorMsg.value = e.message || '加载订单列表失败'
  }
}

function switchOrderType(type) {
  if (activeOrderType.value === type) return
  activeOrderType.value = type
  filterOrderNo.value = ''
  filterStatus.value = ''
  loadOrders()
}

function resetFilters() {
  filterOrderNo.value = ''
  filterStatus.value = ''
  loadOrders()
}

onMounted(() => {
  loadOrders()
})
</script>
