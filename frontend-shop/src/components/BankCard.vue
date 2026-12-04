<template>
  <!-- 正面：EMV 芯片、无线感应波纹、全息徽章与防伪掩码卡号 -->
  <div v-if="!backSide" class="gt-bank gt-sheen" :class="[finishClass, large ? 'gt-bank--lg' : '']">
    <div class="gt-bank-top">
      <span class="gt-bank-brand">
        <span class="gt-bank-brand-icon">{{ icon || '📦' }}</span>
        <span>{{ brand }}</span>
      </span>
      <span class="gt-bank-coin">{{ monogram || 'M' }}</span>
    </div>

    <div class="gt-bank-mid">
      <div class="gt-bank-chip-row">
        <span class="gt-emv-chip" aria-hidden="true"></span>
        <svg class="gt-nfc-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round">
          <path d="M8.5 14.5A4 4 0 0 0 8.5 9.5"></path>
          <path d="M11.5 17A7.5 7.5 0 0 0 11.5 7"></path>
          <path d="M14.5 19.5A11 11 0 0 0 14.5 4.5"></path>
        </svg>
      </div>
      <div class="gt-bank-headline">{{ headline }}</div>
      <div class="gt-bank-sub">{{ subtitle }}</div>
    </div>

    <div class="gt-bank-bot">
      <div>
        <div class="gt-bank-serial">{{ serial }}</div>
        <div class="gt-bank-member">MEMBER · {{ shopState.storeName }}</div>
      </div>
      <div class="gt-bank-finish">{{ finishLabel }}</div>
    </div>
  </div>

  <!-- 背面：磁条、签名栏与商品规格摘要 -->
  <div v-else class="gt-bank gt-bank-back" :class="[finishClass, large ? 'gt-bank--lg' : '']">
    <div class="gt-bank-magstripe"></div>
    <div class="gt-bank-back-body">
      <div class="gt-bank-cvv-bar">
        <span>SKU #{{ skuId || 1 }}</span>
        <span>{{ deliveryBadge || '⚡ 自动交付' }}</span>
      </div>
      <div class="gt-bank-back-meta">
        <div v-if="categoryName">所属分类：{{ categoryName }}</div>
        <div v-if="formLabel">交付形态：{{ formLabel }}</div>
        <div v-if="duration">有效时长：{{ duration }}</div>
        <div v-if="warranty">质保说明：{{ warranty }}</div>
      </div>
      <div class="gt-bank-bot">
        <span class="gt-bank-serial">{{ serial }}</span>
        <span class="gt-bank-finish">{{ finishLabel }}</span>
      </div>
    </div>
  </div>
</template>

<script setup>
// 1.586:1 信用卡黄金比例实体金属会员卡组件（支持正面芯片面与背面磁条面）
import { shopState } from '../stores/shopState'

defineProps({
  icon: String,
  brand: String,
  monogram: String,
  headline: String,
  subtitle: String,
  serial: String,
  finishClass: { type: String, default: 'gt-finish-ivory' },
  finishLabel: { type: String, default: 'IVORY GOLD' },
  large: { type: Boolean, default: false },
  backSide: { type: Boolean, default: false },
  skuId: [Number, String],
  deliveryBadge: String,
  categoryName: String,
  formLabel: String,
  duration: String,
  warranty: String
})
</script>
