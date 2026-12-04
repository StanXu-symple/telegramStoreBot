<template>
  <div class="gt-container">
    <div class="gt-page-head">
      <div class="gt-breadcrumb">
        <RouterLink to="/">首页</RouterLink>
        <span>&gt;</span>
        <span>购物车</span>
      </div>
      <h1 class="gt-serif gt-page-title">购物车</h1>
      <p class="gt-page-sub">核对已选会员卡规格与数量，支持单笔即时结算锁定库存</p>
    </div>

    <div v-if="!loading && items.length === 0" class="gt-empty-dashed">
      <div style="font-size: 16px; font-weight: 700; margin-bottom: 6px;">购物车空空如也</div>
      <div style="font-size: 13.5px; margin-bottom: 18px;">去商城挑选一张心仪的数字会员卡吧</div>
      <RouterLink to="/products" class="gt-btn-gold gt-sheen">挑选会员卡</RouterLink>
    </div>

    <div v-else-if="items.length > 0" class="gt-checkout-grid">
      <div>
        <div v-for="item in items" :key="item.productCard.id" class="gt-panel">
          <div class="gt-order-item-box" style="background: transparent; border: 0; padding: 0;">
            <div class="gt-order-item-left">
              <RouterLink
                :to="`/products/${item.productCard.id}`"
                class="gt-mini-card"
                :class="item.productCard.finishClass"
              >
                {{ item.productCard.cardHeadline }}
              </RouterLink>
              <div>
                <RouterLink :to="`/products/${item.productCard.id}`" style="font-size: 15.5px; font-weight: 700;">
                  {{ item.productCard.name }}
                </RouterLink>
                <div style="font-size: 12.5px; color: var(--ink-3); margin-top: 3px;">
                  {{ item.productCard.deliveryBadge }} · 单价 {{ shopState.currencySymbol }}{{ item.productCard.price }} · 库存 {{ item.productCard.availableStock }} 件
                </div>
              </div>
            </div>

            <div style="text-align: right; flex-shrink: 0;">
              <div style="font-size: 18px; font-weight: 800; font-variant-numeric: tabular-nums;">
                {{ shopState.currencySymbol }}{{ item.lineTotal }} {{ shopState.storeCurrency }}
              </div>
            </div>
          </div>

          <div style="display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 12px; margin-top: 16px; padding-top: 14px; border-top: 1px solid var(--border);">
            <div style="display: flex; align-items: center; gap: 10px;">
              <div class="gt-stepper" style="margin-bottom: 0; height: 36px;">
                <button type="button" class="gt-stepper-btn" @click="changeQty(item, item.quantity - 1)">−</button>
                <input :value="item.quantity" type="number" readonly class="gt-stepper-input" style="width: 44px; font-size: 13.5px;" />
                <button type="button" class="gt-stepper-btn" @click="changeQty(item, item.quantity + 1)">+</button>
              </div>
              <button type="button" class="gt-text-btn" @click="removeItem(item.productCard.id)">移除</button>
            </div>

            <RouterLink
              :to="{ path: '/checkout', query: { productId: item.productCard.id, quantity: item.quantity } }"
              class="gt-btn-gold gt-btn-sm gt-sheen"
            >
              去结算此卡 &gt;
            </RouterLink>
          </div>
        </div>
      </div>

      <aside class="gt-checkout-aside">
        <div class="gt-panel">
          <h2 class="gt-panel-title">购物车汇总</h2>
          <div class="gt-summary-row">
            <span>已选商品种类</span>
            <span>{{ items.length }} 款</span>
          </div>
          <div class="gt-summary-row">
            <span>商品总件数</span>
            <span>{{ shopState.cartCount }} 件</span>
          </div>
          <div class="gt-summary-total">
            <span>参考合计</span>
            <span style="font-size: 22px; color: var(--gold-strong);">
              {{ shopState.currencySymbol }}{{ cartTotal }} {{ shopState.storeCurrency }}
            </span>
          </div>

          <p style="font-size: 12px; color: var(--ink-3); margin: 14px 0;">
            为确保每张卡密库存与链上尾数精确金额一一对应，多款商品可逐笔快速结算（联系邮箱会自动为您记忆回填）。
          </p>

          <RouterLink to="/checkout" class="gt-btn-gold gt-sheen" style="width: 100%; margin-bottom: 10px;">
            ⚡ 立即结算首项商品
          </RouterLink>
          <button type="button" class="gt-btn-outline" style="width: 100%;" @click="clearAll">
            清空购物车
          </button>
        </div>
      </aside>
    </div>
  </div>
</template>

<script setup>
// 购物车视图组件
import { ref, onMounted } from 'vue'
import { shopApi } from '../api/shop'
import { shopState, showToast } from '../stores/shopState'

const loading = ref(true)
const items = ref([])
const cartTotal = ref('0.00')

function applyCart(data) {
  items.value = data.items || []
  cartTotal.value = data.cartTotal || '0.00'
  shopState.cartCount = data.cartCount || 0
}

async function fetchCart() {
  loading.value = true
  try {
    applyCart(await shopApi.getCart())
  } finally {
    loading.value = false
  }
}

async function changeQty(item, nextQty) {
  try {
    const res = await shopApi.updateCart(item.productCard.id, nextQty)
    applyCart(res)
  } catch (e) {
    showToast(e.message || '更新数量失败')
  }
}

async function removeItem(productId) {
  try {
    applyCart(await shopApi.removeFromCart(productId))
    showToast('已移除商品')
  } catch (e) {
    showToast(e.message || '移除失败')
  }
}

async function clearAll() {
  try {
    applyCart(await shopApi.clearCart())
    showToast('购物车已清空')
  } catch (e) {
    showToast(e.message || '清空失败')
  }
}

onMounted(() => fetchCart())
</script>
