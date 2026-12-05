<template>
  <div class="gt-container gt-detail-wrap">
    <RouterLink to="/products" class="gt-btn-outline gt-btn-sm">&lt; 返回商店</RouterLink>

    <div v-if="errorMsg" class="gt-alert gt-alert-error" style="margin-top: 16px;">
      {{ errorMsg }}
    </div>

    <template v-if="card">
      <div class="gt-detail-grid">
        <!-- 左侧：正面/背面双视图实体金属卡画廊 -->
        <div>
          <BankCard
            :icon="card.icon"
            :brand="card.cardBrand"
            :monogram="card.cardMonogram"
            :headline="card.shortName || card.cardHeadline || card.name"
            :subtitle="card.cardSubtitle"
            :serial="card.cardSerial"
            :finish-class="card.finishClass"
            :finish-label="card.finishLabel"
            :large="true"
            :back-side="showBackSide"
            :sku-id="card.id"
            :delivery-badge="card.deliveryBadge"
            :category-name="card.categoryName"
            :form-label="card.formLabel"
            :duration="card.duration"
            :warranty="card.warranty"
          />

          <div class="gt-thumbs">
            <button
              type="button"
              class="gt-thumb-btn"
              :class="{ 'is-active': !showBackSide }"
              @click="showBackSide = false"
            >
              <span class="gt-thumb-inner" :class="card.finishClass">正面卡面</span>
            </button>
            <button
              type="button"
              class="gt-thumb-btn"
              :class="{ 'is-active': showBackSide }"
              @click="showBackSide = true"
            >
              <span class="gt-thumb-inner" :class="card.finishClass">背面磁条</span>
            </button>
          </div>
        </div>

        <!-- 右侧：规格选购面板与下单前确认书 -->
        <div>
          <div class="gt-detail-cat">{{ card.categoryIcon }} {{ card.categoryName }}</div>
          <h1 class="gt-detail-title">{{ card.name }}</h1>

          <div class="gt-detail-badges">
            <span class="gt-pill-badge">{{ card.inStock ? `有库存 · 剩余 ${card.availableStock} 件` : '暂时售罄' }}</span>
            <span class="gt-pill-badge">{{ card.deliveryBadge }}</span>
            <span class="gt-pill-badge">👑 会员专属购买</span>
          </div>

          <div class="gt-detail-price-box">
            <div class="gt-detail-price-label">价格</div>
            <div class="gt-detail-price">
              <span class="gt-price-sym">{{ shopState.currencySymbol }}</span>
              <span class="gt-price-int">{{ card.priceIntPart }}</span>
              <span class="gt-price-dec">{{ card.priceDecPart }}</span>
              <span style="font-size: 13px; color: var(--ink-3); margin-left: 6px;">{{ shopState.storeCurrency }}</span>
            </div>
          </div>

          <div class="gt-field-title">选择规格</div>
          <div class="gt-sku-list">
            <div class="gt-sku-card">
              <div class="gt-sku-name">{{ card.formLabel ? `默认规格 · ${card.formLabel}` : '默认规格' }}</div>
              <div class="gt-sku-sub">剩余 {{ card.availableStock }} 件</div>
            </div>
          </div>

          <template v-if="card.inStock">
            <div class="gt-field-title">购买数量（单次限购 {{ card.minQuantity }} ~ {{ card.maxBuyableQuantity }} 件）</div>
            <div class="gt-stepper">
              <button type="button" class="gt-stepper-btn" aria-label="减少数量" @click="stepQty(-1)">−</button>
              <input v-model.number="quantity" type="number" class="gt-stepper-input" @change="clampQty" />
              <button type="button" class="gt-stepper-btn" aria-label="增加数量" @click="stepQty(1)">+</button>
            </div>

            <!-- 下单前确认书门控 -->
            <div ref="confirmBoxRef" class="gt-confirm-box" :class="{ 'is-shake': confirmShake }">
              <div class="gt-confirm-head">
                <span>📜</span>
                <span>下单前确认书</span>
              </div>
              <p class="gt-confirm-desc">
                我已阅读下方商品详情与售后说明，知晓数字商品/卡密一经发货不支持无理由退换；质保期内如遇账号问题凭订单号联系客服处理。
              </p>
              <label class="gt-confirm-check">
                <input v-model="confirmed" type="checkbox" />
                <span>
                  我已逐条阅读并确认以上内容
                  <span class="gt-confirm-hint">勾选确认后即可解锁立即购买与加购</span>
                </span>
              </label>
            </div>

            <div v-if="!shopState.currentUser" class="gt-callout-amber" style="margin-top: 0; margin-bottom: 14px;">
              <strong>🔒 游客预览模式：</strong>
              当前商品支持免登录查看详情；请先
              <RouterLink :to="{ path: '/auth/login', query: { redirect: route.fullPath } }" style="font-weight: 700; text-decoration: underline;">登录</RouterLink>
              或
              <RouterLink :to="{ path: '/auth/register', query: { redirect: route.fullPath } }" style="font-weight: 700; text-decoration: underline;">注册会员</RouterLink>
              后即可加入购物车或立即下单。
            </div>

            <div class="gt-detail-actions">
              <button
                type="button"
                class="gt-btn-gold gt-sheen gt-buy-primary"
                :class="{ 'is-disabled': !confirmed }"
                @click="handleBuyNow"
              >
                ⚡ 立即购买
              </button>
              <button
                type="button"
                class="gt-btn-outline"
                style="height: 48px;"
                :class="{ 'is-disabled': !confirmed || addingCart }"
                @click="handleAddToCart"
              >
                🛒 加入购物车
              </button>
            </div>
          </template>

          <div v-else style="margin-bottom: 16px;">
            <span class="gt-buybar gt-buybar--off">当前商品已售罄，请留意补货公告</span>
          </div>

          <div class="gt-reassure-bar">
            <span>✉️</span>
            <span>付款成功后，兑换码/凭证即时归档至您的「个人中心 · 我的订单」，支持随时提取与复制。</span>
          </div>
        </div>
      </div>

      <!-- 详细说明区（支持 Typora / GFM 富排版解析展示） -->
      <section class="gt-prose-section">
        <div class="gt-prose-head">
          <div>
            <span class="gt-eyebrow">PRODUCT SPECIFICATION &amp; GUIDE</span>
            <h2 class="gt-serif" style="font-size: 24px; margin: 0;">商品详情与使用说明</h2>
          </div>
          <div class="gt-prose-spec-pills">
            <span v-if="card.formLabel" class="gt-pill-badge">📋 形态 · {{ card.formLabel }}</span>
            <span v-if="card.duration" class="gt-pill-badge">⏳ 时长 · {{ card.duration }}</span>
            <span v-if="card.warranty" class="gt-pill-badge">🛡 质保 · {{ card.warranty }}</span>
          </div>
        </div>
        <div class="gt-prose-card">
          <article
            v-if="renderedDescriptionHtml"
            class="gt-typora"
            @click="handleTyporaContentClick"
            v-html="renderedDescriptionHtml"
          ></article>
          <p v-else class="gt-prose-text">
            登录会员后支持钱包余额即时抵扣或链上/在线支付，付款核验后即刻在订单详情页解锁卡密。
          </p>
          <div class="gt-steps-grid" style="padding: 20px 0 0; border-top: 1px solid var(--border);">
            <div class="gt-step-item">
              <h3>✅ 商品要点</h3>
              <p>交付方式：{{ card.deliveryTypeLabel }}{{ card.warranty ? ` · 质保：${card.warranty}` : '' }}</p>
            </div>
            <div class="gt-step-item">
              <h3>🚀 提取方法</h3>
              <p>登录会员账号下单后，付款完成即在当前订单页解锁卡密，也可随时进入「个人中心 · 我的订单」查看。</p>
            </div>
            <div class="gt-step-item">
              <h3>📩 联系售后客服</h3>
              <SupportChannelsPanel variant="compact" />
            </div>
          </div>
        </div>
      </section>

      <!-- 同类推荐 -->
      <section v-if="relatedProducts.length > 0" class="gt-section" style="padding-bottom: 0;">
        <div class="gt-section-head">
          <h2 class="gt-serif" style="font-size: 24px; margin: 0;">更多精选会员卡</h2>
          <RouterLink to="/products" class="gt-btn-outline gt-btn-sm">返回商品列表 &gt;</RouterLink>
        </div>
        <div class="gt-product-grid">
          <ProductBrick v-for="rel in relatedProducts" :key="rel.id" :card="rel" />
        </div>
      </section>
    </template>
  </div>
</template>

<script setup>
// 商品详情与规格选购视图组件（支持 Typora / Markdown 富排版商品详情渲染与代码块一键复制）
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { shopApi } from '../api/shop'
import { copyToClipboard, shopState, showToast } from '../stores/shopState'
import { renderTyporaMarkdown } from '../utils/typoraMarkdown'
import BankCard from '../components/BankCard.vue'
import ProductBrick from '../components/ProductBrick.vue'
import SupportChannelsPanel from '../components/SupportChannelsPanel.vue'

const route = useRoute()
const router = useRouter()

const card = ref(null)
const relatedProducts = ref([])
const errorMsg = ref('')
const showBackSide = ref(false)
const quantity = ref(1)
const confirmed = ref(false)
const confirmShake = ref(false)
const confirmBoxRef = ref(null)
const addingCart = ref(false)

const renderedDescriptionHtml = computed(() => {
  if (!card.value || !card.value.description) return ''
  return renderTyporaMarkdown(card.value.description)
})

function handleTyporaContentClick(event) {
  const copyBtn = event.target.closest('[data-md-copy]')
  if (copyBtn) {
    const block = copyBtn.closest('.gt-md-codeblock')
    const codeEl = block ? block.querySelector('code') : null
    if (codeEl && codeEl.textContent) {
      copyToClipboard(codeEl.textContent, '代码内容已复制')
    }
    return
  }
  const anchorLink = event.target.closest('[data-md-anchor]')
  if (anchorLink) {
    event.preventDefault()
    const targetId = anchorLink.getAttribute('data-md-anchor')
    const headingEl = targetId ? document.getElementById(targetId) : null
    if (headingEl) {
      headingEl.scrollIntoView({ behavior: 'smooth', block: 'start' })
    }
  }
}

async function loadDetail(id) {
  errorMsg.value = ''
  card.value = null
  showBackSide.value = false
  confirmed.value = false
  try {
    const data = await shopApi.productDetail(id)
    card.value = data.productCard
    relatedProducts.value = data.relatedProducts || []
    quantity.value = card.value.minQuantity || 1
    document.title = `${card.value.name} · ${shopState.storeName}`
  } catch (e) {
    errorMsg.value = e.message || '商品加载失败'
  }
}

watch(() => route.params.id, (newId) => {
  if (newId) loadDetail(newId)
}, { immediate: true })

function clampQty() {
  if (!card.value) return
  const min = card.value.minQuantity || 1
  const max = card.value.maxBuyableQuantity || 20
  let v = Number(quantity.value) || min
  if (v < min) v = min
  if (v > max) v = max
  quantity.value = v
}

function stepQty(delta) {
  quantity.value = (Number(quantity.value) || 1) + delta
  clampQty()
}

function ensureConfirmed() {
  if (confirmed.value) return true
  confirmShake.value = true
  confirmBoxRef.value?.scrollIntoView({ behavior: 'smooth', block: 'center' })
  setTimeout(() => { confirmShake.value = false }, 800)
  showToast('请先勾选「下单前确认书」后再购买')
  return false
}

function requireMemberAuth() {
  if (shopState.currentUser) return true
  showToast('请先登录会员账号后再执行购买或加购')
  router.push({ path: '/auth/login', query: { redirect: route.fullPath } })
  return false
}

function handleBuyNow() {
  if (!requireMemberAuth()) return
  if (!ensureConfirmed() || !card.value) return
  clampQty()
  router.push({ path: '/checkout', query: { productId: card.value.id, quantity: quantity.value } })
}

async function handleAddToCart() {
  if (!requireMemberAuth()) return
  if (!ensureConfirmed() || !card.value || addingCart.value) return
  clampQty()
  addingCart.value = true
  try {
    const res = await shopApi.addToCart(card.value.id, quantity.value)
    shopState.cartCount = res.cartCount || 0
    showToast('已加入购物车')
    router.push('/cart')
  } catch (e) {
    showToast(e.message || '加入购物车失败')
  } finally {
    addingCart.value = false
  }
}
</script>
