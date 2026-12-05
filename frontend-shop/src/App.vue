<template>
  <ShopHeader />
  <main class="gt-main">
    <RouterView />
  </main>
  <ShopFooter />
  <NoticeModal :notice="shopState.pinnedNotice" />
  <div class="gt-toast" :class="{ 'is-visible': shopState.toastVisible }" role="status" aria-live="polite">
    {{ shopState.toastMessage }}
  </div>
  <ClickFireworkCanvas />
</template>

<script setup>
// 根组件：应用启动时加载商城全局初始化配置，统一承载首次进站置顶公告弹窗、路由出口与全局连击小烟花动效
import { onMounted } from 'vue'
import ShopHeader from './components/ShopHeader.vue'
import ShopFooter from './components/ShopFooter.vue'
import NoticeModal from './components/NoticeModal.vue'
import ClickFireworkCanvas from './components/ClickFireworkCanvas.vue'
import { shopState, loadBootstrap } from './stores/shopState'

onMounted(() => {
  loadBootstrap()
})
</script>
