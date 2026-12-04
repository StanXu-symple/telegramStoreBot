<template>
  <div class="gt-container gt-me-wrap">
    <!-- 顶部全宽用户信息横幅卡（对齐 shop.malong.site/me） -->
    <div v-if="user" class="gt-me-banner">
      <div class="gt-me-banner-left">
        <div class="gt-me-avatar">{{ avatarLetter }}</div>
        <div>
          <span class="gt-eyebrow" style="margin-bottom: 2px;">个人中心</span>
          <div class="gt-me-name">{{ user.nickname }}</div>
          <div class="gt-me-email">{{ user.email }}</div>
        </div>
      </div>

      <div class="gt-me-badges">
        <span class="gt-pill-badge">👑 {{ user.levelLabel }}</span>
        <span class="gt-pill-badge">💰 余额 {{ shopState.currencySymbol }}{{ user.balance }}</span>
        <span v-if="user.telegramBound" class="gt-pill-badge" style="background: var(--success-soft); color: var(--success);">
          🤖 TG 已绑定
        </span>
        <span class="gt-pill-badge">
          {{ user.emailVerified ? '✓ 邮箱已验证' : '邮箱账号' }}
        </span>
      </div>
    </div>

    <!-- 移动端横向胶囊菜单（<=960px 显示） -->
    <div class="gt-cat-pills gt-me-mobile-tabs">
      <RouterLink
        v-for="item in navItems"
        :key="item.to"
        :to="item.to"
        class="gt-cat-pill"
        :class="{ 'is-active': isNavActive(item.to) }"
      >
        <span>{{ item.emoji }}</span>
        <span>{{ item.label }}</span>
      </RouterLink>
    </div>

    <!-- 桌面端双栏工作台（左侧 9 项菜单 + 右侧子路由内容区） -->
    <div class="gt-me-layout">
      <aside class="gt-me-sidebar" aria-label="个人中心菜单">
        <RouterLink
          v-for="item in navItems"
          :key="item.to"
          :to="item.to"
          class="gt-me-nav-item"
          :class="{ 'is-active': isNavActive(item.to) }"
        >
          <span>{{ item.emoji }}</span>
          <span>{{ item.label }}</span>
        </RouterLink>
      </aside>

      <div>
        <RouterView />
      </div>
    </div>
  </div>
</template>

<script setup>
// 个人中心共享双栏骨架布局组件
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import { shopState } from '../../stores/shopState'

const route = useRoute()

const user = computed(() => shopState.currentUser)

const avatarLetter = computed(() => {
  const n = (user.value?.nickname || user.value?.email || 'S').trim()
  return n.slice(0, 1).toUpperCase()
})

const navItems = [
  { to: '/me', label: '概览', emoji: '🏠' },
  { to: '/me/orders', label: '我的订单', emoji: '🛍' },
  { to: '/me/wallet', label: '我的钱包', emoji: '💳' },
  { to: '/me/affiliate', label: '推广返利', emoji: '📣' },
  { to: '/me/gift-cards', label: '礼品卡兑换', emoji: '🎁' },
  { to: '/me/security', label: '安全中心', emoji: '🛡' },
  { to: '/me/api', label: 'API 对接', emoji: '🔑' },
  { to: '/me/tickets', label: '售后工单', emoji: '💬' },
  { to: '/me/profile', label: '资料设置', emoji: '👤' }
]

function isNavActive(target) {
  if (target === '/me') {
    return route.path === '/me'
  }
  return route.path.startsWith(target)
}
</script>
