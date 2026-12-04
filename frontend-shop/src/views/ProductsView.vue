<template>
  <div class="gt-container">
    <div class="gt-page-head">
      <div class="gt-breadcrumb">
        <RouterLink to="/">首页</RouterLink>
        <span>&gt;</span>
        <span>商品中心</span>
      </div>
      <h1 class="gt-serif gt-page-title">商品中心</h1>
      <p class="gt-page-sub">当前匹配 {{ productCards.length }} 件商品（全站上架共 {{ totalProductCount }} 件）</p>
    </div>

    <div class="gt-catalog-layout">
      <!-- 左侧粘性分类与条件过滤栏 -->
      <aside class="gt-catalog-sidebar">
        <div class="gt-search-box" style="margin-bottom: 14px;">
          <input
            v-model.trim="keyword"
            type="search"
            class="gt-input"
            placeholder="搜索商品名称、规格或关键词..."
            @keyup.enter="loadCatalog"
            @input="debouncedSearch"
          />
        </div>

        <div class="gt-sidebar-label">交付方式</div>
        <div class="gt-side-list">
          <button type="button" class="gt-side-item" :class="{ 'is-active': !delivery }" @click="setDelivery('')">
            <span>全部交付方式</span>
          </button>
          <button type="button" class="gt-side-item" :class="{ 'is-active': delivery === 'AUTO' }" @click="setDelivery('AUTO')">
            <span>⚡ 自动发卡交付</span>
          </button>
          <button type="button" class="gt-side-item" :class="{ 'is-active': delivery === 'MANUAL' }" @click="setDelivery('MANUAL')">
            <span>✎ 人工与官方代发</span>
          </button>
        </div>

        <div class="gt-sidebar-label">商品分类</div>
        <div class="gt-side-list">
          <button type="button" class="gt-side-item" :class="{ 'is-active': !categoryId }" @click="setCategory(null)">
            <span>🗂️ 全部商品</span>
            <span class="gt-side-count">{{ totalProductCount }}</span>
          </button>
          <button
            v-for="cat in categories"
            :key="cat.id"
            type="button"
            class="gt-side-item"
            :class="{ 'is-active': categoryId === cat.id }"
            @click="setCategory(cat.id)"
          >
            <span>{{ cat.icon }} {{ cat.name }}</span>
            <span class="gt-side-count">{{ cat.productCount }}</span>
          </button>
        </div>
      </aside>

      <!-- 右侧商品网格 -->
      <div>
        <div v-if="productCards.length > 0" class="gt-product-grid">
          <ProductBrick v-for="card in productCards" :key="card.id" :card="card" />
        </div>
        <div v-else-if="!loading" class="gt-empty-dashed">
          <div style="font-size: 15.5px; font-weight: 700; margin-bottom: 6px;">未找到符合筛选条件的商品</div>
          <div style="font-size: 13px; margin-bottom: 16px;">请尝试清空搜索词或切换其他分类浏览</div>
          <button type="button" class="gt-btn-outline gt-btn-sm" @click="resetFilters">重置筛选条件</button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
// 商品中心列表视图组件
import { ref, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { shopApi } from '../api/shop'
import ProductBrick from '../components/ProductBrick.vue'

const route = useRoute()
const loading = ref(true)
const categories = ref([])
const totalProductCount = ref(0)
const productCards = ref([])

const categoryId = ref(route.query.categoryId ? Number(route.query.categoryId) : null)
const keyword = ref(route.query.keyword ? String(route.query.keyword) : '')
const delivery = ref(route.query.delivery ? String(route.query.delivery) : '')

let searchTimer = null

async function loadCatalog() {
  loading.value = true
  try {
    const data = await shopApi.products({
      categoryId: categoryId.value,
      keyword: keyword.value,
      delivery: delivery.value
    })
    categories.value = data.categories || []
    totalProductCount.value = data.totalProductCount || 0
    productCards.value = data.productCards || []
  } finally {
    loading.value = false
  }
}

function debouncedSearch() {
  if (searchTimer) clearTimeout(searchTimer)
  searchTimer = setTimeout(() => loadCatalog(), 260)
}

function setCategory(id) {
  categoryId.value = id
  loadCatalog()
}

function setDelivery(val) {
  delivery.value = val
  loadCatalog()
}

function resetFilters() {
  categoryId.value = null
  keyword.value = ''
  delivery.value = ''
  loadCatalog()
}

onMounted(() => loadCatalog())
</script>
