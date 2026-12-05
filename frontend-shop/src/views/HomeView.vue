<template>
  <div>
    <!-- Hero 首屏：左侧流金排印 + 右侧 5 张扇形实体金属会员卡 -->
    <section class="gt-hero gt-hero-rings">
      <div class="gt-container gt-hero-grid">
        <div>
          <span class="gt-eyebrow">MEMBERSHIP STORE</span>
          <h1 class="gt-serif gt-gold-text gt-hero-title">欢迎来到 {{ shopState.storeName }}</h1>
          <p class="gt-hero-subtitle">
            主流 AI 会员、成品账号、兑换码与效率工具，一件一张专属会员卡。注册会员享钱包余额秒付、自动发货秒出卡密与工单售后全程保障。
          </p>

          <div class="gt-hero-perks">
            <span class="gt-hero-perk">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 2l2.4 7.4H22l-6 4.6 2.3 7-6.3-4.6L5.7 21 8 14 2 9.4h7.6z"></path></svg>
              <span>AI 会员与数字权益</span>
            </span>
            <span class="gt-hero-perk">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polygon points="13 2 3 14 12 14 11 22 21 10 12 10 13 2"></polygon></svg>
              <span>付款自动发货</span>
            </span>
            <span class="gt-hero-perk">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M3 18v-6a9 9 0 0 1 18 0v6"></path><path d="M21 19a2 2 0 0 1-2 2h-1a2 2 0 0 1-2-2v-3a2 2 0 0 1 2-2h3zM3 19a2 2 0 0 0 2 2h1a2 2 0 0 0 2-2v-3a2 2 0 0 0-2-2H3z"></path></svg>
              <span>真人客服直达</span>
            </span>
          </div>

          <div class="gt-hero-ctas">
            <a href="#catalog" class="gt-btn-gold gt-sheen">挑选会员卡 ↓</a>
            <RouterLink v-if="shopState.currentUser" to="/me" class="gt-btn-outline">👤 进入个人中心</RouterLink>
            <RouterLink v-else to="/auth/register" class="gt-btn-outline">✨ 免费注册会员</RouterLink>
          </div>
        </div>

        <div class="gt-fan-stage">
          <div class="gt-fan">
            <template v-for="(hCard, idx) in heroCards" :key="idx">
              <RouterLink
                v-if="hCard.productId"
                :to="`/products/${hCard.productId}`"
                class="gt-fan-item"
                :class="`gt-fan-item-${idx}`"
              >
                <BankCard
                  :icon="hCard.icon"
                  :brand="hCard.brand"
                  :monogram="hCard.monogram"
                  :headline="hCard.title"
                  :subtitle="hCard.subtitle"
                  :serial="hCard.serial"
                  :finish-class="hCard.finishClass"
                  :finish-label="hCard.finishLabel"
                />
              </RouterLink>
              <div v-else class="gt-fan-item" :class="`gt-fan-item-${idx}`">
                <BankCard
                  :icon="hCard.icon"
                  :brand="hCard.brand"
                  :monogram="hCard.monogram"
                  :headline="hCard.title"
                  :subtitle="hCard.subtitle"
                  :serial="hCard.serial"
                  :finish-class="hCard.finishClass"
                  :finish-label="hCard.finishLabel"
                />
              </div>
            </template>
          </div>
        </div>
      </div>
    </section>

    <!-- 四列核心承诺 -->
    <section class="gt-perks-strip">
      <div class="gt-container gt-perks-grid">
        <div class="gt-perk-card">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polygon points="13 2 3 14 12 14 11 22 21 10 12 10 13 2"></polygon></svg>
          <h3>付款即发卡</h3>
          <p>自动发货商品付款确认后立刻出卡密，不用等人工、不用催单，毫秒级响应。</p>
        </div>
        <div class="gt-perk-card">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 4h16c1.1 0 2 .9 2 2v12c0 1.1-.9 2-2 2H4c-1.1 0-2-.9-2-2V6c0-1.1.9-2 2-2z"></path><polyline points="22,6 12,13 2,6"></polyline></svg>
          <h3>订单随时可查</h3>
          <p>凭下单邮箱加查询密码，跨设备随时找回历史订单与兑换凭证，不怕丢单。</p>
        </div>
        <div class="gt-perk-card">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M3 18v-6a9 9 0 0 1 18 0v6"></path><path d="M21 19a2 2 0 0 1-2 2h-1a2 2 0 0 1-2-2v-3a2 2 0 0 1 2-2h3zM3 19a2 2 0 0 0 2 2h1a2 2 0 0 0 2-2v-3a2 2 0 0 0-2-2H3z"></path></svg>
          <h3>售后真人直达</h3>
          <p>支持 QQ、微信、Telegram 多渠道客服与工单直联，账号质保、使用指导与售后核查全程专人负责。</p>
        </div>
        <div class="gt-perk-card">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"></path><polyline points="9 12 11 14 15 10"></polyline></svg>
          <h3>自营店铺 · 售后有门</h3>
          <p>独立运营数字商城，库存与机器人端实时同源锁定，杜绝超卖与重复发卡。</p>
        </div>
      </div>
    </section>

    <!-- 精选会员目录 (#catalog) -->
    <section id="catalog" class="gt-section">
      <div class="gt-container">
        <div class="gt-section-head">
          <div>
            <span class="gt-eyebrow">MEMBERSHIP CATALOG</span>
            <h2 class="gt-serif gt-section-title">挑选你的会员卡</h2>
          </div>
          <span class="gt-section-count">共 {{ totalProductCount }} 件</span>
        </div>

        <div v-if="categories.length > 0" class="gt-cat-pills">
          <button
            type="button"
            class="gt-cat-pill"
            :class="{ 'is-active': selectedCategoryId === null }"
            @click="selectCategory(null)"
          >
            全部
          </button>
          <button
            v-for="cat in categories"
            :key="cat.id"
            type="button"
            class="gt-cat-pill"
            :class="{ 'is-active': selectedCategoryId === cat.id }"
            @click="selectCategory(cat.id)"
          >
            <span>{{ cat.icon }}</span>
            <span>{{ cat.name }}</span>
          </button>
        </div>

        <div v-if="productCards.length > 0" class="gt-product-grid">
          <ProductBrick v-for="card in productCards" :key="card.id" :card="card" />
        </div>

        <div v-else-if="!loading" class="gt-empty-dashed">
          <div style="font-size: 15px; font-weight: 600; margin-bottom: 6px;">当前分类暂无上架商品</div>
          <div style="font-size: 13px;">请切换其他分类或稍后再来看看</div>
        </div>

        <div v-if="totalProductCount > 0" class="gt-more-wrap">
          <RouterLink to="/products" class="gt-btn-outline">查看全部商品 &gt;</RouterLink>
        </div>
      </div>
    </section>

    <!-- 01-03 编号导览 -->
    <div class="gt-container">
      <hr class="gt-gold-rule" />
      <div class="gt-steps-grid">
        <div class="gt-step-item">
          <div class="gt-step-num">01</div>
          <h3>免注册极速选卡</h3>
          <p>挑选心仪规格与数量，无需繁琐注册，填写联系邮箱与自定义查单密码即可锁定库存。</p>
        </div>
        <div class="gt-step-item">
          <div class="gt-step-num">02</div>
          <h3>多链与在线安全收银</h3>
          <p>支持 USDT 多网络尾数精确识别、在线支付网关及人工转账核验，资金透明可查。</p>
        </div>
        <div class="gt-step-item">
          <div class="gt-step-num">03</div>
          <h3>即时出码与一键备份</h3>
          <p>自动交付商品到账即刻解锁卡密保险箱，支持一键复制或下载 TXT 凭证，并可随时回查。</p>
        </div>
      </div>
    </div>

    <!-- 最新公告动态预览 -->
    <section v-if="announcements.length > 0" class="gt-section">
      <div class="gt-container">
        <div class="gt-section-head">
          <div>
            <span class="gt-eyebrow">LATEST UPDATES</span>
            <h2 class="gt-serif gt-section-title">最新动态</h2>
          </div>
          <RouterLink to="/announcements" class="gt-btn-outline gt-btn-sm">全部动态 &gt;</RouterLink>
        </div>

        <div class="gt-news-grid">
          <RouterLink v-for="ann in announcements" :key="ann.id" to="/announcements" class="gt-news-card">
            <div class="gt-news-meta">
              <span class="gt-pill-badge">{{ ann.typeLabel }}</span>
              <span>{{ ann.dateShort }}</span>
            </div>
            <h3 class="gt-news-title">{{ ann.title }}</h3>
            <p class="gt-news-excerpt">{{ ann.summary || ann.content }}</p>
            <span class="gt-news-more">阅读详情 &gt;</span>
          </RouterLink>
        </div>
      </div>
    </section>

    <!-- 置顶购物提示模态框 -->
    <NoticeModal :notice="pinnedNotice" />
  </div>
</template>

<script setup>
// 商城首页视图组件
import { ref, onMounted } from 'vue'
import { shopApi } from '../api/shop'
import { shopState } from '../stores/shopState'
import BankCard from '../components/BankCard.vue'
import ProductBrick from '../components/ProductBrick.vue'
import NoticeModal from '../components/NoticeModal.vue'

const loading = ref(true)
const selectedCategoryId = ref(null)
const categories = ref([])
const totalProductCount = ref(0)
const heroCards = ref([])
const productCards = ref([])
const announcements = ref([])
const pinnedNotice = ref(null)

async function fetchHome(catId = null, isInitial = false) {
  loading.value = true
  try {
    const data = await shopApi.home(catId)
    categories.value = data.categories || []
    totalProductCount.value = data.totalProductCount || 0
    productCards.value = data.productCards || []
    // 仅首屏初始化时写入扇形主卡、动态列表与置顶公告，避免切换分类胶囊时替换引用重复唤起公告弹窗
    if (isInitial) {
      heroCards.value = data.heroCards || []
      announcements.value = data.announcements || []
      pinnedNotice.value = data.pinnedNotice || null
    }
  } finally {
    loading.value = false
  }
}

function selectCategory(catId) {
  if (selectedCategoryId.value === catId && !loading.value) return
  selectedCategoryId.value = catId
  fetchHome(catId, false)
}

onMounted(() => {
  fetchHome(null, true)
})
</script>
