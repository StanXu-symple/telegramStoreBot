<template>
  <footer class="gt-footer">
    <div class="gt-container">
      <div class="gt-footer-top">
        <div>
          <RouterLink to="/" class="gt-brand">
            <span class="gt-brand-avatar">{{ brandInitial }}</span>
            <span class="gt-serif">{{ shopState.storeName }}</span>
          </RouterLink>
          <p class="gt-footer-desc">
            数字会员、成品账号与兑换码严选直供 · 会员自助下单秒出卡密 · 支持钱包余额充值、礼品卡兑换与工单售后。
          </p>
        </div>

        <div class="gt-footer-col">
          <h4>商城</h4>
          <div class="gt-footer-links">
            <RouterLink to="/products">全部商品</RouterLink>
            <RouterLink to="/announcements">最新公告</RouterLink>
            <RouterLink to="/cart">我的购物车</RouterLink>
          </div>
        </div>

        <div class="gt-footer-col">
          <h4>会员中心</h4>
          <div class="gt-footer-links">
            <RouterLink to="/me">个人中心</RouterLink>
            <RouterLink to="/me/orders">我的订单</RouterLink>
            <RouterLink to="/me/wallet">我的钱包</RouterLink>
          </div>
        </div>

        <div class="gt-footer-col">
          <h4>服务保障</h4>
          <div class="gt-footer-links">
            <RouterLink to="/about">购买须知与售后</RouterLink>
            <RouterLink to="/me/tickets">在线售后工单</RouterLink>
            <a v-if="shopState.botLink" :href="shopState.botLink" target="_blank" rel="noopener">Telegram 机器人客服</a>
          </div>
        </div>
      </div>

      <div class="gt-footer-bottom">
        <span>© 2026 {{ shopState.storeName }} · All rights reserved.</span>
        <span>{{ shopState.storeName }} · 独立自营数字会员商城</span>
        <span>计价币种：{{ shopState.storeCurrency }}</span>
      </div>
    </div>
  </footer>

  <!-- 移动端底部 5 栏毛玻璃导航（<=960px 显示） -->
  <nav class="gilt-tabbar" aria-label="底部快捷导航">
    <RouterLink to="/" class="gilt-tab-item" :class="{ 'is-active': route.path === '/' }">
      <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M3 9l9-7 9 7v11a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z"></path></svg>
      <span>购物</span>
    </RouterLink>
    <RouterLink to="/products" class="gilt-tab-item" :class="{ 'is-active': route.path.startsWith('/products') }">
      <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="3" width="7" height="7"></rect><rect x="14" y="3" width="7" height="7"></rect><rect x="14" y="14" width="7" height="7"></rect><rect x="3" y="14" width="7" height="7"></rect></svg>
      <span>全部商品</span>
    </RouterLink>
    <RouterLink to="/cart" class="gilt-tab-item" :class="{ 'is-active': route.path === '/cart' }">
      <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="9" cy="21" r="1"></circle><circle cx="20" cy="21" r="1"></circle><path d="M1 1h4l2.68 13.39a2 2 0 0 0 2 1.61h9.72a2 2 0 0 0 2-1.61L23 6H6"></path></svg>
      <span>购物车</span>
    </RouterLink>
    <RouterLink to="/me/orders" class="gilt-tab-item" :class="{ 'is-active': route.path.startsWith('/me/orders') || route.path.startsWith('/orders/') }">
      <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M16 4h2a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2h2"></path><rect x="8" y="2" width="8" height="4" rx="1"></rect></svg>
      <span>查订单</span>
    </RouterLink>
    <RouterLink to="/me" class="gilt-tab-item" :class="{ 'is-active': (route.path.startsWith('/me') && !route.path.startsWith('/me/orders')) || route.path.startsWith('/auth/') }">
      <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"></path><circle cx="12" cy="7" r="4"></circle></svg>
      <span>我的</span>
    </RouterLink>
  </nav>
</template>

<script setup>
// 页脚与移动端底部导航组件
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import { shopState } from '../stores/shopState'

const route = useRoute()
const brandInitial = computed(() => {
  const n = (shopState.storeName || '').trim()
  return n ? n.slice(0, 1).toUpperCase() : 'S'
})
</script>
