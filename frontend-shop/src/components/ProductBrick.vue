<template>
  <article class="gt-brick" :class="{ 'is-soldout': !card.inStock }">
    <RouterLink :to="`/products/${card.id}`" class="gt-brick-card-link">
      <BankCard
        :icon="card.icon"
        :brand="card.cardBrand"
        :monogram="card.cardMonogram"
        :headline="card.shortName || card.cardHeadline || card.name"
        :subtitle="card.cardSubtitle"
        :serial="card.cardSerial"
        :finish-class="card.finishClass"
        :finish-label="card.finishLabel"
      />
    </RouterLink>

    <div class="gt-stock-row">
      <span
        class="gt-dot"
        :class="{
          'gt-dot--out': card.stockLevel === 'out',
          'gt-dot--low': card.stockLevel === 'low'
        }"
      ></span>
      <span>{{ card.stockLabel }}</span>
    </div>

    <h3 class="gt-brick-title">
      <RouterLink :to="`/products/${card.id}`">{{ card.name }}</RouterLink>
    </h3>

    <div class="gt-brick-meta">
      <span>{{ card.deliveryBadge }}</span>
      <span v-if="card.duration">· {{ card.duration }}</span>
    </div>

    <div class="gt-brick-highlight">{{ card.highlightText }}</div>

    <div class="gt-price-row">
      <span class="gt-price-sym">{{ shopState.currencySymbol }}</span>
      <span class="gt-price-int">{{ card.priceIntPart }}</span>
      <span class="gt-price-dec">{{ card.priceDecPart }}</span>
    </div>

    <RouterLink v-if="card.inStock" :to="`/products/${card.id}`" class="gt-buybar gt-sheen">
      <span>立即购买</span>
      <span class="gt-buybar-arrow" aria-hidden="true">
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round">
          <line x1="5" y1="12" x2="19" y2="12"></line>
          <polyline points="12 5 19 12 12 19"></polyline>
        </svg>
      </span>
    </RouterLink>
    <span v-else class="gt-buybar gt-buybar--off">暂时售罄</span>
  </article>
</template>

<script setup>
// 商品列表单项卡片组件（复刻流金卡片、实时库存圆点、价格层级与立即购买行动条）
import BankCard from './BankCard.vue'
import { shopState } from '../stores/shopState'

defineProps({
  card: { type: Object, required: true }
})
</script>
