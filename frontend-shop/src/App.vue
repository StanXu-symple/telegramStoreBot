<template>
  <ShopHeader />
  <main class="gt-main">
    <RouterView />
  </main>
  <ShopFooter />
  <div class="gt-toast" :class="{ 'is-visible': shopState.toastVisible }" role="status" aria-live="polite">
    {{ shopState.toastMessage }}
  </div>
</template>

<script setup>
// 根组件：应用启动时加载商城全局初始化配置并承载路由出口
import { onMounted } from 'vue'
import ShopHeader from './components/ShopHeader.vue'
import ShopFooter from './components/ShopFooter.vue'
import { shopState, loadBootstrap } from './stores/shopState'

onMounted(() => {
  loadBootstrap()
})
</script>
