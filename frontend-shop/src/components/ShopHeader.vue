<template>
  <header class="gt-header">
    <div class="gt-container gt-header-inner">
      <RouterLink to="/" class="gt-brand">
        <span class="gt-brand-avatar">{{ brandInitial }}</span>
        <span>{{ shopState.storeName }}</span>
      </RouterLink>

      <nav class="gt-nav" aria-label="主导航">
        <RouterLink to="/" class="gt-nav-link" :class="{ 'is-active': route.path === '/' }">首页</RouterLink>
        <RouterLink to="/products" class="gt-nav-link" :class="{ 'is-active': route.path.startsWith('/products') }">全部商品</RouterLink>
        <RouterLink to="/announcements" class="gt-nav-link" :class="{ 'is-active': route.path === '/announcements' }">公告动态</RouterLink>
        <RouterLink to="/about" class="gt-nav-link" :class="{ 'is-active': route.path === '/about' }">关于与售后</RouterLink>
        <a v-if="shopState.botLink" :href="shopState.botLink" target="_blank" rel="noopener" class="gt-nav-link">机器人直达 ↗</a>
      </nav>

      <div class="gt-header-actions">
        <RouterLink to="/products" class="gt-icon-btn" title="搜索商品" aria-label="搜索商品">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
            <circle cx="11" cy="11" r="8"></circle>
            <line x1="21" y1="21" x2="16.65" y2="16.65"></line>
          </svg>
        </RouterLink>

        <button type="button" class="gt-icon-btn" title="切换深浅主题" aria-label="切换深浅主题" @click="toggleTheme">
          <svg v-if="!shopState.isDark" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
            <path d="M21 12.79A9 9 0 1 1 11.21 3 7 7 0 0 0 21 12.79z"></path>
          </svg>
          <svg v-else viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
            <circle cx="12" cy="12" r="5"></circle>
            <line x1="12" y1="1" x2="12" y2="3"></line>
            <line x1="12" y1="21" x2="12" y2="23"></line>
            <line x1="4.22" y1="4.22" x2="5.64" y2="5.64"></line>
            <line x1="18.36" y1="18.36" x2="19.78" y2="19.78"></line>
            <line x1="1" y1="12" x2="3" y2="12"></line>
            <line x1="21" y1="12" x2="23" y2="12"></line>
            <line x1="4.22" y1="19.78" x2="5.64" y2="18.36"></line>
            <line x1="18.36" y1="5.64" x2="19.78" y2="4.22"></line>
          </svg>
        </button>

        <RouterLink to="/cart" class="gt-icon-btn" :class="{ 'is-active': route.path === '/cart' }" title="购物车" aria-label="购物车">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
            <circle cx="9" cy="21" r="1"></circle>
            <circle cx="20" cy="21" r="1"></circle>
            <path d="M1 1h4l2.68 13.39a2 2 0 0 0 2 1.61h9.72a2 2 0 0 0 2-1.61L23 6H6"></path>
          </svg>
          <span v-if="shopState.currentUser && shopState.cartCount > 0" class="gt-cart-badge">{{ shopState.cartCount }}</span>
        </RouterLink>

        <!-- 未登录态：展示流金胶囊「登录」按钮 -->
        <RouterLink
          v-if="!shopState.currentUser"
          to="/auth/login"
          class="gt-btn-gold gt-sheen gt-header-cta"
        >
          登录
        </RouterLink>

        <!-- 已登录态：展示「个人中心」胶囊入口 + 独立退出图标按钮（对齐 shop.malong.site） -->
        <template v-else>
          <RouterLink
            to="/me"
            class="gt-header-user-pill"
            :class="{ 'is-active': route.path.startsWith('/me') }"
            style="margin-left: 6px;"
          >
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
              <path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"></path>
              <circle cx="12" cy="7" r="4"></circle>
            </svg>
            <span>个人中心</span>
          </RouterLink>
          <button
            type="button"
            class="gt-icon-btn"
            title="退出登录"
            aria-label="退出登录"
            @click="handleLogout"
          >
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
              <path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4"></path>
              <polyline points="16 17 21 12 16 7"></polyline>
              <line x1="21" y1="12" x2="9" y2="12"></line>
            </svg>
          </button>
        </template>
      </div>
    </div>
  </header>
</template>

<script setup>
// 顶部粘性毛玻璃导航栏组件
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { shopState, toggleTheme, logoutMember, showToast } from '../stores/shopState'

const route = useRoute()
const router = useRouter()

const brandInitial = computed(() => {
  const n = (shopState.storeName || '').trim()
  return n ? n.slice(0, 1).toUpperCase() : 'S'
})

async function handleLogout() {
  await logoutMember()
  showToast('已安全退出登录')
  if (route.meta?.requiresAuth) {
    router.push('/')
  }
}
</script>
