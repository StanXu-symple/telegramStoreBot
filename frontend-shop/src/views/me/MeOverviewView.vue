<template>
  <div>
    <div class="gt-me-head">
      <div class="gt-me-head-left">
        <div class="gt-me-head-icon">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M3 9l9-7 9 7v11a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z"></path></svg>
        </div>
        <div>
          <h2 class="gt-serif" style="margin: 0; font-size: 24px;">会员概览</h2>
          <div style="font-size: 13px; color: var(--ink-3);">集中查看账户等级、钱包余额与最近订单动态</div>
        </div>
      </div>
      <RouterLink to="/products" class="gt-btn-gold gt-btn-sm gt-sheen">去商店选购 &rarr;</RouterLink>
    </div>

    <div v-if="errorMsg" class="gt-alert gt-alert-error">{{ errorMsg }}</div>

    <!-- 4 个核心统计指标卡 -->
    <div v-if="overview" class="gt-stat-grid">
      <div class="gt-stat-card">
        <div>
          <div class="gt-stat-label">我的订单</div>
          <div class="gt-stat-val">{{ overview.totalOrders }}</div>
        </div>
        <div class="gt-stat-icon">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M6 2L3 6v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2V6l-3-4z"></path><line x1="3" y1="6" x2="21" y2="6"></line></svg>
        </div>
      </div>

      <div class="gt-stat-card">
        <div>
          <div class="gt-stat-label">当前等级</div>
          <div class="gt-stat-val" style="font-size: 18px;">{{ overview.levelLabel }}</div>
        </div>
        <div class="gt-stat-icon">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polygon points="12 2 15.09 8.26 22 9.27 17 14.14 18.18 21.02 12 17.77 5.82 21.02 7 14.14 2 9.27 8.91 8.26 12 2"></polygon></svg>
        </div>
      </div>

      <div class="gt-stat-card">
        <div>
          <div class="gt-stat-label">钱包余额</div>
          <div class="gt-stat-val" style="color: var(--gold-strong);">
            {{ shopState.currencySymbol }}{{ overview.user?.balance || '0.00' }}
          </div>
        </div>
        <div class="gt-stat-icon">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="1" y="4" width="22" height="16" rx="2" ry="2"></rect><line x1="1" y1="10" x2="23" y2="10"></line></svg>
        </div>
      </div>

      <div class="gt-stat-card">
        <div>
          <div class="gt-stat-label">累计消费</div>
          <div class="gt-stat-val">{{ shopState.currencySymbol }}{{ overview.cumulativeSpend }}</div>
        </div>
        <div class="gt-stat-icon">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="23 6 13.5 15.5 8.5 10.5 1 18"></polyline><polyline points="17 6 23 6 23 12"></polyline></svg>
        </div>
      </div>
    </div>

    <!-- 最近订单列表 -->
    <div class="gt-panel">
      <div style="display: flex; align-items: center; justify-content: space-between; margin-bottom: 16px;">
        <h3 class="gt-panel-title" style="margin: 0;">最近订单</h3>
        <RouterLink to="/me/orders" style="font-size: 13px; font-weight: 700; color: var(--gold-strong);">查看全部订单 &rarr;</RouterLink>
      </div>

      <div v-if="overview && overview.recentOrders.length > 0" style="display: flex; flex-direction: column; gap: 12px;">
        <div
          v-for="ord in overview.recentOrders"
          :key="ord.orderNo"
          class="gt-lookup-row"
        >
          <div>
            <div style="display: flex; flex-wrap: wrap; align-items: center; gap: 8px; margin-bottom: 4px;">
              <strong style="font-size: 15px;">{{ ord.productName }} × {{ ord.quantity }}</strong>
              <span class="gt-pill-badge">{{ ord.statusLabel }}</span>
            </div>
            <div style="font-size: 12.5px; color: var(--ink-3); font-family: var(--font-mono);">
              {{ ord.orderNo }} · {{ ord.createdAt }}
            </div>
          </div>

          <div style="display: flex; align-items: center; gap: 12px; flex-shrink: 0;">
            <strong style="font-size: 16px; color: var(--gold-strong); font-variant-numeric: tabular-nums;">
              {{ ord.payAmount }} {{ ord.payCurrency }}
            </strong>
            <RouterLink :to="`/orders/${ord.orderNo}`" class="gt-btn-outline gt-btn-sm">
              {{ ord.deliveryContent ? '提取卡密' : '查看详情' }}
            </RouterLink>
          </div>
        </div>
      </div>

      <div v-else class="gt-empty-dashed" style="margin-bottom: 0; padding: 42px 20px;">
        <div style="font-size: 15px; font-weight: 600; margin-bottom: 8px;">暂无历史订单</div>
        <div style="font-size: 13px; margin-bottom: 16px;">挑选一张流金数字会员卡，付款后即刻在此提取卡密</div>
        <RouterLink to="/products" class="gt-btn-gold gt-btn-sm gt-sheen">浏览全部商品</RouterLink>
      </div>
    </div>
  </div>
</template>

<script setup>
// 个人中心「概览」子视图
import { ref, onMounted } from 'vue'
import { shopApi } from '../../api/shop'
import { shopState } from '../../stores/shopState'

const overview = ref(null)
const errorMsg = ref('')

onMounted(async () => {
  try {
    const data = await shopApi.meOverview()
    overview.value = data
    if (data.user) {
      shopState.currentUser = data.user
    }
  } catch (e) {
    errorMsg.value = e.message || '加载会员概览失败'
  }
})
</script>
